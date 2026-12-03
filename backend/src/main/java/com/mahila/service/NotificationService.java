package com.mahila.service;
import com.mahila.dto.NotificationDTO;
import com.mahila.model.NotificationRecord;
import com.mahila.model.User;
import com.mahila.repository.NotificationRepository;
import com.mahila.repository.UserRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;
@Service public class NotificationService {
 private final NotificationRepository notifications; private final UserRepository users;
 public NotificationService(NotificationRepository n,UserRepository u){notifications=n;users=u;}
 public List<NotificationDTO> list(String email){User u=user(email);return notifications.findTop100ByUserIdOrderByCreatedAtDesc(u.getId()).stream().map(this::dto).collect(Collectors.toList());}
 public NotificationDTO create(String email,NotificationDTO d){if(d.getTitle()==null||d.getTitle().isBlank()||d.getMessage()==null||d.getMessage().isBlank())throw new IllegalArgumentException("Title and message are required");User u=user(email);if(d.getClientEventId()!=null&&!d.getClientEventId().isBlank()){NotificationRecord prior=notifications.findByUserIdAndClientEventId(u.getId(),d.getClientEventId()).orElse(null);if(prior!=null)return dto(prior);}return dto(notifications.save(NotificationRecord.builder().user(u).clientEventId(d.getClientEventId()).title(d.getTitle()).message(d.getMessage()).notificationType(d.getNotificationType()).isRead(false).build()));}
 public NotificationDTO markRead(String email,Long id){User u=user(email);NotificationRecord n=notifications.findByIdAndUserId(id,u.getId()).orElseThrow(()->new IllegalArgumentException("Notification not found"));n.setIsRead(true);return dto(notifications.save(n));}
 private User user(String e){return users.findByEmail(e).orElseThrow(()->new IllegalArgumentException("User not found"));}
 private NotificationDTO dto(NotificationRecord n){return NotificationDTO.builder().id(n.getId()).clientEventId(n.getClientEventId()).title(n.getTitle()).message(n.getMessage()).notificationType(n.getNotificationType()).isRead(n.getIsRead()).createdAt(n.getCreatedAt()).build();}
}
