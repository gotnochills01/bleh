package com.mahila.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AiChatMessage {
    @NotBlank
    @Pattern(regexp = "(?i)^(user|model)$")
    private String role;

    @NotBlank
    @Size(max = 4000)
    private String text;
}
