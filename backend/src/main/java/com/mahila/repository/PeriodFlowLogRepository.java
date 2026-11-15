package com.mahila.repository;

import com.mahila.model.PeriodFlowLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PeriodFlowLogRepository extends JpaRepository<PeriodFlowLog, Long> {
    List<PeriodFlowLog> findByUserIdOrderByLogDateDesc(Long userId);
    Optional<PeriodFlowLog> findByUserIdAndClientRecordId(Long userId, String clientRecordId);
    Optional<PeriodFlowLog> findFirstByUserIdAndLogDateAndIsDeletedFalse(Long userId, java.time.LocalDate logDate);
}
