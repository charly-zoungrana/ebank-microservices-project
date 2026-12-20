package net.zoungrana.notification.web;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import net.zoungrana.notification.entities.Notification;
import net.zoungrana.notification.repository.NotificationRepository;

@RestController @RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationRepository repository;
    public NotificationController(NotificationRepository repository){this.repository=repository;}
    @GetMapping @PreAuthorize("hasRole('CLIENT')")
    List<Notification> mine(@AuthenticationPrincipal Jwt jwt){return repository.findByOwnerIdOrderByCreatedAtDesc(jwt.getSubject());}
}
