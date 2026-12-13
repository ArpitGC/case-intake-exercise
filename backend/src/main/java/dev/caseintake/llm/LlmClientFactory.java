package dev.caseintake.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/** Builds the model client from configuration. The only place that knows which providers exist. */
@Component
public class LlmClientFactory {

    private final LlmProperties props;
    private final ObjectMapper mapper;

    public LlmClientFactory(LlmProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    /** The configured provider, paced and retrying, recording every exchange. */
    public LlmClient recordingLiveClient(Path fixturesDir) {
        String key = apiKey();
        LlmClient provider = switch (props.provider()) {
            case GeminiClient.PROVIDER -> new GeminiClient(mapper, props, requireKey(key));
            case OpenAiCompatibleClient.PROVIDER -> new OpenAiCompatibleClient(mapper, props, key);
            default -> throw new IllegalStateException("Unknown llm.provider '" + props.provider()
                    + "'; use " + GeminiClient.PROVIDER + " or " + OpenAiCompatibleClient.PROVIDER);
        };
        LlmClient paced = new PacedRetryingClient(provider, props.requestsPerMinute(), props.maxRetries(), Thread::sleep);
        return new RecordingClient(paced, new FixtureStore(fixturesDir, mapper), key);
    }

    public LlmClient replayClient(Path fixturesDir) {
        return new ReplayClient(new FixtureStore(fixturesDir, mapper));
    }

    private String apiKey() {
        return props.apiKeyEnv() == null || props.apiKeyEnv().isBlank() ? null : System.getenv(props.apiKeyEnv());
    }

    private String requireKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("Set the API key in the environment variable " + props.apiKeyEnv());
        }
        return key;
    }
}
