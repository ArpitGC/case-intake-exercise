package dev.caseintake.pipeline;

import dev.caseintake.llm.LlmClient;
import dev.caseintake.llm.LlmException;
import dev.caseintake.llm.LlmRequest;
import dev.caseintake.llm.LlmResponse;
import dev.caseintake.llm.PacedRetryingClient;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PacedRetryingClientTest {

    private static final LlmRequest REQUEST = new LlmRequest("D01.extract", "s", "u");

    private static LlmClient failing(int failures, boolean retryable, long retryAfter, AtomicInteger calls) {
        return new LlmClient() {
            @Override
            public LlmResponse complete(LlmRequest request) {
                if (calls.incrementAndGet() <= failures) {
                    throw new LlmException("HTTP 429", retryable, retryAfter);
                }
                return new LlmResponse("{}", "fake/model");
            }

            @Override
            public String modelId() {
                return "fake/model";
            }
        };
    }

    @Test
    void retriesRateLimitsHonouringTheProvidersWait() {
        AtomicInteger calls = new AtomicInteger();
        List<Long> sleeps = new ArrayList<>();
        PacedRetryingClient client = new PacedRetryingClient(failing(2, true, 30_000, calls), 0, 5, sleeps::add);
        assertThat(client.complete(REQUEST).text()).isEqualTo("{}");
        assertThat(calls.get()).isEqualTo(3);
        assertThat(sleeps).containsExactly(30_000L, 30_000L);
    }

    @Test
    void backsOffExponentiallyWithoutAHint() {
        AtomicInteger calls = new AtomicInteger();
        List<Long> sleeps = new ArrayList<>();
        new PacedRetryingClient(failing(3, true, 0, calls), 0, 5, sleeps::add).complete(REQUEST);
        assertThat(sleeps).containsExactly(2_000L, 4_000L, 8_000L);
    }

    @Test
    void givesUpAfterMaxRetries() {
        AtomicInteger calls = new AtomicInteger();
        PacedRetryingClient client = new PacedRetryingClient(failing(10, true, 0, calls), 0, 2, ms -> { });
        assertThatThrownBy(() -> client.complete(REQUEST)).isInstanceOf(LlmException.class);
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void doesNotRetryNonRetryableErrors() {
        AtomicInteger calls = new AtomicInteger();
        PacedRetryingClient client = new PacedRetryingClient(failing(1, false, 0, calls), 0, 5, ms -> { });
        assertThatThrownBy(() -> client.complete(REQUEST)).isInstanceOf(LlmException.class);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void pacesRequestsToTheConfiguredRate() {
        AtomicInteger calls = new AtomicInteger();
        List<Long> sleeps = new ArrayList<>();
        PacedRetryingClient client = new PacedRetryingClient(failing(0, true, 0, calls), 6, 0, sleeps::add);
        client.complete(REQUEST);
        client.complete(REQUEST);
        assertThat(sleeps).hasSize(1);
        assertThat(sleeps.get(0)).isBetween(9_000L, 10_000L);
    }
}
