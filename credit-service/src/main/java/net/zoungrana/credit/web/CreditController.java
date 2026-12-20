package net.zoungrana.credit.web;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;
import net.zoungrana.credit.entities.CreditApplication;
import net.zoungrana.credit.entities.TelegramPairing;
import net.zoungrana.credit.repository.CreditRepository;
import net.zoungrana.credit.repository.TelegramPairingRepository;
import net.zoungrana.credit.services.CreditApplicationService;

@RestController
@RequestMapping("/api/credit-applications")
public class CreditController {
    private final CreditRepository repository;
    private final CreditApplicationService applications;
    private final TelegramPairingRepository pairings;
    public CreditController(CreditRepository repository, CreditApplicationService applications, TelegramPairingRepository pairings) { this.repository=repository; this.applications=applications; this.pairings=pairings; }

    public record SubmitRequest(long amount, int durationMonths) {}
    public record DecisionRequest(String decision, String reason) {}
    public record Dashboard(long pending, long accepted, long refused, double averageDecisionHours) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public CreditApplication submit(@RequestBody SubmitRequest request, @AuthenticationPrincipal Jwt jwt) {
        return applications.submit(ownerId(jwt), request.amount(), request.durationMonths(), "ANGULAR");
    }

    @PostMapping("/telegram-link")
    @PreAuthorize("hasRole('CLIENT')")
    public Map<String,String> createTelegramLink(@AuthenticationPrincipal Jwt jwt){
        String code=UUID.randomUUID().toString().replace("-","");
        pairings.save(new TelegramPairing(code,ownerId(jwt)));
        return Map.of("code",code,"expiresIn","10 minutes");
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditApplication> mine(@AuthenticationPrincipal Jwt jwt) { return repository.findByOwnerIdOrderBySubmittedAtDesc(ownerId(jwt)); }

    private String ownerId(Jwt jwt) {
        if (jwt == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identité utilisateur absente");
        String subject = jwt.getSubject();
        if (StringUtils.hasText(subject)) return subject;
        String username = jwt.getClaimAsString("preferred_username");
        if (StringUtils.hasText(username)) return username;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiant utilisateur absent du jeton");
    }

    @PostMapping("/{reference}/decision")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditApplication decide(@PathVariable String reference, @RequestBody DecisionRequest request) {
        if (!List.of("ACCEPTED", "REFUSED").contains(request.decision()) || request.reason()==null || request.reason().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Décision et motif obligatoires");
        var app = repository.findByReference(reference).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!"PENDING".equals(app.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Demande déjà traitée");
        app.decide(request.decision(), request.reason().trim());
        var saved = repository.save(app);
        applications.publishDecision(saved);
        return saved;
    }

    @GetMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<CreditApplication> all(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
                                @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        return repository.findBySubmittedAtBetweenOrderBySubmittedAtDesc(from.atStartOfDay(ZoneOffset.UTC).toInstant(), to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('CONSEILLER')")
    public Dashboard dashboard(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        var apps = repository.findBySubmittedAtBetweenOrderBySubmittedAtDesc(from.atStartOfDay(ZoneOffset.UTC).toInstant(), to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
        var decided=apps.stream().filter(a -> a.getDecidedAt()!=null).toList();
        double avg=decided.stream().mapToLong(a -> Duration.between(a.getSubmittedAt(),a.getDecidedAt()).toMillis()).average().orElse(0)/3_600_000d;
        return new Dashboard(apps.stream().filter(a->a.getStatus().equals("PENDING")).count(), apps.stream().filter(a->a.getStatus().equals("ACCEPTED")).count(), apps.stream().filter(a->a.getStatus().equals("REFUSED")).count(), avg);
    }

}
