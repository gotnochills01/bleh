package com.mahila.repository;

import com.mahila.model.Mood;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface MoodRepository extends JpaRepository<Mood, Long> {
    List<Mood> findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(Long userId);
    java.util.Optional<Mood> findByUserIdAndClientRecordId(Long userId, String clientRecordId);
    java.util.Optional<Mood> findByIdAndUserId(Long id, Long userId);
}
