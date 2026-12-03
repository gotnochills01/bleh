package com.mahila.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class GeminiAiService {
    private static final Logger log = LoggerFactory.getLogger(GeminiAiService.class);
    private static final Duration PROVIDER_TIMEOUT = Duration.ofSeconds(45);
    private static final Duration OVERALL_REQUEST_TIMEOUT = Duration.ofSeconds(60);
    private static final int MAX_TRANSIENT_RETRIES = 2;
    private static final long RETRY_JITTER_MAX_MILLIS = 250;
    private HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${mahila.ai.gemini.api-key:}")
    private String apiKey;

    @Value("${mahila.ai.gemini.model:gemini-3.5-flash-lite}")
    private String model;

    public GenerationResult generateAnswer(String prompt, String language, String category) {
        if (prompt == null || prompt.isBlank()) return GenerationResult.failure("EMPTY_PROMPT", "Enter a question to get a Gemini response.");
        if (apiKey == null || apiKey.isBlank()) return GenerationResult.failure("MISSING_API_KEY", "Gemini is not configured on the backend. Set GEMINI_API_KEY in the backend process and restart it.");

        try {
            StringBuilder systemInstruction = new StringBuilder(
                    "You are Mahila AI, a women's health assistant. Provide concise, respectful, general wellness information only. " +
                    "Do not diagnose medical conditions or claim personal medical certainty. Encourage professional care for concerning symptoms. " +
                    "Use language code " + (language == null || language.isBlank() ? "en" : language) + "."
            );
            if (category != null && !category.isBlank()) systemInstruction.append(" Focus on: ").append(category).append('.');

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("contents", new Object[]{Map.of("role", "user", "parts", new Object[]{Map.of("text", prompt)})});
            payload.put("systemInstruction", Map.of("parts", new Object[]{Map.of("text", systemInstruction.toString())}));
            payload.put("generationConfig", Map.of("temperature", 0.3, "topK", 40, "topP", 0.9, "maxOutputTokens", 600));

            String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
            URI uri = URI.create(endpoint);
            String requestBody = objectMapper.writeValueAsString(payload);
            long deadlineNanos = System.nanoTime() + OVERALL_REQUEST_TIMEOUT.toNanos();
            for (int attempt = 0; ; attempt++) {
                long remainingNanos = deadlineNanos - System.nanoTime();
                if (remainingNanos <= 0) return providerTimeoutResult();
                Duration requestTimeout = Duration.ofNanos(Math.min(PROVIDER_TIMEOUT.toNanos(), remainingNanos));
                HttpRequest request = HttpRequest.newBuilder().uri(uri)
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", apiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                        .timeout(requestTimeout).build();
                HttpResponse<String> response;
                try {
                    response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                } catch (HttpTimeoutException timeout) {
                    if (attempt < MAX_TRANSIENT_RETRIES) {
                        log.warn("Gemini generateContent timed out for model {} (attempt {}/{}); retrying.",
                                safeModelForLogs(), attempt + 1, MAX_TRANSIENT_RETRIES + 1);
                        sleepBeforeRetry(attempt + 1);
                        continue;
                    }
                    return providerTimeoutResult();
                }
                int status = response.statusCode();
                if (status >= 200 && status < 300) return parseSuccess(response.body());

                String diagnostic = sanitizeProviderMessage(response.body(), prompt, apiKey);
                log.warn("Gemini generateContent returned HTTP {} for model {} (attempt {}/{}): {}",
                        status, safeModelForLogs(), attempt + 1, MAX_TRANSIENT_RETRIES + 1, diagnostic);
                if (status == 503 && attempt < MAX_TRANSIENT_RETRIES) {
                    sleepBeforeRetry(attempt + 1);
                    continue;
                }
                if (status == 503) {
                    return GenerationResult.failure("PROVIDER_UNAVAILABLE",
                            "Gemini is temporarily unavailable. Please try again in a moment.");
                }
                return failureForStatus(status, response.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return GenerationResult.failure("REQUEST_INTERRUPTED", "The Gemini request was interrupted. Please try again.");
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Gemini generateContent request failed for model {}: {}", safeModelForLogs(), e.getClass().getSimpleName());
            return GenerationResult.failure("PROVIDER_CONNECTION_ERROR", "The backend could not reach Gemini. Check the backend internet connection and try again.");
        }
    }

    private GenerationResult providerTimeoutResult() {
        log.warn("Gemini generateContent timed out for model {} within the {} second total request budget.",
                safeModelForLogs(), OVERALL_REQUEST_TIMEOUT.toSeconds());
        return GenerationResult.failure("PROVIDER_TIMEOUT",
                "Gemini is taking longer than usual. Please try again shortly.");
    }

    private GenerationResult parseSuccess(String responseBody) throws IOException {

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            StringBuilder answer = new StringBuilder();
            if (parts.isArray()) for (JsonNode part : parts) {
                String text = part.path("text").asText("");
                if (!text.isBlank()) {
                    if (answer.length() > 0) answer.append('\n');
                    answer.append(text.trim());
                }
            }
            if (answer.length() == 0) return GenerationResult.failure("EMPTY_PROVIDER_RESPONSE", "Gemini returned no text. Try rephrasing your question.");
            return GenerationResult.success(answer.toString());
    }

    protected void sleepBeforeRetry(int retryNumber) throws InterruptedException {
        long exponentialDelay = 500L * (1L << Math.max(0, retryNumber - 1));
        long jitter = ThreadLocalRandom.current().nextLong(RETRY_JITTER_MAX_MILLIS + 1);
        Thread.sleep(exponentialDelay + jitter);
    }

    private String safeModelForLogs() {
        return model != null && model.matches("[A-Za-z0-9._-]{1,80}") ? model : "<invalid-model-name>";
    }

    private String sanitizeProviderMessage(String responseBody, String prompt, String key) {
        String message = "provider returned no diagnostic message";
        try {
            String candidate = objectMapper.readTree(responseBody).path("error").path("message").asText("");
            if (!candidate.isBlank()) message = candidate;
        } catch (Exception ignored) {
            // Keep the diagnostic generic when the response is not a valid provider error document.
        }
        if (key != null && !key.isBlank()) message = message.replace(key, "[redacted]");
        if (prompt != null && !prompt.isBlank()) message = message.replace(prompt, "[prompt redacted]");
        message = message.replaceAll("[\\r\\n\\t\\p{Cntrl}]", " ")
                .replaceAll("(?i)(key|token|authorization)\\s*[:=]\\s*[^ ,;]+", "$1=[redacted]")
                .trim();
        return message.length() > 240 ? message.substring(0, 240) : message;
    }

    private GenerationResult failureForStatus(int code, String responseBody) {
        if (code == 400) return GenerationResult.failure("PROVIDER_BAD_REQUEST", "Gemini rejected the request (HTTP 400). Check the configured model and request settings.");
        if (code == 401 || code == 403) return GenerationResult.failure("API_KEY_REJECTED", "Gemini rejected the configured API key (HTTP " + code + "). Check the key and Gemini API access in Google AI Studio.");
        if (code == 404) return GenerationResult.failure("MODEL_UNAVAILABLE", "The configured Gemini model was not found (HTTP 404). Check MAHILA_GEMINI_MODEL.");
        if (code == 429) {
            String errorMsg = "";
            try {
                errorMsg = objectMapper.readTree(responseBody).path("error").path("message").asText("").toLowerCase();
            } catch (Exception ignored) {}
            
            String status = "QUOTA_OR_RATE_LIMIT";
            String detail = "AI usage limit reached. Please try again later.";
            if (errorMsg.contains("day") || errorMsg.contains("daily") || errorMsg.contains("quota") || errorMsg.contains("exceeded")) {
                status = "QUOTA_EXCEEDED";
                detail = "AI usage limit reached (Daily project quota or limit exceeded). Please try again later.";
            } else if (errorMsg.contains("minute") || errorMsg.contains("rate") || errorMsg.contains("rpm")) {
                status = "RATE_LIMIT_EXCEEDED";
                detail = "AI usage limit reached (Requests-per-minute rate limit exceeded). Please try again later.";
            }
            return GenerationResult.failure(status, detail);
        }
        if (code >= 500) return GenerationResult.failure("PROVIDER_SERVER_ERROR", "Gemini returned a temporary server error (HTTP " + code + "). Please try again later.");
        return GenerationResult.failure("PROVIDER_HTTP_ERROR", "Gemini returned HTTP " + code + ". Check backend logs and Google AI Studio configuration.");
    }

    public static final class GenerationResult {
        private final String text;
        private final String status;
        private final String message;
        private GenerationResult(String text, String status, String message) { this.text = text; this.status = status; this.message = message; }
        public static GenerationResult success(String text) { return new GenerationResult(text, "OK", null); }
        public static GenerationResult failure(String status, String message) { return new GenerationResult(null, status, message); }
        public boolean isSuccess() { return "OK".equals(status); }
        public String getText() { return text; }
        public String getStatus() { return status; }
        public String getMessage() { return message; }
    }
}
