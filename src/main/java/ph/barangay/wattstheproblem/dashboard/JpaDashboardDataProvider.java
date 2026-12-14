package ph.barangay.wattstheproblem.dashboard;

import org.springframework.stereotype.Service;
import ph.barangay.wattstheproblem.dashboard.DashboardData.StatusCount;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketStatus;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class JpaDashboardDataProvider implements DashboardDataProvider {

    private static final List<StatusLabel> STATUS_LABELS = List.of(
            new StatusLabel(TicketStatus.OPEN, "open", "Open"),
            new StatusLabel(TicketStatus.REFERRED, "referred", "Referred"),
            new StatusLabel(TicketStatus.IN_PROGRESS, "in-progress", "In Progress"),
            new StatusLabel(TicketStatus.RESOLVED, "resolved", "Resolved")
    );

    private final TicketRepository ticketRepository;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public JpaDashboardDataProvider(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    @Override
    public DashboardData getDashboardData(YearMonth month, Long accountId) {
        Instant start = month.atDay(1).atStartOfDay(zoneId).toInstant();
        Instant end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant();
        List<Ticket> reportedTickets = accountId == null ? List.of()
                : ticketRepository.findAllByOwner_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
                        accountId, start, end);
        List<Ticket> resolvedTickets = accountId == null ? List.of()
                : ticketRepository.findAllByOwner_IdAndResolvedAtGreaterThanEqualAndResolvedAtLessThan(
                        accountId, start, end);

        Map<TicketStatus, Integer> statusCounts = new EnumMap<>(TicketStatus.class);
        STATUS_LABELS.forEach(status -> statusCounts.put(status.status(), 0));
        reportedTickets.forEach(ticket -> statusCounts.merge(ticket.getStatus(), 1, Integer::sum));

        List<StatusCount> statusBreakdown = STATUS_LABELS.stream()
                .map(status -> new StatusCount(status.key(), status.label(), statusCounts.get(status.status())))
                .toList();
        int total = reportedTickets.size();
        return new DashboardData(
                statusCounts.get(TicketStatus.OPEN),
                statusCounts.get(TicketStatus.REFERRED),
                statusCounts.get(TicketStatus.IN_PROGRESS),
                resolvedTickets.size(),
                total,
                statusBreakdown
        );
    }

    private record StatusLabel(TicketStatus status, String key, String label) {
    }
}