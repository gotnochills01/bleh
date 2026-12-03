package com.mahila.repository;
import com.mahila.model.NotificationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface NotificationRepository extends JpaRepository<NotificationRecord,Long>{ List<NotificationRecord> findTop100ByUserIdOrderByCreatedAtDesc(Long userId); Optional<NotificationRecord> findByIdAndUserId(Long id,Long userId); Optional<NotificationRecord> findByUserIdAndClientEventId(Long userId,String eventId); }
