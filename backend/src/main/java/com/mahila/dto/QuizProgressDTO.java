package com.mahila.dto;
import lombok.*;
import java.time.LocalDateTime;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class QuizProgressDTO { private Long id; private String category; private String difficulty; private Integer score; private Integer totalQuestions; private LocalDateTime completedAt; }
