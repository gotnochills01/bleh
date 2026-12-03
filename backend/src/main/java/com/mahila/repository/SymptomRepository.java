package com.mahila.repository;
import java.util.Optional;

import com.mahila.model.Symptom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SymptomRepository extends JpaRepository<Symptom, Long> {
    List<Symptom> findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(Long userId);
    Optional<Symptom> findByUserIdAndClientRecordId(Long userId, String clientRecordId);
    Optional<Symptom> findByIdAndUserId(Long id, Long userId);
}
