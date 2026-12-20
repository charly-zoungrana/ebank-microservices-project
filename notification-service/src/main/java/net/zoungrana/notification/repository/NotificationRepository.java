package net.zoungrana.notification.repository;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import net.zoungrana.notification.entities.Notification;
public interface NotificationRepository extends JpaRepository<Notification,UUID> {
    boolean existsByEventId(UUID eventId);
    List<Notification> findByOwnerIdOrderByCreatedAtDesc(String ownerId);
}
