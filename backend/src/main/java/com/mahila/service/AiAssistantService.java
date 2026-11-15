package com.mahila.service;

import com.mahila.dto.AiChatRequest;
import com.mahila.dto.AiChatResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Autowired;
import com.mahila.model.Period;
import com.mahila.model.Symptom;
import com.mahila.model.User;
import com.mahila.repository.PeriodRepository;
import com.mahila.repository.SymptomRepository;
import com.mahila.repository.UserRepository;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

@Service
public class AiAssistantService {

    private static final String DISCLAIMER = "Mahila provides general women's health information only and does not provide or confirm a medical diagnosis. Your message is sent to Google Gemini to generate this response; avoid sharing identifying details. Consult a qualified healthcare professional for personal advice.";

    private final GeminiAiService geminiAiService;
    private final UserRepository userRepository;
    private final PeriodRepository periodRepository;
    private final SymptomRepository symptomRepository;

    @Autowired
    public AiAssistantService(GeminiAiService geminiAiService, UserRepository userRepository,
                              PeriodRepository periodRepository, SymptomRepository symptomRepository) {
        this.geminiAiService = geminiAiService;
        this.userRepository = userRepository;
        this.periodRepository = periodRepository;
        this.symptomRepository = symptomRepository;
    }

    /** Retained for tests and internal use without user record context. */
    public AiAssistantService(GeminiAiService geminiAiService) {
        this.geminiAiService = geminiAiService;
        this.userRepository = null;
        this.periodRepository = null;
        this.symptomRepository = null;
    }

    public AiChatResponse generateResponse(AiChatRequest request) {
        return generateResponse(null, request);
    }

    public AiChatResponse generateResponse(String authenticatedEmail, AiChatRequest request) {
        if (request == null || request.getPrompt() == null || request.getPrompt().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a question.");
        }
        String prompt = request.getPrompt().trim();
        String category = request != null && request.getCategory() != null && !request.getCategory().isBlank()
                ? request.getCategory() : "GENERAL";
        String language = request != null && request.getLanguage() != null && !request.getLanguage().isBlank()
                ? request.getLanguage() : "en";

        String geminiResponse = authenticatedEmail == null
                ? geminiAiService.generateAnswer(prompt, language, category, request.getHistory())
                : geminiAiService.generateAnswer(prompt, language, category, request.getHistory(), buildHealthContext(authenticatedEmail));
        return buildResponse(geminiResponse, category);
    }

    private String buildHealthContext(String email) {
        if (userRepository == null || periodRepository == null || symptomRepository == null) {
            return "No saved user records were supplied for this request.";
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        List<Period> periods = periodRepository.findTop72ByUserIdOrderByStartDateDesc(user.getId());
        List<Symptom> symptoms = symptomRepository.findTop100ByUserIdOrderByLoggedDateDesc(user.getId());
        return HealthContextBuilder.build(periods == null ? Collections.emptyList() : periods,
                symptoms == null ? Collections.emptyList() : symptoms, LocalDate.now());
    }

    private AiChatResponse buildResponse(String response, String category) {
        return AiChatResponse.builder()
                .response(response)
                .disclaimer(DISCLAIMER)
                .recommendedCategory(category == null || category.isBlank() ? "General Wellness" : category)
                .build();
    }

}
