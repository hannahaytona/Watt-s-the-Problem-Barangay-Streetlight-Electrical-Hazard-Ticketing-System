package ph.barangay.wattstheproblem.report;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.barangay.wattstheproblem.referral.ReferralRepository;
import ph.barangay.wattstheproblem.report.ReportData.PurokReport;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketType;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ReportService {

    private final TicketRepository ticketRepository;
    private final ReferralRepository referralRepository;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public ReportService(TicketRepository ticketRepository, ReferralRepository referralRepository) {
        this.ticketRepository = ticketRepository;
        this.referralRepository = referralRepository;
    }

    @Transactional(readOnly = true)
    public ReportData build(YearMonth month, Long accountId) {
        Instant start = month.atDay(1).atStartOfDay(zoneId).toInstant();
        Instant end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant();

        List<Ticket> loggedTickets = accountId == null ? List.of()
                : ticketRepository.findAllByOwner_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
                        accountId, start, end);
        List<Ticket> resolvedTickets = accountId == null ? List.of()
                : ticketRepository.findAllByOwner_IdAndResolvedAtGreaterThanEqualAndResolvedAtLessThan(
                        accountId, start, end);
        int hazardsReferred = accountId == null ? 0 : Math.toIntExact(
                referralRepository.countByOwner_IdAndReferredAtGreaterThanEqualAndReferredAtLessThan(
                        accountId, start, end));

        String averageRepairTime = averageRepairTime(resolvedTickets);
        int ticketsLogged = loggedTickets.size();
        int ticketsResolved = resolvedTickets.size();
        int urgentTickets = (int) loggedTickets.stream()
                .filter(ticket -> ticket.getPriority() == TicketPriority.URGENT)
                .count();
        int resolutionRate = ticketsLogged == 0 ? 0
                : (int) Math.round(ticketsResolved * 100.0 / ticketsLogged);
        List<PurokReport> puroks = purokReports(loggedTickets);
        String mostActivePurokSummary = puroks.isEmpty() ? "—"
                : String.format(Locale.ROOT, "%s (%d %s)", puroks.get(0).purok(), puroks.get(0).count(),
                puroks.get(0).count() == 1 ? "ticket" : "tickets");

        return new ReportData(
                ticketsLogged,
                ticketsResolved,
                hazardsReferred,
                averageRepairTime,
                urgentTickets,
                ticketsLogged - ticketsResolved,
                resolutionRate,
                mostActivePurokSummary,
                puroks
        );
    }

    private String averageRepairTime(List<Ticket> resolvedTickets) {
        List<Ticket> resolvedStreetlights = resolvedTickets.stream()
                .filter(ticket -> ticket.getType() == TicketType.STREETLIGHT)
                .filter(ticket -> ticket.getResolvedAt() != null)
                .toList();
        if (resolvedStreetlights.isEmpty()) {
            return "N/A";
        }
        long totalMinutes = resolvedStreetlights.stream()
                .mapToLong(ticket -> Math.max(0,
                        Duration.between(ticket.getCreatedAt(), ticket.getResolvedAt()).toMinutes()))
                .sum();
        double averageDays = totalMinutes / (60.0 * 24.0) / resolvedStreetlights.size();
        return String.format(Locale.ROOT, "%.1f days", averageDays);
    }

    private List<PurokReport> purokReports(List<Ticket> loggedTickets) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        loggedTickets.forEach(ticket -> counts.merge(ticket.getPurok(), 1, Integer::sum));
        int maxCount = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (maxCount == 0) {
            return List.of();
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(entry -> new PurokReport(entry.getKey(), entry.getValue(),
                        Math.max(1, (int) Math.round(entry.getValue() * 100.0 / maxCount))))
                .toList();
    }

}
