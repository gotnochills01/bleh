package com.mahila.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_quiz_answers", uniqueConstraints = @UniqueConstraint(name = "uk_quiz_answer_attempt_question", columnNames = {"progress_id", "question_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UserQuizAnswer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "progress_id", nullable = false)
    private UserQuizProgress progress;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private QuizQuestion question;
    @Column(name = "selected_option_index", nullable = false)
    private Integer selectedOptionIndex;
    @Column(name = "is_correct", nullable = false)
    private Boolean isCorrect;
    @Column(name = "answered_at", nullable = false)
    private LocalDateTime answeredAt;
    @PrePersist protected void onCreate() { if (answeredAt == null) answeredAt = LocalDateTime.now(); }
}
