package dev.caseintake.llm;

/** Calls the real model and records every exchange under fixtures/. */
public final class RecordingClient implements LlmClient {

    private final LlmClient delegate;
    private final FixtureStore store;
    private final String secretToRedact;

    public RecordingClient(LlmClient delegate, FixtureStore store, String secretToRedact) {
        this.delegate = delegate;
        this.store = store;
        this.secretToRedact = secretToRedact;
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        LlmResponse response = delegate.complete(request);
        store.save(request, response, secretToRedact);
        return response;
    }

    @Override
    public String modelId() {
        return delegate.modelId();
    }
}
