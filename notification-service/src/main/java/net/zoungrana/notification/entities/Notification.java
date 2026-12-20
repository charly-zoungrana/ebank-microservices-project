package net.zoungrana.notification.entities;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import net.zoungrana.notification.dto.CreditEvent;

@Entity
public class Notification {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(nullable=false,unique=true) private UUID eventId;
    @Column(nullable=false) private String ownerId;
    @Column(nullable=false) private String reference;
    @Column(nullable=false) private String status;
    private String reason;
    @Column(nullable=false) private Instant createdAt;
    protected Notification() {}
    public Notification(CreditEvent e){eventId=e.eventId();ownerId=e.ownerId();reference=e.reference();status=e.status();reason=e.reason();createdAt=e.occurredAt();}
    public UUID getId(){return id;} public UUID getEventId(){return eventId;} public String getOwnerId(){return ownerId;}
    public String getReference(){return reference;} public String getStatus(){return status;} public String getReason(){return reason;} public Instant getCreatedAt(){return createdAt;}
}
