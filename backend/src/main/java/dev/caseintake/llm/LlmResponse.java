package dev.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * @param text        the model's answer text (expected to be JSON)
 * @param modelId     provider/model that produced it
 * @param rawRequest  the HTTP request body as sent, for the recording (never contains the key: keys go in headers)
 * @param rawResponse the HTTP response body as received, for the recording
 */
public record LlmResponse(String text, String modelId, JsonNode rawRequest, JsonNode rawResponse) {

    public LlmResponse(String text, String modelId) {
        this(text, modelId, null, null);
    }
}
