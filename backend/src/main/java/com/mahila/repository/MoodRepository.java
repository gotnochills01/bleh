package com.mahila.repository;

import com.mahila.model.Mood;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface MoodRepository extends JpaRepository<Mood, Long> {
    List<Mood> findByUserIdOrderByLoggedDateDesc(Long userId);
    Optional<Mood> findByUserIdAndClientRecordId(Long userId, String clientRecordId);
}
