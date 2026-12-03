package com.mahila.controller;
import com.mahila.dto.NotificationDTO;
import com.mahila.service.NotificationService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/v1/notifications") public class NotificationController {
 private final NotificationService service; public NotificationController(NotificationService s){service=s;}
 @GetMapping public List<NotificationDTO> list(Authentication a){return service.list(a.getName());}
 @PostMapping public NotificationDTO create(Authentication a,@RequestBody NotificationDTO d){return service.create(a.getName(),d);}
 @PutMapping("/{id}/read") public NotificationDTO read(Authentication a,@PathVariable Long id){return service.markRead(a.getName(),id);}
}
