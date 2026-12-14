package ph.barangay.wattstheproblem.referral;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;

@Service
public class ReferralService {

    private final ReferralRepository referralRepository;
    private final FollowUpRepository followUpRepository;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public ReferralService(ReferralRepository referralRepository, FollowUpRepository followUpRepository) {
        this.referralRepository = referralRepository;
        this.followUpRepository = followUpRepository;
    }

    @Transactional(readOnly = true)
    public List<Referral> listForOwner(Long ownerId) {
        return referralRepository.findAllByOwner_IdOrderByReferredAtDescIdDesc(ownerId);
    }

    @Transactional(readOnly = true)
    public Optional<Referral> findOwned(Long referralId, Long ownerId) {
        return referralRepository.findByIdAndOwner_Id(referralId, ownerId);
    }

    @Transactional(readOnly = true)
    public Optional<Referral> findForTicket(Long ticketId, Long ownerId) {
        return referralRepository.findByTicket_IdAndOwner_Id(ticketId, ownerId);
    }

    @Transactional
    public synchronized Referral createFor(Ticket ticket) {
        Long ownerId = ticket.getOwner().getId();
        Optional<Referral> existing = referralRepository.findByTicket_IdAndOwner_Id(ticket.getId(), ownerId);
        if (existing.isPresent()) {
            return existing.get();
        }
        Instant referredAt = Instant.now();
        int year = Year.from(referredAt.atZone(zoneId)).getValue();
        Instant start = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant();
        Instant end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant();
        long sequence = referralRepository.countByOwner_IdAndReferredAtGreaterThanEqualAndReferredAtLessThan(
                ownerId, start, end) + 1;
        String referralNo = String.format(Locale.ROOT, "BT-%04d-%04d", year, sequence);
        return referralRepository.saveAndFlush(
                new Referral(referralNo, ticket, ticket.getOwner(), referredAt));
    }

    @Transactional
    public void addFollowUp(Long referralId, Long ownerId, FollowUpForm form) {
        Referral referral = requireOwned(referralId, ownerId);
        followUpRepository.save(new FollowUp(referral, form.getNote().trim(), Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<FollowUp> followUps(Long referralId, Long ownerId) {
        requireOwned(referralId, ownerId);
        return followUpRepository.findAllByReferral_IdOrderByCreatedAtDescIdDesc(referralId);
    }

    @Transactional
    public void resolve(Long referralId, Long ownerId) {
        Referral referral = requireOwned(referralId, ownerId);
        Instant now = Instant.now();
        referral.resolve(now);
        Ticket ticket = referral.getTicket();
        if (ticket.getStatus() != TicketStatus.RESOLVED) {
            ticket.updateStatus(TicketStatus.RESOLVED, now);
        }
    }

    @Transactional
    public void resolveForTicket(Long ticketId, Long ownerId) {
        referralRepository.findByTicket_IdAndOwner_Id(ticketId, ownerId)
                .ifPresent(referral -> referral.resolve(Instant.now()));
    }

    public ReferralStatus statusOf(Referral referral) {
        return ReferralStatus.of(referral, Instant.now());
    }

    private Referral requireOwned(Long referralId, Long ownerId) {
        return referralRepository.findByIdAndOwner_Id(referralId, ownerId)
                .orElseThrow(() -> new NoSuchElementException("Referral not found"));
    }
}
