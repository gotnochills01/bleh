package com.mahila.service;

import com.mahila.dto.AiChatRequest;
import com.mahila.dto.AiChatResponse;
import com.mahila.exception.AiServiceException;
import com.mahila.dto.AiChatMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiAssistantServiceTest {

    @Mock private GeminiAiService geminiAiService;

    @Test
    void returnsTheAnswerForTheCurrentRequest() {
        AiAssistantService assistant = new AiAssistantService(geminiAiService);
        AiChatRequest request = AiChatRequest.builder()
                .prompt("How does cycle tracking work?")
                .category("GENERAL")
                .language("en")
                .build();
        when(geminiAiService.generateAnswer("How does cycle tracking work?", "en", "GENERAL"))
                .thenReturn("Track the first day of each period.");

        AiChatResponse response = assistant.generateResponse(request);

        assertEquals("Track the first day of each period.", response.getResponse());
        assertTrue(response.getDisclaimer().contains("does not provide or confirm a medical diagnosis"));
        verify(geminiAiService).generateAnswer(eq("How does cycle tracking work?"), eq("en"), eq("GENERAL"), eq(null));
    }

    @Test
    void forwardsRecentConversationForAContextualFollowUp() {
        AiAssistantService assistant = new AiAssistantService(geminiAiService);
        AiChatMessage previousQuestion = new AiChatMessage("user", "My period is late.");
        AiChatMessage previousAnswer = new AiChatMessage("model", "How long are your usual cycles?");
        AiChatRequest request = AiChatRequest.builder()
                .prompt("Usually about 30 days.")
                .history(java.util.List.of(previousQuestion, previousAnswer))
                .build();
        when(geminiAiService.generateAnswer(eq("Usually about 30 days."), eq("en"), eq("GENERAL"),
                eq(request.getHistory()))).thenReturn("Cycle timing can vary; a pregnancy test may be appropriate if pregnancy is possible.");

        AiChatResponse response = assistant.generateResponse(request);

        assertTrue(response.getResponse().contains("Cycle timing"));
        verify(geminiAiService).generateAnswer("Usually about 30 days.", "en", "GENERAL", request.getHistory());
    }

    @Test
    void propagatesAiFailureInsteadOfCreatingAKeywordFallback() {
        AiAssistantService assistant = new AiAssistantService(geminiAiService);
        AiChatRequest request = AiChatRequest.builder()
                .prompt("What should I do about cramps?")
                .build();
        when(geminiAiService.generateAnswer("What should I do about cramps?", "en", "GENERAL", null))
                .thenThrow(new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "AI not configured."));

        AiServiceException exception = assertThrows(AiServiceException.class,
                () -> assistant.generateResponse(request));

        assertEquals("AI not configured.", exception.getMessage());
        verify(geminiAiService).generateAnswer("What should I do about cramps?", "en", "GENERAL", null);
    }
}
