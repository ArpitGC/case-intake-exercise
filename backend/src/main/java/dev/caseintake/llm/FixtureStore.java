package dev.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Recorded model exchanges, one file per call: fixtures/&lt;key&gt;.json.
 * <p>
 * Each recording holds the request body, the response body, and the answer text. Before a recording is
 * written, the API key is removed wherever it occurs; keys travel in headers, which are not recorded,
 * so this is a second line of defence.
 */
public final class FixtureStore {

    public static final String REDACTED = "[REDACTED]";
    private static final Pattern SAFE_KEY = Pattern.compile("[A-Za-z0-9._-]+");

    private final Path dir;
    private final ObjectMapper mapper;

    public FixtureStore(Path dir, ObjectMapper mapper) {
        this.dir = dir;
        this.mapper = mapper;
    }

    public record Recording(String key, String modelId, String text) {
    }

    public void save(LlmRequest request, LlmResponse response, String secretToRedact) {
        ObjectNode root = mapper.createObjectNode();
        root.put("key", request.key());
        root.put("model", response.modelId());
        root.put("recorded_at", Instant.now().toString());
        ObjectNode req = root.putObject("request");
        req.put("system_prompt", request.systemPrompt());
        req.put("user_prompt", request.userPrompt());
        if (response.rawRequest() != null) {
            req.set("http_body", response.rawRequest());
        }
        ObjectNode res = root.putObject("response");
        res.put("text", response.text());
        if (response.rawResponse() != null) {
            res.set("http_body", response.rawResponse());
        }
        try {
            String json = dev.caseintake.extraction.PrettyJson.writer(mapper).writeValueAsString(root);
            if (secretToRedact != null && !secretToRedact.isBlank()) {
                json = json.replace(secretToRedact, REDACTED);
            }
            Files.createDirectories(dir);
            Files.writeString(fileFor(request.key()), json + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write fixture " + request.key(), e);
        }
    }

    public Optional<Recording> load(String key) {
        Path file = fileFor(key);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            JsonNode root = mapper.readTree(file.toFile());
            return Optional.of(new Recording(key, root.path("model").asText(), root.path("response").path("text").asText()));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read fixture " + file, e);
        }
    }

    public Path fileFor(String key) {
        if (!SAFE_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Unsafe fixture key: " + key);
        }
        return dir.resolve(key + ".json");
    }
}
