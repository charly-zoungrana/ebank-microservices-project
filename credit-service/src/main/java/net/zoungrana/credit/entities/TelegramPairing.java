package net.zoungrana.credit.entities;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
public class TelegramPairing {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(nullable=false,unique=true) private String code;
    @Column(nullable=false) private String ownerId;
    @Column(nullable=false) private Instant expiresAt;
    private Long telegramUserId;
    private boolean consumed;
    protected TelegramPairing() {}
    public TelegramPairing(String code,String ownerId){this.code=code;this.ownerId=ownerId;this.expiresAt=Instant.now().plusSeconds(600);}
    public boolean valid(){return !consumed && expiresAt.isAfter(Instant.now());}
    public void consume(Long telegramUserId){this.telegramUserId=telegramUserId;this.consumed=true;}
    public String getOwnerId(){return ownerId;} public String getCode(){return code;} public Long getTelegramUserId(){return telegramUserId;}
}
