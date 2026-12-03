package com.mahila.repository;
import com.mahila.model.HealthChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
public interface HealthChecklistRepository extends JpaRepository<HealthChecklistItem,Long> {
    List<HealthChecklistItem> findByUserIdAndChecklistDate(Long userId, LocalDate date);
    Optional<HealthChecklistItem> findByUserIdAndChecklistDateAndItemKey(Long userId, LocalDate date, String itemKey);
}
