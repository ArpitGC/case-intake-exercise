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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
            List<String> caseQuotes = new ArrayList<>();
            rawCase.path("fields").forEach(f -> caseQuotes.addAll(quotes(f)));
            for (Catalog.FieldDef field : catalog.fields()) {
                fields.put(field.id(), assembleField(field, rawCase.path("fields").get(field.id()), locator, caseQuotes));
            }
            String label = rawCase.path("label").asText("").trim();
            cases.add(new CaseResult(index++, label.isEmpty() ? "Case " + index : label, fields));
        }
        return new ExtractionOutput(documentId, catalog.version(), modelId, List.copyOf(flags), cases);
    }

    FieldResult assembleField(Catalog.FieldDef field, JsonNode raw, QuoteLocator locator, List<String> caseQuotes) {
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
        for (String modelQuote : quotes(raw)) {
            String quote = widenShortQuote(modelQuote, caseQuotes, locator);
            locator.locate(quote).ifPresentOrElse(
                    span -> {
                        Provenance p = new Provenance(span.quote(), span.start(), span.end(), span.page());
                        if (!provenance.contains(p)) {
                            provenance.add(p);
                        }
                    },
                    () -> missing.add(modelQuote));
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

    /**
     * A quote too short to be evidence on its own (for example a unit, "mg") is ambiguous in the document and fails
     * the provenance check. It is replaced by
     * <ol>
     *   <li>the shortest other quote from the same case that contains it as a word (the dose quote "40 mg"), or</li>
     *   <li>another quote from the same case extended to the short quote when they are adjacent in the document
     *       ("500" followed by " mg" gives "500 mg").</li>
     * </ol>
     * If neither exists, the short quote is kept; it will not be found and the value is not extracted.
     */
    static String widenShortQuote(String quote, List<String> caseQuotes, QuoteLocator locator) {
        String needle = QuoteLocator.normalise(quote);
        if (needle.length() >= QuoteLocator.MIN_QUOTE_LENGTH || needle.isEmpty()) {
            return quote;
        }
        Optional<String> containing = caseQuotes.stream()
                .filter(q -> QuoteLocator.normalise(q).length() >= QuoteLocator.MIN_QUOTE_LENGTH)
                .filter(q -> containsWord(QuoteLocator.normalise(q), needle))
                .min(Comparator.comparingInt(String::length).thenComparing(q -> q));
        if (containing.isPresent()) {
            return containing.get();
        }
        String text = locator.text();
        int[] cps = text.codePoints().toArray();
        for (String q : caseQuotes) {
            Optional<QuoteLocator.Span> span = locator.locate(q);
            if (span.isEmpty()) continue;
            int s = span.get().start();
            int e = span.get().end();
            String after = new String(cps, e, Math.min(cps.length - e, needle.length() + 2));
            Matcher m = Pattern.compile("^\\s?(" + Pattern.quote(quote.strip()) + ")(\\W|$)", Pattern.CASE_INSENSITIVE).matcher(after);
            if (m.find()) {
                return new String(cps, s, e - s + m.end(1));
            }
            int from = Math.max(0, s - needle.length() - 1);
            String before = new String(cps, from, s - from);
            Matcher b = Pattern.compile("(^|\\W)(" + Pattern.quote(quote.strip()) + ")\\s?$", Pattern.CASE_INSENSITIVE).matcher(before);
            if (b.find()) {
                return new String(cps, from + b.start(2), e - from - b.start(2));
            }
        }
        return quote;
    }

    private static boolean containsWord(String haystack, String word) {
        return !word.isEmpty() && Pattern.compile("(^|\\W)" + Pattern.quote(word) + "(\\W|$)").matcher(haystack).find();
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
