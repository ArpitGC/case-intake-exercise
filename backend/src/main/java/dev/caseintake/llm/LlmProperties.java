package dev.caseintake.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Model configuration. Switching provider or model is a change here (application.yml or environment), not in code.
 *
 * @param provider          {@code gemini} or {@code openai-compatible} (OpenAI, Groq, OpenRouter, Ollama, ...)
 * @param model             model name at that provider
 * @param baseUrl           API base URL; each provider has a default
 * @param apiKeyEnv         name of the environment variable that holds the key; the key itself is never in config
 * @param requestsPerMinute pacing, to stay under free-tier limits
 * @param maxRetries        retries on rate limits (429) and server errors (5xx)
 * @param timeoutSeconds    per request
 * @param temperature       sampling temperature; 0 for repeatable extraction
 */
@ConfigurationProperties(prefix = "llm")
public record LlmProperties(
        String provider,
        String model,
        String baseUrl,
        String apiKeyEnv,
        int requestsPerMinute,
        int maxRetries,
        int timeoutSeconds,
        double temperature) {
}
