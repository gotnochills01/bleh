package com.mahila.service;

import com.mahila.dto.AiChatRequest;
import com.mahila.dto.AiChatResponse;
import org.springframework.stereotype.Service;

@Service
public class AiAssistantService {

    private static final String DISCLAIMER = "Disclaimer: The AI Assistant provides general educational information only. It does not provide medical diagnoses or replace professional healthcare consultations. Please speak to a doctor for personal medical advice.";

    private final GeminiAiService geminiAiService;

    public AiAssistantService(GeminiAiService geminiAiService) {
        this.geminiAiService = geminiAiService;
    }

    public AiChatResponse generateResponse(AiChatRequest request) {
        String prompt = request != null && request.getPrompt() != null ? request.getPrompt().trim() : "";
        String category = request != null && request.getCategory() != null && !request.getCategory().isBlank()
                ? request.getCategory() : "GENERAL";
        String language = request != null && request.getLanguage() != null && !request.getLanguage().isBlank()
                ? request.getLanguage() : "en";

        if (prompt.isEmpty()) {
            return buildResponse("Please enter a question before using the Mahila AI assistant.", "General Wellness", "EMPTY_PROMPT");
        }

        GeminiAiService.GenerationResult result = geminiAiService.generateAnswer(prompt, language, category);
        if (result.isSuccess()) return buildResponse(result.getText(), category, result.getStatus());
        return buildResponse(result.getMessage(), "General Wellness", result.getStatus());
    }

    private AiChatResponse buildResponse(String response, String category, String status) {
        return AiChatResponse.builder()
                .response(response)
                .disclaimer(DISCLAIMER)
                .recommendedCategory(category == null || category.isBlank() ? "General Wellness" : category)
                .status(status)
                .build();
    }
}
