package com.example.mahila.api;

public final class AiChatResponseFormatter {

    private AiChatResponseFormatter() { }

    public static String format(String answer, String disclaimer) {
        if (answer == null || answer.trim().isEmpty()) {
            throw new IllegalArgumentException("AI response is empty.");
        }
        String trimmedAnswer = answer.trim();
        String trimmedDisclaimer = disclaimer == null ? "" : disclaimer.trim();
        return trimmedDisclaimer.isEmpty()
                ? trimmedAnswer
                : trimmedAnswer + "\n\n" + trimmedDisclaimer;
    }
}
