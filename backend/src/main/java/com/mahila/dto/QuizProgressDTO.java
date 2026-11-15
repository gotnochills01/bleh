package com.mahila.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class QuizProgressDTO {
    private Long id;
    private String category;
    private String difficulty;
    private Integer score;
    private Integer totalQuestions;
    private LocalDateTime completedAt;
}
