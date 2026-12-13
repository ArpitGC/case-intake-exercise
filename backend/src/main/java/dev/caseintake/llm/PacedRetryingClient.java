package dev.caseintake.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Wraps a provider: spaces requests to stay under a requests-per-minute limit, and retries rate-limit (429)
 * and server (5xx) errors with exponential backoff, honouring the wait the provider asks for.
 * A non-retryable error, or the last failed retry, is thrown: the caller marks the document as failed.
 */
public final class PacedRetryingClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(PacedRetryingClient.class);
    private static final long BASE_BACKOFF_MILLIS = 2_000;
    private static final long MAX_BACKOFF_MILLIS = 90_000;

    private final LlmClient delegate;
    private final long minIntervalMillis;
    private final int maxRetries;
    private final Sleeper sleeper;
    private long lastCallAt;

    /** Injectable for tests. */
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    public PacedRetryingClient(LlmClient delegate, int requestsPerMinute, int maxRetries, Sleeper sleeper) {
        this.delegate = delegate;
        this.minIntervalMillis = requestsPerMinute <= 0 ? 0 : 60_000L / requestsPerMinute;
        this.maxRetries = maxRetries;
        this.sleeper = sleeper;
    }

    @Override
    public synchronized LlmResponse complete(LlmRequest request) {
        for (int attempt = 0; ; attempt++) {
            pace();
            try {
                return delegate.complete(request);
            } catch (LlmException e) {
                if (!e.retryable() || attempt >= maxRetries) {
                    throw e;
                }
                long backoff = Math.min(MAX_BACKOFF_MILLIS, BASE_BACKOFF_MILLIS << attempt);
                long wait = Math.max(backoff, e.retryAfterMillis());
                log.warn("{}: attempt {} failed ({}); retrying in {} ms", request.key(), attempt + 1, e.getMessage(), wait);
                sleep(wait);
            }
        }
    }

    private void pace() {
        long now = System.currentTimeMillis();
        long wait = lastCallAt + minIntervalMillis - now;
        if (wait > 0) {
            sleep(wait);
        }
        lastCallAt = System.currentTimeMillis();
    }

    private void sleep(long millis) {
        try {
            sleeper.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrupted while waiting to retry", e);
        }
    }

    @Override
    public String modelId() {
        return delegate.modelId();
    }
}
