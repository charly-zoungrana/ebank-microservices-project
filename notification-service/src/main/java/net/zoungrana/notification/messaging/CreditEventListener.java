package net.zoungrana.notification.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import net.zoungrana.notification.dto.CreditEvent;
import net.zoungrana.notification.entities.Notification;
import net.zoungrana.notification.repository.NotificationRepository;

@Component
public class CreditEventListener {
    private final NotificationRepository repository;
    public CreditEventListener(NotificationRepository repository){this.repository=repository;}
    @KafkaListener(topics="credit-events")
    void onEvent(CreditEvent event) {
        if (event!=null && "CREDIT_DECIDED".equals(event.eventType()) && !repository.existsByEventId(event.eventId()))
            repository.save(new Notification(event));
    }
}
