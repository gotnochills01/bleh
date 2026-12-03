package com.mahila.repository;

import com.mahila.model.UserQuizAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface UserQuizAnswerRepository extends JpaRepository<UserQuizAnswer, Long> {
    List<UserQuizAnswer> findByUserIdAndProgressIdOrderByIdAsc(Long userId, Long progressId);
}
