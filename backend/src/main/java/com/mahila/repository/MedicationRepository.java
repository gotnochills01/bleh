package com.mahila.repository;
import com.mahila.model.Medication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface MedicationRepository extends JpaRepository<Medication, Long> {
    List<Medication> findByUserIdOrderByMedicationNameAsc(Long userId);
    Optional<Medication> findByIdAndUserId(Long id, Long userId);
}
