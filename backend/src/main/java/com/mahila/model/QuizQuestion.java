package com.mahila.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "awareness_quiz_questions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class QuizQuestion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "question_key", nullable = false, unique = true, length = 100)
    private String questionKey;
    @Column(nullable = false, length = 60)
    private String category;
    @Column(nullable = false, length = 20)
    private String difficulty;
    @Column(name = "question_text", nullable = false, length = 500)
    private String questionText;
    @Column(name = "option_a", nullable = false, length = 250) private String optionA;
    @Column(name = "option_b", nullable = false, length = 250) private String optionB;
    @Column(name = "option_c", nullable = false, length = 250) private String optionC;
    @Column(name = "option_d", nullable = false, length = 250) private String optionD;
    @Column(name = "correct_option_index", nullable = false) private Integer correctOptionIndex;
    @Column(nullable = false, length = 1000) private String explanation;
    @Column(name = "is_active", nullable = false) private Boolean active;
}
