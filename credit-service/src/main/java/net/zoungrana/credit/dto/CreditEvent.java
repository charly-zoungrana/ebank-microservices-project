package net.zoungrana.credit.dto;

import java.time.Instant;
import java.util.UUID;
import net.zoungrana.credit.entities.CreditApplication;

public record CreditEvent(UUID eventId, String reference, String ownerId, String eventType, String status, String reason, Instant occurredAt) {
    public static CreditEvent of(CreditApplication app, String type) {
        return new CreditEvent(UUID.randomUUID(), app.getReference(), app.getOwnerId(), type, app.getStatus(), app.getDecisionReason(), Instant.now());
    }
}
