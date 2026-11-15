package com.mahila.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahila.exception.AiServiceException;
import com.mahila.dto.AiChatMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GeminiAiServiceTest {

    private static final String MODEL = "gemini-3.5-flash-lite";
    private final ObjectMapper mapper = new ObjectMapper();

    @Mock private GeminiAiService.GeminiTransport transport;

    private GeminiAiService service;

    @BeforeEach
    void setUp() {
        service = new GeminiAiService("test-only-key", MODEL, transport, mapper);
    }

    @Test
    void sendsTheCurrentPromptOnceAndParsesGeminiAnswer() throws Exception {
        when(transport.generate(eq(MODEL), eq("test-only-key"), anyString()))
                .thenReturn(okResponse("A general educational answer."));

        String answer = service.generateAnswer("What is a menstrual cup?", "en", "GENERAL");

        assertEquals("A general educational answer.", answer);
        ArgumentCaptor<String> requestBody = ArgumentCaptor.forClass(String.class);
        verify(transport).generate(eq(MODEL), eq("test-only-key"), requestBody.capture());
        JsonNode json = mapper.readTree(requestBody.getValue());
        assertEquals("What is a menstrual cup?", json.path("contents").path(0)
                .path("parts").path(0).path("text").asText());
        assertEquals(1, json.path("contents").size());
    }

    @Test
    void sendsRecentConversationBeforeTheLatestFollowUpAndIncludesSafetyGuidance() throws Exception {
        when(transport.generate(eq(MODEL), eq("test-only-key"), anyString()))
                .thenReturn(okResponse("Cramps can have several causes. How long have they lasted?"));
        List<AiChatMessage> history = List.of(
                new AiChatMessage("user", "I have cramps during my period."),
                new AiChatMessage("model", "How severe are they and when did they start?")
        );

        service.generateAnswer("They started this morning and are moderate.", "en", "SYMPTOM", history);

        ArgumentCaptor<String> requestBody = ArgumentCaptor.forClass(String.class);
        verify(transport).generate(eq(MODEL), eq("test-only-key"), requestBody.capture());
        JsonNode json = mapper.readTree(requestBody.getValue());
        JsonNode contents = json.path("contents");
        assertEquals(3, contents.size());
        assertEquals("I have cramps during my period.", contents.get(0).path("parts").get(0).path("text").asText());
        assertEquals("model", contents.get(1).path("role").asText());
        assertEquals("They started this morning and are moderate.",
                contents.get(2).path("parts").get(0).path("text").asText());

        String instructions = json.path("systemInstruction").path("parts").get(0).path("text").asText();
        assertTrue(instructions.contains("PCOS/PCOD"));
        assertTrue(instructions.contains("severe pelvic pain, fainting, heavy bleeding"));
        assertTrue(instructions.contains("Ask only a concise, relevant follow-up question"));
        assertTrue(instructions.contains("Never recommend prescription medicines or dosages"));
        assertTrue(instructions.contains("not a doctor"));
    }

    @Test
    void differentQuestionsProduceDifferentGeminiRequestBodiesAndAnswers() throws Exception {
        when(transport.generate(eq(MODEL), eq("test-only-key"), anyString()))
                .thenAnswer(invocation -> {
                    JsonNode request = mapper.readTree(invocation.getArgument(2, String.class));
                    String prompt = request.path("contents").path(0).path("parts").path(0).path("text").asText();
                    return okResponse("Answer for: " + prompt);
                });

        String first = service.generateAnswer("Why do cramps happen?", "en", "SYMPTOM");
        String second = service.generateAnswer("How can I track my cycle?", "en", "GENERAL");

        assertEquals("Answer for: Why do cramps happen?", first);
        assertEquals("Answer for: How can I track my cycle?", second);
        ArgumentCaptor<String> bodies = ArgumentCaptor.forClass(String.class);
        verify(transport, times(2)).generate(eq(MODEL), eq("test-only-key"), bodies.capture());
        List<JsonNode> requests = bodies.getAllValues().stream().map(body -> {
            try {
                return mapper.readTree(body);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }).toList();
        assertNotEquals(requests.get(0).path("contents").path(0).path("parts").path(0).path("text").asText(),
                requests.get(1).path("contents").path(0).path("parts").path(0).path("text").asText());
    }

    @Test
    void quotaErrorsAreReturnedAsRateLimitsWithoutProviderDetails() throws Exception {
        when(transport.generate(eq(MODEL), anyString(), anyString()))
                .thenReturn(new GeminiAiService.GeminiTransport.Response(429, "private provider details"));

        AiServiceException exception = assertThrows(AiServiceException.class,
                () -> service.generateAnswer("Question", "en", "GENERAL"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatus());
        assertFalse(exception.getMessage().contains("private provider details"));
    }

    @Test
    void invalidApiKeyErrorsDoNotExposeProviderBodyOrSecret() throws Exception {
        when(transport.generate(eq(MODEL), anyString(), anyString()))
                .thenReturn(new GeminiAiService.GeminiTransport.Response(403, "test-only-key invalid"));

        AiServiceException exception = assertThrows(AiServiceException.class,
                () -> service.generateAnswer("Question", "en", "GENERAL"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatus());
        assertFalse(exception.getMessage().contains("test-only-key"));
        assertFalse(exception.getMessage().contains("invalid"));
    }

    @Test
    void timeoutsReturnGatewayTimeout() throws Exception {
        when(transport.generate(eq(MODEL), anyString(), anyString()))
                .thenThrow(new HttpTimeoutException("timeout"));

        AiServiceException exception = assertThrows(AiServiceException.class,
                () -> service.generateAnswer("Question", "en", "GENERAL"));

        assertEquals(HttpStatus.GATEWAY_TIMEOUT, exception.getStatus());
    }

    @Test
    void networkErrorsReturnSafeBadGatewayMessage() throws Exception {
        when(transport.generate(eq(MODEL), anyString(), anyString()))
                .thenThrow(new IOException("contains no credential or prompt"));

        AiServiceException exception = assertThrows(AiServiceException.class,
                () -> service.generateAnswer("Question", "en", "GENERAL"));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        assertFalse(exception.getMessage().contains("credential or prompt"));
    }

    @Test
    void missingApiKeyFailsClearlyWithoutCallingGemini() {
        GeminiAiService unconfigured = new GeminiAiService(" ", MODEL, transport, mapper);

        AiServiceException exception = assertThrows(AiServiceException.class,
                () -> unconfigured.generateAnswer("Question", "en", "GENERAL"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatus());
        assertTrue(exception.getMessage().contains("not configured"));
        verifyNoInteractions(transport);
    }

    private GeminiAiService.GeminiTransport.Response okResponse(String text) throws Exception {
        String body = mapper.writeValueAsString(java.util.Map.of(
                "candidates", List.of(java.util.Map.of("content", java.util.Map.of(
                        "parts", List.of(java.util.Map.of("text", text)))))));
        return new GeminiAiService.GeminiTransport.Response(200, body);
    }
}
