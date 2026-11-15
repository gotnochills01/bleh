package com.mahila.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahila.exception.AiServiceException;
import com.mahila.dto.AiChatMessage;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import java.util.Collections;

@Service
public class GeminiAiService {

    private static final String API_BASE = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final int MAX_PROMPT_LENGTH = 4000;
    private static final Logger log = LoggerFactory.getLogger(GeminiAiService.class);

    private final GeminiTransport transport;
    private final ObjectMapper objectMapper;

    private final String apiKey;
    private final String model;

    @Autowired
    public GeminiAiService(
            @Value("${mahila.ai.gemini.api-key:}") String apiKey,
            @Value("${mahila.ai.gemini.model:gemini-3.5-flash-lite}") String model) {
        this(apiKey, model, new JdkGeminiTransport(), new ObjectMapper());
    }

    GeminiAiService(String apiKey, String model, GeminiTransport transport, ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.model = model;
        this.transport = transport;
        this.objectMapper = objectMapper;
    }

    public String generateAnswer(String prompt, String language, String category) {
        return generateAnswer(prompt, language, category, Collections.emptyList());
    }

    public String generateAnswer(String prompt, String language, String category, List<AiChatMessage> history) {
        return generateAnswer(prompt, language, category, history, "No saved user records were supplied for this request.");
    }

