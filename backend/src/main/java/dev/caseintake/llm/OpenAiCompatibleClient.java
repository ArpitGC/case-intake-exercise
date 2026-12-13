package dev.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.util.Map;

/**
 * Any provider that speaks the OpenAI chat-completions protocol: OpenAI, Groq, OpenRouter, Together,
 * or a local Ollama (base URL http://localhost:11434/v1, no key needed).
 */
public final class OpenAiCompatibleClient implements LlmClient {

    public static final String PROVIDER = "openai-compatible";
    private static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";

    private final HttpJson http;
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final double temperature;

    public OpenAiCompatibleClient(ObjectMapper mapper, LlmProperties props, String apiKey) {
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
        body.put("model", model);
        body.put("temperature", temperature);
        body.putObject("response_format").put("type", "json_object");
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", request.systemPrompt());
        messages.addObject().put("role", "user").put("content", request.userPrompt());

        Map<String, String> headers = apiKey == null || apiKey.isBlank() ? Map.of() : Map.of("Authorization", "Bearer " + apiKey);
        JsonNode res = http.post(baseUrl + "/chat/completions", headers, body);
        String text = res.path("choices").path(0).path("message").path("content").asText("");
        if (text.isBlank()) {
            throw new LlmException("Model returned no text: " + res.path("choices").path(0), false, 0);
        }
        return new LlmResponse(text, modelId(), body, res);
    }

    @Override
    public String modelId() {
        return PROVIDER + "/" + model;
    }
}
