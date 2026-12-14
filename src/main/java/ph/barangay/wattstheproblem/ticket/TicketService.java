package ph.barangay.wattstheproblem.ticket;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.barangay.wattstheproblem.account.Account;
import ph.barangay.wattstheproblem.account.AccountRepository;
import ph.barangay.wattstheproblem.electrician.ElectricianRepository;
import ph.barangay.wattstheproblem.hazard.HazardReportForm;
import ph.barangay.wattstheproblem.hazard.HazardType;
import ph.barangay.wattstheproblem.referral.FollowUpRepository;
import ph.barangay.wattstheproblem.referral.Referral;
import ph.barangay.wattstheproblem.referral.ReferralRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final AccountRepository accountRepository;
    private final ElectricianRepository electricianRepository;
    private final ReferralRepository referralRepository;
    private final FollowUpRepository followUpRepository;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public TicketService(TicketRepository ticketRepository, AccountRepository accountRepository,
                         ElectricianRepository electricianRepository, ReferralRepository referralRepository,
                         FollowUpRepository followUpRepository) {
        this.ticketRepository = ticketRepository;
        this.accountRepository = accountRepository;
        this.electricianRepository = electricianRepository;
        this.referralRepository = referralRepository;
        this.followUpRepository = followUpRepository;
    }

    @Transactional
    public synchronized Ticket create(Long ownerId, TicketForm form) {
        Account owner = accountRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));
        Instant createdAt = Instant.now();
        String ticketNo = nextTicketNo(form.getType(), createdAt);
        TicketPriority priority = form.getPriority() == null ? TicketPriority.NORMAL : form.getPriority();
        String exactLocation = form.getExactLocation() == null || form.getExactLocation().isBlank()
                ? form.getPurok().trim() : form.getExactLocation().trim();
        Ticket ticket = new Ticket(ticketNo, form.getType(), form.getTitle().trim(), form.getPurok().trim(),
                form.getDescription().trim(), TicketStatus.OPEN, priority, exactLocation, owner.getContactName(), null,
                createdAt, null, owner);
        return ticketRepository.saveAndFlush(ticket);
    }

    @Transactional
    public synchronized Ticket createHazard(Long ownerId, HazardReportForm form, boolean refer) {
        Account owner = accountRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));
        HazardType hazardType = HazardType.fromLabel(form.getHazardType());
        if (hazardType == null) {
            throw new IllegalArgumentException("Choose a hazard type.");
        }
        Instant createdAt = Instant.now();
        String ticketNo = nextTicketNo(TicketType.HAZARD, createdAt);
        TicketPriority priority = form.isImmediateDanger() ? TicketPriority.URGENT : TicketPriority.NORMAL;
        String exactLocation = form.getExactLocation() == null || form.getExactLocation().isBlank()
                ? form.getPurok().trim() : form.getExactLocation().trim();
        String reportedBy = form.getReportedBy() == null || form.getReportedBy().isBlank()
                ? owner.getContactName() : form.getReportedBy().trim();
        Ticket ticket = new Ticket(ticketNo, TicketType.HAZARD, form.getTitle().trim(), form.getPurok().trim(),
                form.getDescription().trim(), refer ? TicketStatus.REFERRED : TicketStatus.OPEN, priority,
                exactLocation, reportedBy, null, createdAt, null, owner);
        ticket.setHazardType(hazardType.getLabel());
        return ticketRepository.saveAndFlush(ticket);
    }

    @Transactional
    public Ticket referHazard(Long ticketId, Long ownerId) {
        Ticket ticket = requireOwnedHazard(ticketId, ownerId);
        if (ticket.getStatus() == TicketStatus.RESOLVED) {
            throw new IllegalStateException("Resolved hazards cannot be referred.");
        }
        ticket.updateStatus(TicketStatus.REFERRED, Instant.now());
        return ticket;
    }

    @Transactional
    public Ticket resolveHazard(Long ticketId, Long ownerId) {
        Ticket ticket = requireOwnedHazard(ticketId, ownerId);
        if (ticket.getStatus() != TicketStatus.RESOLVED) {
            ticket.updateStatus(TicketStatus.RESOLVED, Instant.now());
        }
        return ticket;
    }

    @Transactional(readOnly = true)
    public Optional<Ticket> findOwnedHazard(Long ticketId, Long ownerId) {
        return ticketRepository.findByIdAndOwner_Id(ticketId, ownerId)
                .filter(ticket -> ticket.getType() == TicketType.HAZARD);
    }

    @Transactional(readOnly = true)
    public Optional<Ticket> findOwnedTicket(Long ticketId, Long ownerId) {
        return ticketRepository.findByIdAndOwner_Id(ticketId, ownerId);
    }

    @Transactional
    public boolean deleteStreetlightTicket(Long ticketId, Long ownerId) {
        Optional<Ticket> ownedTicket = ticketRepository.findByIdAndOwner_Id(ticketId, ownerId);
        if (ownedTicket.isEmpty() || ownedTicket.get().getType() != TicketType.STREETLIGHT) {
            return false;
        }

        List<Referral> referrals = referralRepository.findAllByTicket_Id(ticketId);
        for (Referral referral : referrals) {
            followUpRepository.deleteAllByReferral_Id(referral.getId());
        }
        referralRepository.deleteAll(referrals);
        ticketRepository.delete(ownedTicket.get());
        return true;
    }

    @Transactional
    public void updateStatus(Long ticketId, Long ownerId, TicketStatus status) {
        Ticket ticket = requireOwnedTicket(ticketId, ownerId);
        ticket.updateStatus(status, Instant.now());
    }

    @Transactional
    public void updateDetails(Long ticketId, Long ownerId, TicketEditForm form) {
        Ticket ticket = requireOwnedTicket(ticketId, ownerId);
        String electrician = form.getAssignedElectrician() == null || form.getAssignedElectrician().isBlank()
                ? null : form.getAssignedElectrician().trim();
        if (electrician != null && !electricianRepository.existsByOwner_IdAndName(ownerId, electrician)) {
            throw new IllegalArgumentException("Choose an electrician from your barangay's list.");
        }
        String exactLocation = form.getExactLocation() == null || form.getExactLocation().isBlank()
                ? form.getPurok().trim() : form.getExactLocation().trim();
        ticket.updateDetails(form.getTitle().trim(), form.getPurok().trim(), exactLocation,
                form.getDescription().trim(), form.getPriority(), electrician);
    }

    private Ticket requireOwnedTicket(Long ticketId, Long ownerId) {
        return ticketRepository.findByIdAndOwner_Id(ticketId, ownerId)
                .orElseThrow(() -> new java.util.NoSuchElementException("Ticket not found"));
    }

    private Ticket requireOwnedHazard(Long ticketId, Long ownerId) {
        return findOwnedHazard(ticketId, ownerId)
                .orElseThrow(() -> new java.util.NoSuchElementException("Hazard not found"));
    }

    private String nextTicketNo(TicketType type, Instant createdAt) {
        int year = Year.from(createdAt.atZone(zoneId)).getValue();
        Instant start = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant();
        Instant end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant();
        long sequence = ticketRepository.countByTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                type, start, end) + 1;
        String prefix = type == TicketType.STREETLIGHT ? "SL" : "HZ";
        return String.format(Locale.ROOT, "%s-%04d-%04d", prefix, year, sequence);
    }
}