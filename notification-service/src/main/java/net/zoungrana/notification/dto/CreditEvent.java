package net.zoungrana.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record CreditEvent(UUID eventId, String reference, String ownerId, String eventType, String status, String reason, Instant occurredAt) {}