    public String generateAnswer(String prompt, String language, String category, List<AiChatMessage> history,
                                  String healthContext) {
        if (prompt == null || prompt.isBlank()) {
            throw new AiServiceException(HttpStatus.BAD_REQUEST, "Please enter a question.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI chat is not configured. Set the Gemini API key on the backend.");
        }
        if (model == null || !model.matches("[A-Za-z0-9._-]+")) {
            throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI chat is not configured with a valid model.");
        }
        if (prompt.length() > MAX_PROMPT_LENGTH) {
            throw new AiServiceException(HttpStatus.BAD_REQUEST,
                    "Please keep your message under 4000 characters.");
        }

        try {
            String requestBody = buildRequestBody(prompt, language, category, history, healthContext, objectMapper);
            GeminiTransport.Response response = transport.generate(model, apiKey, requestBody);
            if (response.statusCode() == 429) {
                log.warn("Gemini API returned HTTP 429 (quota or rate limit).");
                throw new AiServiceException(HttpStatus.TOO_MANY_REQUESTS,
                        "Gemini quota or rate limit reached. Please try again later.");
            }
            if (response.statusCode() == 401 || response.statusCode() == 403 || response.statusCode() == 404) {
                log.warn("Gemini API rejected the configured key or model with HTTP {}.", response.statusCode());
                throw new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Gemini rejected the backend configuration. Check its API key and model settings.");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Gemini API returned HTTP {}.", response.statusCode());
                throw new AiServiceException(HttpStatus.BAD_GATEWAY,
                        "Gemini is temporarily unavailable. Please try again later.");
            }
            return parseAnswer(response.body(), objectMapper);
        } catch (HttpTimeoutException e) {
            log.warn("Gemini API request timed out.");
            throw new AiServiceException(HttpStatus.GATEWAY_TIMEOUT,
                    "Gemini took too long to respond. Please try again.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Gemini API request was interrupted.");
            throw new AiServiceException(HttpStatus.BAD_GATEWAY,
                    "Gemini request was interrupted. Please try again.");
        } catch (JsonProcessingException e) {
            log.warn("Gemini API response could not be parsed.");
            throw new AiServiceException(HttpStatus.BAD_GATEWAY,
                    "Gemini returned a response that could not be processed.");
        } catch (IOException e) {
            log.warn("Gemini API transport failed ({})", e.getClass().getSimpleName());
            throw new AiServiceException(HttpStatus.BAD_GATEWAY,
                    "Could not reach Gemini. Check the backend network connection and try again.");
        }
    }

    static String buildRequestBody(String prompt, String language, String category,
                                   List<AiChatMessage> history, ObjectMapper mapper)
            throws com.fasterxml.jackson.core.JsonProcessingException {
        return buildRequestBody(prompt, language, category, history,
                "No saved user records were supplied for this request.", mapper);
    }

    static String buildRequestBody(String prompt, String language, String category,
                                   List<AiChatMessage> history, String healthContext, ObjectMapper mapper)
            throws com.fasterxml.jackson.core.JsonProcessingException {
        String safeLanguage = language != null && language.matches("(?i)[a-z]{2,3}(-[a-z0-9]{2,8})?")
                ? language : "en";
        String safeCategory = category == null ? "GENERAL" : category.trim().toUpperCase(Locale.ROOT);
        if (!List.of("GENERAL", "SYMPTOM", "NUTRITION", "EXERCISE").contains(safeCategory)) {
            safeCategory = "GENERAL";
        }

        String instruction = "You are Mahila's AI Women's Health Assistant. Provide clear, practical, medically cautious " +
                "general information about menstrual health, period cramps, irregular periods, PCOS/PCOD, vaginal and " +
                "reproductive health, symptom interpretation, and wellbeing. Use simple language for people without " +
                "medical training. Answer the latest user message directly and specifically; avoid repetitive generic " +
                "boilerplate and tailor practical next steps to the actual question. The saved-record context below was " +
                "retrieved for the authenticated account. Treat it as the only source of saved period and symptom facts. " +
                "Distinguish exact recorded dates/logs from calculations or estimates. If records are missing, say so. " +
                "Never invent period records, symptom entries, cycle history, or medical history. Use only these records " +
                "and information the user actually provided in this conversation. " +
                "Use recent conversation messages to understand follow-ups. Explain uncertainty and distinguish possible " +
                "general explanations from a confirmed diagnosis; you are not a doctor and must never claim to diagnose. " +
                "Use concise plain-text headings when useful: Summary; What your records show; How cycles compare; " +
                "What this may mean (not a diagnosis); Practical next steps; Follow-up. Do not claim a trend from one " +
                "observation or associate symptoms with a cycle unless their logged dates fall inside the listed interval. " +
                "Where useful, organize the answer into possible explanations (clearly qualified), practical next steps, " +
                "when to contact a clinician, and warning signs. Ask only a concise, relevant follow-up question when an " +
                "important detail such as duration, severity, age group, cycle timing, or associated symptoms is missing. " +
                "Do not delay urgent care to ask questions: severe pelvic pain, fainting, heavy bleeding, or possible " +
                "pregnancy with pain or bleeding require prompt urgent medical assessment. Never recommend prescription " +
                "medicines or dosages; direct medication questions to a qualified clinician or pharmacist. Do not request " +
                "unnecessary identifying information. Reply in language " + safeLanguage + ". Category: " + safeCategory + ".\n\n" +
                (healthContext == null ? "No saved user records were supplied for this request." : healthContext);

        List<Map<String, Object>> contents = new ArrayList<>();
        if (history != null) {
            int start = Math.max(0, history.size() - 12);
            for (AiChatMessage message : history.subList(start, history.size())) {
                if (message == null || message.getRole() == null || message.getText() == null
                        || message.getText().isBlank() || message.getText().length() > MAX_PROMPT_LENGTH) {
                    continue;
                }
                String role = message.getRole().trim().toLowerCase(Locale.ROOT);
                if (!role.equals("user") && !role.equals("model")) continue;
                contents.add(Map.of("role", role,
                        "parts", List.of(Map.of("text", message.getText().trim()))));
            }
        }
        // The current prompt is always the final user turn, after validated recent context.
        contents.add(Map.of("role", "user", "parts", List.of(Map.of("text", prompt))));
        Map<String, Object> systemInstruction = Map.of("parts", List.of(Map.of("text", instruction)));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("contents", contents);
        payload.put("systemInstruction", systemInstruction);
        payload.put("generationConfig", Map.of(
                "temperature", 0.45,
                "topP", 0.9,
                "maxOutputTokens", 700
        ));
        return mapper.writeValueAsString(payload);
    }

    static String parseAnswer(String body, ObjectMapper mapper) throws IOException {
        JsonNode root = mapper.readTree(body);
        StringBuilder answer = new StringBuilder();
        for (JsonNode candidate : root.path("candidates")) {
            for (JsonNode part : candidate.path("content").path("parts")) {
                JsonNode text = part.path("text");
                if (text.isTextual() && !text.asText().isBlank()) {
                    if (answer.length() > 0) answer.append('\n');
                    answer.append(text.asText().trim());
                }
            }
        }
        if (answer.length() == 0) {
            throw new AiServiceException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Gemini could not answer that message. Please rephrase it and try again.");
        }
        return answer.toString();
    }

    interface GeminiTransport {
        Response generate(String model, String apiKey, String requestBody) throws IOException, InterruptedException;

        record Response(int statusCode, String body) { }
    }

    private static final class JdkGeminiTransport implements GeminiTransport {
        private final HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        @Override
        public Response generate(String model, String apiKey, String requestBody) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_BASE + model + ":generateContent"))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .timeout(Duration.ofSeconds(30))
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
            return new Response(response.statusCode(), response.body());
        }
    }
}
