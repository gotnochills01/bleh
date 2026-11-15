package com.mahila.dto;

import lombok.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiChatRequest {
    @NotBlank(message = "Enter a message to continue.")
    @Size(max = 4000, message = "Message must be at most 4000 characters.")
    private String prompt;

    @Pattern(regexp = "(?i)^(GENERAL|SYMPTOM|NUTRITION|EXERCISE)$", message = "Choose a supported chat category.")
    private String category; // "SYMPTOM", "NUTRITION", "EXERCISE", "GENERAL"

    @Pattern(regexp = "(?i)^[a-z]{2,3}(-[a-z0-9]{2,8})?$", message = "Choose a supported language code.")
    private String language; // "en", "kn", "hi", "ta", "te", "ml"

    @Valid
    @Size(max = 12, message = "Conversation context may contain at most 12 messages.")
    private List<AiChatMessage> history;
}
