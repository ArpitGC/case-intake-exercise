package dev.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small JSON-over-HTTP helper shared by the provider clients. Maps HTTP failures to {@link LlmException}. */
final class HttpJson {

    private static final Pattern SECONDS = Pattern.compile("(\\d+(?:\\.\\d+)?)s");

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final Duration timeout;

    HttpJson(ObjectMapper mapper, Duration timeout) {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
        this.mapper = mapper;
        this.timeout = timeout;
    }

    JsonNode post(String url, Map<String, String> headers, JsonNode body) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            headers.forEach(b::header);
            HttpResponse<String> res = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            int status = res.statusCode();
            if (status == 429 || status >= 500) {
                long wait = retryAfter(res).orElse(0L);
                throw new LlmException("HTTP " + status + ": " + abbreviate(res.body()), true, wait);
            }
            if (status >= 300) {
                throw new LlmException("HTTP " + status + ": " + abbreviate(res.body()), false, 0);
            }
            return mapper.readTree(res.body());
        } catch (IOException e) {
            throw new LlmException("Network error calling " + safeUrl(url) + ": " + e.getMessage(), true, 0);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrupted", e);
        }
    }

    /** Retry-After header, or Gemini's RetryInfo "retryDelay": "37s" in the error body. */
    private Optional<Long> retryAfter(HttpResponse<String> res) {
        Optional<String> header = res.headers().firstValue("retry-after");
        if (header.isPresent()) {
            try {
                return Optional.of((long) (Double.parseDouble(header.get()) * 1000));
            } catch (NumberFormatException ignored) {
                // an HTTP date; fall through to the body
            }
        }
        int i = res.body().indexOf("retryDelay");
        if (i >= 0) {
            Matcher m = SECONDS.matcher(res.body().substring(i, Math.min(res.body().length(), i + 40)));
            if (m.find()) {
                return Optional.of((long) (Double.parseDouble(m.group(1)) * 1000));
            }
        }
        return Optional.empty();
    }

    private static String abbreviate(String s) {
        return s.length() > 600 ? s.substring(0, 600) + "..." : s;
    }

    private static String safeUrl(String url) {
        int q = url.indexOf('?');
        return q < 0 ? url : url.substring(0, q);
    }
}
