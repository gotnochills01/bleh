package com.mahila.dto;
import lombok.*;
import java.time.LocalDateTime;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationDTO { private Long id; private String clientEventId; private String title; private String message; private String notificationType; private Boolean isRead; private LocalDateTime createdAt; }
