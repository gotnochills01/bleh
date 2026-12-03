package com.mahila.repository;

import com.mahila.model.Reminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ReminderRepository extends JpaRepository<Reminder, Long> {
    List<Reminder> findByUserId(Long userId);
    List<Reminder> findByUserIdOrderByReminderTimeAsc(Long userId);
    java.util.Optional<Reminder> findByIdAndUserId(Long id, Long userId);
}
