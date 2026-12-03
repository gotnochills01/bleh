package com.mahila.model;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
@Entity @Table(name="notifications", uniqueConstraints=@UniqueConstraint(name="uq_notifications_user_event", columnNames={"user_id","client_event_id"})) @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationRecord {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @Column(name="client_event_id",length=36) private String clientEventId;
 @Column(nullable=false,length=150) private String title;
 @Column(nullable=false,columnDefinition="TEXT") private String message;
 @Column(name="notification_type",length=50) private String notificationType;
 @Builder.Default @Column(name="is_read") private Boolean isRead=false;
 @Column(name="created_at",updatable=false) private LocalDateTime createdAt;
 @PrePersist protected void onCreate(){createdAt=LocalDateTime.now();}
}
