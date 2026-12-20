package net.zoungrana.credit.entities;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
public class CreditApplication {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(nullable=false, unique=true) private String reference;
    @Column(nullable=false) private String ownerId;
    @Column(nullable=false) private long amount;
    @Column(nullable=false) private int durationMonths;
    @Column(nullable=false) private String status;
    private String decisionReason;
    @Column(nullable=false) private Instant submittedAt;
    private Instant decidedAt;
    private String channel;

    protected CreditApplication() {}
    public CreditApplication(String ownerId, long amount, int durationMonths, String channel) {
        this.reference = "CR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.ownerId = ownerId; this.amount = amount; this.durationMonths = durationMonths;
        this.channel = channel; this.status = "PENDING"; this.submittedAt = Instant.now();
    }
    public UUID getId(){return id;} public String getReference(){return reference;} public String getOwnerId(){return ownerId;}
    public long getAmount(){return amount;} public int getDurationMonths(){return durationMonths;} public String getStatus(){return status;}
    public String getDecisionReason(){return decisionReason;} public Instant getSubmittedAt(){return submittedAt;} public Instant getDecidedAt(){return decidedAt;} public String getChannel(){return channel;}
    public void decide(String decision, String reason) { this.status=decision; this.decisionReason=reason; this.decidedAt=Instant.now(); }
}
