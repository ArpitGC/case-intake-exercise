package dev.caseintake.llm;

public class LlmException extends RuntimeException {

    private final boolean retryable;
    private final long retryAfterMillis;

    public LlmException(String message, boolean retryable, long retryAfterMillis) {
        super(message);
        this.retryable = retryable;
        this.retryAfterMillis = retryAfterMillis;
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
        this.retryable = false;
        this.retryAfterMillis = 0;
    }

    public boolean retryable() {
        return retryable;
    }

    /** Wait the provider asked for, or 0 when it did not say. */
    public long retryAfterMillis() {
        return retryAfterMillis;
    }
}
