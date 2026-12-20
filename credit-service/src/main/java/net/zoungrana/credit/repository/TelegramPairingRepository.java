package net.zoungrana.credit.repository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import net.zoungrana.credit.entities.TelegramPairing;
public interface TelegramPairingRepository extends JpaRepository<TelegramPairing,UUID> {
    Optional<TelegramPairing> findByCode(String code);
    Optional<TelegramPairing> findByTelegramUserId(Long telegramUserId);
    boolean existsByTelegramUserId(Long telegramUserId);
}
