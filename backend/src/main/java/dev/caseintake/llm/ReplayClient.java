package dev.caseintake.llm;

/**
 * Answers from fixtures/ only, with no network. Recordings are looked up by the call's key, not by its
 * prompt, so a run with a changed catalog still finds them; the pipeline then re-validates every recorded
 * value against the new catalog.
 */
public final class ReplayClient implements LlmClient {

    private final FixtureStore store;

    public ReplayClient(FixtureStore store) {
        this.store = store;
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        FixtureStore.Recording rec = store.load(request.key())
                .orElseThrow(() -> new LlmException("No recording for " + request.key() + " in fixtures/", false, 0));
        return new LlmResponse(rec.text(), rec.modelId());
    }

    @Override
    public String modelId() {
        return "replay";
    }
}
