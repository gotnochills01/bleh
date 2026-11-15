package com.mahila.controller;

import com.mahila.dto.AiChatRequest;
import com.mahila.dto.AiChatResponse;
import com.mahila.service.AiAssistantService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/v1/ai")
public class AiAssistantController {

    @Autowired
    private AiAssistantService aiAssistantService;

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(Authentication authentication, @Valid @RequestBody AiChatRequest request) {
        return ResponseEntity.ok(aiAssistantService.generateResponse(authentication.getName(), request));
    }
}
