package ph.barangay.wattstheproblem.ticket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.barangay.wattstheproblem.account.Account;
import ph.barangay.wattstheproblem.account.AccountRepository;
import ph.barangay.wattstheproblem.electrician.Electrician;
import ph.barangay.wattstheproblem.electrician.ElectricianRepository;
import ph.barangay.wattstheproblem.hazard.HazardType;
import ph.barangay.wattstheproblem.inventory.InventoryItem;
import ph.barangay.wattstheproblem.inventory.InventoryItemRepository;
import ph.barangay.wattstheproblem.referral.Referral;
import ph.barangay.wattstheproblem.referral.ReferralRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class DemoTicketSeeder {

    private final boolean seedDemo;
    private final AccountRepository accountRepository;
    private final TicketRepository ticketRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final ElectricianRepository electricianRepository;
    private final ReferralRepository referralRepository;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public DemoTicketSeeder(@Value("${app.seed-demo:false}") boolean seedDemo,
                            AccountRepository accountRepository, TicketRepository ticketRepository,
                            InventoryItemRepository inventoryItemRepository,
                            ElectricianRepository electricianRepository,
                            ReferralRepository referralRepository) {
        this.seedDemo = seedDemo;
        this.accountRepository = accountRepository;
        this.ticketRepository = ticketRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.electricianRepository = electricianRepository;
        this.referralRepository = referralRepository;
    }

    public boolean databaseIsEmpty() {
        return seedDemo && accountRepository.count() == 0 && ticketRepository.count() == 0
                && inventoryItemRepository.count() == 0 && electricianRepository.count() == 0
                && referralRepository.count() == 0;
    }

    @Transactional
    public synchronized void seedForFirstAccount(Long accountId, boolean databaseWasEmpty) {
        if (!databaseWasEmpty || !seedDemo || ticketRepository.count() > 0 || inventoryItemRepository.count() > 0
                || electricianRepository.count() > 0 || referralRepository.count() > 0
                || accountRepository.count() != 1) {
            return;
        }

        Account account = accountRepository.findById(accountId).orElse(null);
        if (account == null) {
            return;
        }
        Map<String, Integer> sequences = new HashMap<>();
        List<Ticket> tickets = new ArrayList<>();
        addMonth(tickets, sequences, account, YearMonth.now(), 12, 8, 6, 9);
        addMonth(tickets, sequences, account, YearMonth.now().minusMonths(1), 8, 5, 3, 6);
        ticketRepository.saveAll(tickets);
        seedReferrals(tickets, account);
        inventoryItemRepository.saveAll(List.of(
                new InventoryItem("LED Bulb 50W", "LGT-050", "Lighting", 12, 15, account),
                new InventoryItem("Photocell Sensor", "CTL-012", "Controls", 0, 5, account),
                new InventoryItem("LED Bulb 100W", "LGT-100", "Lighting", 26, 10, account),
                new InventoryItem("Mounting Bracket", "HRD-021", "Hardware", 8, 10, account),
                new InventoryItem("Ceramic Socket E27", "ELC-027", "Electrical", 32, 12, account),
                new InventoryItem("Weatherproof Junction Box", "ELC-040", "Electrical", 19, 8, account)
        ));
        electricianRepository.saveAll(List.of(
                new Electrician("Ramon Cruz", account),
                new Electrician("Luis Mendoza", account)
        ));
    }

    private void seedReferrals(List<Ticket> tickets, Account owner) {
        Map<Integer, Integer> referralSequences = new HashMap<>();
        List<Referral> referrals = new ArrayList<>();
        boolean hasRecentReferral = false;
        for (Ticket ticket : tickets) {
            if (ticket.getType() != TicketType.HAZARD
                    || (ticket.getStatus() != TicketStatus.REFERRED
                    && ticket.getStatus() != TicketStatus.RESOLVED)) {
                continue;
            }
            Instant referredAt = ticket.getCreatedAt();
            if (ticket.getStatus() == TicketStatus.REFERRED && !hasRecentReferral) {
                Instant recent = Instant.now().minusSeconds(6 * 60 * 60);
                if (recent.isAfter(referredAt)) {
                    referredAt = recent;
                    hasRecentReferral = true;
                }
            }
            int year = referredAt.atZone(zoneId).getYear();
            int sequence = referralSequences.computeIfAbsent(year,
                    value -> countReferralsFor(owner.getId(), value)) + 1;
            referralSequences.put(year, sequence);
            String referralNo = String.format(Locale.ROOT, "BT-%04d-%04d", year, sequence);
            Referral referral = new Referral(referralNo, ticket, owner, referredAt);
            if (ticket.getStatus() == TicketStatus.RESOLVED) {
                referral.resolve(ticket.getResolvedAt() == null ? referredAt : ticket.getResolvedAt());
            }
            referrals.add(referral);
        }
        referralRepository.saveAll(referrals);
    }

    private int countReferralsFor(Long ownerId, int year) {
        Instant start = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant();
        Instant end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant();
        return Math.toIntExact(referralRepository.countByOwner_IdAndReferredAtGreaterThanEqualAndReferredAtLessThan(
                ownerId, start, end));
    }

    private void addMonth(List<Ticket> tickets, Map<String, Integer> sequences, Account owner, YearMonth month,
                          int open, int referred, int inProgress, int resolved) {
        int total = open + referred + inProgress + resolved;
        LocalDate today = LocalDate.now(zoneId);
        int availableDays = month.equals(YearMonth.from(today)) ? today.getDayOfMonth() : month.lengthOfMonth();
        for (int index = 0; index < total; index++) {
            TicketStatus status = statusAt(index, open, referred, inProgress);
            boolean urgentHazard = index == 1 || index == 3 || index == 5;
            TicketType type = urgentHazard || index % 2 != 0 ? TicketType.HAZARD : TicketType.STREETLIGHT;
            int day = index % Math.max(availableDays, 1) + 1;
            Instant createdAt = month.atDay(day).atTime(12, index % 60).atZone(zoneId).toInstant();
            Instant resolvedAt = status == TicketStatus.RESOLVED ? createdAt.plusSeconds(3600) : null;
            int year = month.getYear();
            String sequenceKey = type + "-" + year;
            int sequence = sequences.computeIfAbsent(sequenceKey, ignored -> countFor(type, year)) + 1;
            sequences.put(sequenceKey, sequence);
            String prefix = type == TicketType.STREETLIGHT ? "SL" : "HZ";
            String ticketNo = String.format(Locale.ROOT, "%s-%04d-%04d", prefix, year, sequence);
            boolean urgent = urgentHazard || index % 7 == 0;
            TicketPriority priority = urgent ? TicketPriority.URGENT
                    : index % 5 == 0 ? TicketPriority.HIGH : TicketPriority.NORMAL;
            String purok = "Purok " + (index % 6 + 1);
            String title = urgentHazard ? "Exposed electrical wire" :
                    "Demo " + type.name().toLowerCase(Locale.ROOT) + " ticket";
            Ticket ticket = new Ticket(ticketNo, type, title, purok, "Sample ticket data for dashboard preview.", status,
                    priority, purok + ", Barangay Mabini", owner.getContactName(), null, createdAt, resolvedAt, owner);
            if (type == TicketType.HAZARD) {
                ticket.setHazardType(HazardType.values()[index % HazardType.values().length].getLabel());
            }
            tickets.add(ticket);
        }
    }

    private int countFor(TicketType type, int year) {
        Instant start = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant();
        Instant end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant();
        return Math.toIntExact(ticketRepository.countByTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                type, start, end));
    }

    private TicketStatus statusAt(int index, int open, int referred, int inProgress) {
        if (index < open) {
            return TicketStatus.OPEN;
        }
        if (index < open + referred) {
            return TicketStatus.REFERRED;
        }
        if (index < open + referred + inProgress) {
            return TicketStatus.IN_PROGRESS;
        }
        return TicketStatus.RESOLVED;
    }
}