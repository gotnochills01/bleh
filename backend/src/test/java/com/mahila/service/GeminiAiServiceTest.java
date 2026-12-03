package com.mahila.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GeminiAiServiceTest {
    @Test void reportsMissingBackendKeyWithoutMakingProviderCall() {
        GeminiAiService service = new GeminiAiService();
        ReflectionTestUtils.setField(service, "apiKey", " ");
        GeminiAiService.GenerationResult result = service.generateAnswer("How can I track my cycle?", "en", "GENERAL");
        assertFalse(result.isSuccess());
        assertEquals("MISSING_API_KEY", result.getStatus());
        assertTrue(result.getMessage().contains("GEMINI_API_KEY"));
    }

    @Test void rejectsEmptyPromptWithClearStatus() {
        GeminiAiService service = new GeminiAiService();
        GeminiAiService.GenerationResult result = service.generateAnswer("  ", "en", "GENERAL");
        assertFalse(result.isSuccess());
        assertEquals("EMPTY_PROMPT", result.getStatus());
    }

    @Test void retries503AtMostTwiceThenReturnsFriendlyUnavailableMessage() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> unavailableOne = response(503, "{\"error\":{\"message\":\"temporary overload\"}}");
        HttpResponse<String> unavailableTwo = response(503, "{\"error\":{\"message\":\"temporary overload\"}}");
        HttpResponse<String> unavailableThree = response(503, "{\"error\":{\"message\":\"temporary overload\"}}");
        doReturn(unavailableOne, unavailableTwo, unavailableThree)
                .when(client).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));

        GeminiAiService service = new NoWaitGeminiAiService();
        configure(service, client);
        GeminiAiService.GenerationResult result = service.generateAnswer("question", "en", "GENERAL");

        assertFalse(result.isSuccess());
        assertEquals("PROVIDER_UNAVAILABLE", result.getStatus());
        assertEquals("Gemini is temporarily unavailable. Please try again in a moment.", result.getMessage());
        verify(client, times(3)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test void retriesTransientTimeoutAndReturnsSuccessfulResponse() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> success = response(200,
                "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"OK\"}]}}]}");
        doThrow(new HttpTimeoutException("timed out"))
                .doReturn(success)
                .when(client).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        GeminiAiService service = new NoWaitGeminiAiService();
        configure(service, client);

        GeminiAiService.GenerationResult result = service.generateAnswer("question", "en", "GENERAL");

        assertTrue(result.isSuccess());
        assertEquals("OK", result.getText());
        verify(client, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test void boundsTimeoutRetriesAndReturnsFriendlyTimeoutStatus() throws Exception {
        HttpClient client = mock(HttpClient.class);
        doThrow(new HttpTimeoutException("timed out"))
                .when(client).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        GeminiAiService service = new NoWaitGeminiAiService();
        configure(service, client);

        GeminiAiService.GenerationResult result = service.generateAnswer("question", "en", "GENERAL");

        assertFalse(result.isSuccess());
        assertEquals("PROVIDER_TIMEOUT", result.getStatus());
        assertEquals("Gemini is taking longer than usual. Please try again shortly.", result.getMessage());
        verify(client, times(3)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test void doesNotRetryAuthenticationFailuresAndUsesNativeApiKeyHeader() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> forbidden = response(403, "{\"error\":{\"message\":\"access denied\"}}");
        doReturn(forbidden).when(client).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        GeminiAiService service = new NoWaitGeminiAiService();
        configure(service, client);

        GeminiAiService.GenerationResult result = service.generateAnswer("question", "en", "GENERAL");

        assertEquals("API_KEY_REJECTED", result.getStatus());
        verify(client, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        org.mockito.ArgumentCaptor<HttpRequest> request = org.mockito.ArgumentCaptor.forClass(HttpRequest.class);
        verify(client).send(request.capture(), any(HttpResponse.BodyHandler.class));
        assertEquals("test-key-never-logged", request.getValue().headers().firstValue("x-goog-api-key").orElse(""));
        assertTrue(request.getValue().uri().toString().contains("/v1beta/models/gemini-3.5-flash-lite:generateContent"));
        assertEquals(45, request.getValue().timeout().orElseThrow().toSeconds());
    }

    @Test void providerDiagnosticRedactsTheConfiguredKeyAndUserPrompt() {
        GeminiAiService service = new GeminiAiService();
        String diagnostic = ReflectionTestUtils.invokeMethod(service, "sanitizeProviderMessage",
                "{\"error\":{\"message\":\"request test-key-never-logged included private health prompt\"}}",
                "private health prompt", "test-key-never-logged");

        assertNotNull(diagnostic);
        assertFalse(diagnostic.contains("test-key-never-logged"));
        assertFalse(diagnostic.contains("private health prompt"));
        assertTrue(diagnostic.contains("[redacted]"));
        assertTrue(diagnostic.contains("[prompt redacted]"));
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> response(int status, String body) {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        return response;
    }

    private void configure(GeminiAiService service, HttpClient client) {
        ReflectionTestUtils.setField(service, "httpClient", client);
        ReflectionTestUtils.setField(service, "apiKey", "test-key-never-logged");
        ReflectionTestUtils.setField(service, "model", "gemini-3.5-flash-lite");
    }

    private static class NoWaitGeminiAiService extends GeminiAiService {
        @Override protected void sleepBeforeRetry(int retryNumber) { }
    }
}
