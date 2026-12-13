package dev.caseintake.pipeline;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.catalog.ValueValidator;
import dev.caseintake.extraction.Confidence;
import dev.caseintake.extraction.ExtractionOutput;
import dev.caseintake.extraction.ExtractionOutput.CaseResult;
import dev.caseintake.extraction.ExtractionOutput.FieldResult;
import dev.caseintake.extraction.ExtractionOutput.Provenance;
import dev.caseintake.extraction.QuoteLocator;
import dev.caseintake.extraction.Status;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Turns the model's answer into an output file. The model proposes; this class decides.
 * <ul>
 *   <li>Every catalog field appears in every case. A field the answer does not cover is {@code unknown},
 *       with a note saying why (for example, a field added to the catalog after the recording).</li>
 *   <li>Every extracted value is checked against the catalog. A value that fails is {@code unknown},
 *       with the reason and the rejected value in the note.</li>
 *   <li>Every quote is located in the document here; positions from the model are never used. An extracted
 *       value with no quote that can be found is {@code unknown}.</li>
 * </ul>
 * Deterministic: the same answer, document and catalog always give the same output. Replay relies on this.
 */
public final class ExtractionAssembler {

    static final String NOTE_NOT_IN_ANSWER = "Not in the model's answer (for example a field added to the catalog after the answer was recorded); not extracted.";

    private final Catalog catalog;
    private final ObjectMapper mapper;
    private final ValueValidator validator = new ValueValidator();

    public ExtractionAssembler(Catalog catalog, ObjectMapper mapper) {
        this.catalog = catalog;
        this.mapper = mapper;
    }

    public ExtractionOutput assemble(String documentId, String documentText, String modelId, String answerText) {
        JsonNode answer = parse(documentId, answerText);
        QuoteLocator locator = new QuoteLocator(documentText);

        Set<String> flags = new LinkedHashSet<>();
        for (JsonNode f : answer.path("flags")) {
            if (f.isTextual() && !f.asText().isBlank()) {
                flags.add(f.asText().trim());
            }
        }

        List<CaseResult> cases = new ArrayList<>();
        int index = 0;
        for (JsonNode rawCase : answer.path("cases")) {
            Map<String, FieldResult> fields = new LinkedHashMap<>();
            for (Catalog.FieldDef field : catalog.fields()) {
                fields.put(field.id(), assembleField(field, rawCase.path("fields").get(field.id()), locator));
            }
            String label = rawCase.path("label").asText("").trim();
            cases.add(new CaseResult(index++, label.isEmpty() ? "Case " + index : label, fields));
        }
        return new ExtractionOutput(documentId, catalog.version(), modelId, List.copyOf(flags), cases);
    }

    FieldResult assembleField(Catalog.FieldDef field, JsonNode raw, QuoteLocator locator) {
        if (raw == null || !raw.isObject()) {
            return FieldResult.unknown(NOTE_NOT_IN_ANSWER);
        }
        String modelNote = text(raw.get("note"));
        Optional<Status> status = Status.parse(raw.path("status").asText(null));
        if (status.isEmpty()) {
            return FieldResult.unknown(join("Model gave an invalid status " + raw.path("status") + "; not extracted.", modelNote));
        }
        switch (status.get()) {
            case UNKNOWN:
                return FieldResult.unknown(modelNote);
            case CONFLICT:
                return FieldResult.conflict(modelNote == null ? "The document states incompatible values." : modelNote);
            default:
                break;
        }

        ValueValidator.Result checked = validator.check(field, raw.get("value"));
        if (checked instanceof ValueValidator.Invalid invalid) {
            return FieldResult.unknown(join("Model value " + raw.get("value") + " rejected: " + invalid.reason() + ".", modelNote));
        }
        JsonNode value = ((ValueValidator.Valid) checked).value();

        List<Provenance> provenance = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String quote : quotes(raw)) {
            locator.locate(quote).ifPresentOrElse(
                    span -> {
                        Provenance p = new Provenance(span.quote(), span.start(), span.end(), span.page());
                        if (!provenance.contains(p)) {
                            provenance.add(p);
                        }
                    },
                    () -> missing.add(quote));
        }
        if (provenance.isEmpty()) {
            return FieldResult.unknown(join("Model value " + value + " rejected: no quote found in the document"
                    + (missing.isEmpty() ? "" : " (model quoted " + missing + ")") + ".", modelNote));
        }

        Optional<Confidence> confidence = Confidence.parse(raw.path("confidence").asText(null));
        String note = modelNote;
        if (confidence.isEmpty()) {
            note = join("Model gave no valid confidence; set to low.", note);
        }
        if (!missing.isEmpty()) {
            note = join("Quote(s) not found in the document and dropped: " + missing + ".", note);
        }
        return new FieldResult(Status.EXTRACTED, value, confidence.orElse(Confidence.LOW), provenance, note);
    }

    private JsonNode parse(String documentId, String answerText) {
        String json = stripFences(answerText);
        try {
            JsonNode node = mapper.readTree(json);
            if (node == null || !node.isObject()) {
                throw new ExtractionException(documentId + ": model answer is not a JSON object");
            }
            return node;
        } catch (JsonProcessingException e) {
            throw new ExtractionException(documentId + ": model answer is not valid JSON: " + e.getOriginalMessage());
        }
    }

    private static List<String> quotes(JsonNode raw) {
        List<String> out = new ArrayList<>();
        JsonNode q = raw.get("quotes");
        if (q == null) {
            q = raw.get("quote");
        }
        if (q != null && q.isArray()) {
            q.forEach(item -> {
                if (item.isTextual()) out.add(item.asText());
            });
        } else if (q != null && q.isTextual()) {
            out.add(q.asText());
        }
        return out;
    }

    static String stripFences(String s) {
        String t = s.strip();
        if (t.startsWith("```")) {
            int firstNewline = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                t = t.substring(firstNewline + 1, lastFence).strip();
            }
        }
        return t;
    }

    private static String text(JsonNode n) {
        return n == null || !n.isTextual() || n.asText().isBlank() ? null : n.asText().trim();
    }

    private static String join(String a, String b) {
        return b == null ? a : a + " " + b;
    }
}
