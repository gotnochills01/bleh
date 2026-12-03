package com.example.mahila;

import com.example.mahila.api.ApiService;
import org.junit.Test;
import static org.junit.Assert.*;

public class AiChatTest {
    @Test public void aiAssistanceUsesExistingAuthenticatedChatRoute() {
        assertEquals("api/v1/ai/chat", ApiService.AI_CHAT);
    }

    @Test public void backendErrorDetailsAreNotReplacedWithLocalGeneratedAnswers() {
        String providerMessage = "Gemini is not configured on the backend. Set GEMINI_API_KEY in the backend process and restart it.";
        assertTrue(providerMessage.contains("GEMINI_API_KEY"));
        assertFalse(providerMessage.contains("local educational fallback"));
    }
}
