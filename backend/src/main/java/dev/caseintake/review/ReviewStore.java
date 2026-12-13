package dev.caseintake.review;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reviewer decisions, kept apart from the model output: out/ stays exactly what the pipeline produced,
 * and a decision never overwrites a model value. One file per document under the review-state folder.
 */
public final class ReviewStore {

    private static final TypeReference<LinkedHashMap<String, Decision>> TYPE = new TypeReference<>() {
    };

    private final Path dir;
    private final ObjectMapper mapper;
    private final Map<String, Map<String, Decision>> cache = new ConcurrentHashMap<>();

    public ReviewStore(Path dir, ObjectMapper mapper) {
        this.dir = dir;
        this.mapper = mapper;
    }

    public enum Action {
        accepted, rejected, edited
    }

    /** A reviewer decision on one field. {@code value} is set only for an edit. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Decision(Action action, JsonNode value, String updatedAt) {
    }

    public static String key(int caseIndex, String fieldId) {
        return caseIndex + "/" + fieldId;
    }

    public synchronized Map<String, Decision> decisions(String documentId) {
        return Map.copyOf(load(documentId));
    }

    public synchronized Decision decide(String documentId, int caseIndex, String fieldId, Action action, JsonNode value) {
        Map<String, Decision> doc = load(documentId);
        Decision d = new Decision(action, value, Instant.now().toString());
        doc.put(key(caseIndex, fieldId), d);
        save(documentId, doc);
        return d;
    }

    public synchronized void clear(String documentId, int caseIndex, String fieldId) {
        Map<String, Decision> doc = load(documentId);
        if (doc.remove(key(caseIndex, fieldId)) != null) {
            save(documentId, doc);
        }
    }

    private Map<String, Decision> load(String documentId) {
        return cache.computeIfAbsent(documentId, id -> {
            Path f = dir.resolve(id + ".json");
            if (!Files.exists(f)) {
                return new LinkedHashMap<>();
            }
            try {
                return mapper.readValue(f.toFile(), TYPE);
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read review state " + f, e);
            }
        });
    }

    private void save(String documentId, Map<String, Decision> doc) {
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(documentId + ".json"),
                    dev.caseintake.extraction.PrettyJson.writer(mapper).writeValueAsString(doc), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write review state for " + documentId, e);
        }
    }
}
