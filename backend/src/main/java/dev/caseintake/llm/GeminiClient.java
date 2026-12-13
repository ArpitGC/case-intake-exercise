package dev.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.util.Map;

/** Google Gemini, generateContent endpoint, JSON response mode. The key travels in a header, never in the URL. */
public final class GeminiClient implements LlmClient {

    public static final String PROVIDER = "gemini";
    private static final String DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    private final HttpJson http;
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final double temperature;

    public GeminiClient(ObjectMapper mapper, LlmProperties props, String apiKey) {
        this.http = new HttpJson(mapper, Duration.ofSeconds(props.timeoutSeconds()));
        this.mapper = mapper;
        this.baseUrl = props.baseUrl() == null || props.baseUrl().isBlank() ? DEFAULT_BASE_URL : props.baseUrl();
        this.model = props.model();
        this.apiKey = apiKey;
        this.temperature = props.temperature();
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        ObjectNode body = mapper.createObjectNode();
        body.putObject("systemInstruction").putArray("parts").addObject().put("text", request.systemPrompt());
        ObjectNode content = body.putArray("contents").addObject();
        content.put("role", "user");
        content.putArray("parts").addObject().put("text", request.userPrompt());
        ObjectNode config = body.putObject("generationConfig");
        config.put("temperature", temperature);
        config.put("responseMimeType", "application/json");

        JsonNode res = http.post(baseUrl + "/models/" + model + ":generateContent", Map.of("x-goog-api-key", apiKey), body);

        JsonNode candidate = res.path("candidates").path(0);
        String finish = candidate.path("finishReason").asText("");
        StringBuilder text = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            if (!part.path("thought").asBoolean(false)) {
                text.append(part.path("text").asText(""));
            }
        }
        if (text.isEmpty()) {
            throw new LlmException("Gemini returned no text (finishReason=" + finish + ", promptFeedback=" + res.path("promptFeedback") + ")", false, 0);
        }
        return new LlmResponse(text.toString(), modelId(), body, res);
    }

    @Override
    public String modelId() {
        return PROVIDER + "/" + model;
    }
}
