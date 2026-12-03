package com.mahila.dto;
import lombok.*;
import java.time.LocalDateTime;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class QuizAnswerDTO { private Long questionId; private String questionText; private Integer selectedOptionIndex; private String selectedAnswer; private Boolean correct; private LocalDateTime answeredAt; }
