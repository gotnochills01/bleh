package com.mahila.repository;

import com.mahila.model.UserQuizQuestionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;

public interface UserQuizQuestionHistoryRepository extends JpaRepository<UserQuizQuestionHistory, Long> {
    @Query("select h.question.id from UserQuizQuestionHistory h where h.user.id = :userId and h.lastAnsweredAt >= :since")
    List<Long> findRecentlyAnsweredQuestionIds(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Modifying
    @Query(value = "INSERT INTO user_quiz_question_history (user_id, question_id, last_answered_at) VALUES (:userId, :questionId, CURRENT_TIMESTAMP) ON DUPLICATE KEY UPDATE last_answered_at = CURRENT_TIMESTAMP", nativeQuery = true)
    void recordAnswer(@Param("userId") Long userId, @Param("questionId") Long questionId);

}
