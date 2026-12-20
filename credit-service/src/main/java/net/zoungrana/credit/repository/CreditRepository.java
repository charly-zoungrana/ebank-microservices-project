package net.zoungrana.credit.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import net.zoungrana.credit.entities.CreditApplication;

public interface CreditRepository extends JpaRepository<CreditApplication, UUID> {
    List<CreditApplication> findByOwnerIdOrderBySubmittedAtDesc(String ownerId);
    List<CreditApplication> findBySubmittedAtBetweenOrderBySubmittedAtDesc(Instant from, Instant to);
    Optional<CreditApplication> findByReference(String reference);
}
