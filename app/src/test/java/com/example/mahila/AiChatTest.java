package com.example.mahila;

import com.example.mahila.api.AiChatResponseFormatter;

import org.junit.Test;
import static org.junit.Assert.*;

public class AiChatTest {

    @Test
    public void formatsCurrentAiAnswerWithDisclaimer() {
        assertEquals("Answer for this question.\n\nGeneral information only.",
                AiChatResponseFormatter.format(" Answer for this question. ", " General information only. "));
    }

    @Test
    public void formatsAnswerWithoutOptionalDisclaimer() {
        assertEquals("Current answer", AiChatResponseFormatter.format("Current answer", ""));
    }

    @Test
    public void emptyResponseFailsInsteadOfShowingAnAnswer() {
        assertThrows(IllegalArgumentException.class,
                () -> AiChatResponseFormatter.format("  ", "General information only."));
    }
}
