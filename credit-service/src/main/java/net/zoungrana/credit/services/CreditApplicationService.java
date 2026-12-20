package net.zoungrana.credit.services;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import java.util.List;
import net.zoungrana.credit.entities.CreditApplication;
import net.zoungrana.credit.entities.TelegramPairing;
import net.zoungrana.credit.dto.CreditEvent;
import net.zoungrana.credit.repository.CreditRepository;
import net.zoungrana.credit.repository.TelegramPairingRepository;

@Service
public class CreditApplicationService {
    private final CreditRepository repository; private final KafkaTemplate<String,CreditEvent> kafka;
    public CreditApplicationService(CreditRepository repository,KafkaTemplate<String,CreditEvent> kafka){this.repository=repository;this.kafka=kafka;}
    public CreditApplication submit(String owner,long amount,int duration,String channel){
        if(amount<100||amount>100_000_000||duration<1||duration>360)throw new IllegalArgumentException("Montant ou durée hors limites");
        var app=repository.save(new CreditApplication(owner,amount,duration,channel));
        kafka.send("credit-events",app.getReference(),CreditEvent.of(app,"CREDIT_SUBMITTED")).join();
        return app;
    }
    public void publishDecision(CreditApplication app){kafka.send("credit-events",app.getReference(),CreditEvent.of(app,"CREDIT_DECIDED")).join();}
    public TelegramPairing linkTelegram(String code,long telegramUserId,TelegramPairingRepository pairings){
        var pairing=pairings.findByCode(code).orElseThrow(()->new IllegalArgumentException("Code de liaison invalide"));
        if(!pairing.valid())throw new IllegalArgumentException("Code expiré ou déjà utilisé");
        if(pairings.existsByTelegramUserId(telegramUserId))throw new IllegalArgumentException("Ce compte Telegram est déjà associé");
        pairing.consume(telegramUserId);return pairings.save(pairing);
    }
    public CreditApplication submitTelegram(long telegramUserId,long amount,int duration,TelegramPairingRepository pairings){
        var pairing=pairings.findByTelegramUserId(telegramUserId).orElseThrow(()->new IllegalArgumentException("Associez d'abord votre compte E-Bank"));
        return submit(pairing.getOwnerId(),amount,duration,"TELEGRAM");
    }
    public List<CreditApplication> telegramRequests(long telegramUserId,TelegramPairingRepository pairings){
        var pairing=pairings.findByTelegramUserId(telegramUserId).orElseThrow(()->new IllegalArgumentException("Associez d'abord votre compte depuis Angular"));
        return repository.findByOwnerIdOrderBySubmittedAtDesc(pairing.getOwnerId());
    }
}
