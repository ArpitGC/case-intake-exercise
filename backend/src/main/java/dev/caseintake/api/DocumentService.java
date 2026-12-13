package dev.caseintake.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.caseintake.catalog.Catalog;
import dev.caseintake.catalog.CatalogLoader;
import dev.caseintake.catalog.ValueValidator;
import dev.caseintake.extraction.ExtractionOutput;
import dev.caseintake.pipeline.SourceDocument;
import dev.caseintake.review.ReviewStore;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Serves the committed outputs, with the document text and the reviewer's decisions. No database. */
@Service
public class DocumentService {

    /** Clears the reviewer's decision on a field. */
    public static final String RESET_ACTION = "reset";

    private final AppProperties props;
    private final ObjectMapper mapper;
    private final ReviewStore reviews;
    private final ValueValidator validator = new ValueValidator();

    public DocumentService(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
        this.reviews = new ReviewStore(props.reviewStatePath(), mapper);
    }

    public record Progress(int reviewed, int total) {
    }

    public record DocumentSummary(String id, String title, int caseCount, List<String> flags, boolean hasText,
                                  String model, Progress progress) {
    }

    public record DocumentDetail(String id, String title, String text, boolean hasText, ExtractionOutput extraction,
                                 Map<String, ReviewStore.Decision> review, Progress progress) {
    }

    public record DecisionRequest(String action, JsonNode value) {
    }

    /** Read on every request so that a catalog edit is picked up without a restart. */
    public Catalog catalog() {
        return new CatalogLoader(mapper).load(props.catalogPath());
    }

    public JsonNode rawCatalog() {
        catalog(); // reject an invalid catalog before serving it
        return readJson(props.catalogPath());
    }

    public List<DocumentSummary> list() {
        return SourceDocument.scan(props.documentFolders()).stream()
                .map(doc -> {
                    Optional<ExtractionOutput> out = output(doc.id());
                    return new DocumentSummary(doc.id(), title(doc), out.map(o -> o.cases().size()).orElse(0),
                            out.map(ExtractionOutput::flags).orElse(List.of()), doc.hasText(),
                            out.map(ExtractionOutput::model).orElse(null), progress(doc.id(), out));
                })
                .toList();
    }

    public DocumentDetail get(String id) {
        SourceDocument doc = SourceDocument.find(props.documentFolders(), id)
                .orElseThrow(() -> new NotFoundException("No document " + id));
        Optional<ExtractionOutput> out = output(id);
        return new DocumentDetail(id, title(doc), doc.hasText() ? doc.readText() : null, doc.hasText(),
                out.orElse(null), reviews.decisions(id), progress(id, out));
    }

    public ReviewStore.Decision decide(String id, int caseIndex, String fieldId, DecisionRequest request) {
        ExtractionOutput out = output(id).orElseThrow(() -> new NotFoundException("No output for " + id));
        if (caseIndex < 0 || caseIndex >= out.cases().size()) {
            throw new NotFoundException(id + " has no case " + caseIndex);
        }
        Catalog.FieldDef field = catalog().field(fieldId).orElseThrow(() -> new NotFoundException("No catalog field " + fieldId));
        if (RESET_ACTION.equals(request.action())) {
            reviews.clear(id, caseIndex, fieldId);
            return null;
        }
        ReviewStore.Action action = Arrays.stream(ReviewStore.Action.values())
                .filter(a -> a.name().equals(request.action()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("action must be one of "
                        + Arrays.toString(ReviewStore.Action.values()) + " or " + RESET_ACTION));
        JsonNode value = null;
        if (action == ReviewStore.Action.edited) {
            ValueValidator.Result r = validator.check(field, request.value());
            if (r instanceof ValueValidator.Invalid invalid) {
                throw new BadRequestException("Invalid value for " + field.label() + ": " + invalid.reason());
            }
            value = ((ValueValidator.Valid) r).value();
        }
        return reviews.decide(id, caseIndex, fieldId, action, value);
    }

    public JsonNode duplicates() {
        Path f = props.outPath().resolve("duplicates.json");
        return Files.exists(f) ? readJson(f) : mapper.createObjectNode().set("groups", mapper.createArrayNode());
    }

    private Progress progress(String id, Optional<ExtractionOutput> out) {
        int total = out.map(o -> o.cases().stream().mapToInt(c -> c.fields().size()).sum()).orElse(0);
        int reviewed = out.isEmpty() ? 0 : reviews.decisions(id).size();
        return new Progress(Math.min(reviewed, total), total);
    }

    private Optional<ExtractionOutput> output(String id) {
        Path f = props.outPath().resolve(id + ".json");
        if (!Files.exists(f)) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readValue(f.toFile(), ExtractionOutput.class));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read output " + f, e);
        }
    }

    private static String title(SourceDocument doc) {
        return doc.hasText() ? DocumentTitles.titleOf(doc.readText()) : doc.id() + " (no text layer)";
    }

    private JsonNode readJson(Path f) {
        try {
            return mapper.readTree(f.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + f, e);
        }
    }
}
