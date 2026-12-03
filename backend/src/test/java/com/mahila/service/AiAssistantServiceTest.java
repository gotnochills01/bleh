package com.mahila.service;

import com.mahila.dto.AiChatRequest;
import com.mahila.dto.AiChatResponse;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiAssistantServiceTest {
    @Test void surfacesGeminiUnavailableReasonInsteadOfInventingFallback() {
        GeminiAiService gemini = mock(GeminiAiService.class);
        when(gemini.generateAnswer("question", "en", "GENERAL"))
                .thenReturn(GeminiAiService.GenerationResult.failure("MODEL_UNAVAILABLE", "Check MAHILA_GEMINI_MODEL."));
        AiAssistantService service = new AiAssistantService(gemini);
        AiChatResponse response = service.generateResponse(AiChatRequest.builder().prompt("question").build());
        assertEquals("MODEL_UNAVAILABLE", response.getStatus());
        assertEquals("Check MAHILA_GEMINI_MODEL.", response.getResponse());
        assertNotNull(response.getDisclaimer());
    }

    @Test void preservesGeminiGeneratedAnswerAndMarksItSuccessful() {
        GeminiAiService gemini = mock(GeminiAiService.class);
        when(gemini.generateAnswer("question", "en", "GENERAL"))
                .thenReturn(GeminiAiService.GenerationResult.success("Provider answer"));
        AiChatResponse response = new AiAssistantService(gemini)
                .generateResponse(AiChatRequest.builder().prompt("question").build());
        assertEquals("OK", response.getStatus());
        assertEquals("Provider answer", response.getResponse());
    }
}
