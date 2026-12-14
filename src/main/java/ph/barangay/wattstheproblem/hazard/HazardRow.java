package ph.barangay.wattstheproblem.hazard;

import ph.barangay.wattstheproblem.ticket.Ticket;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public record HazardRow(Long id, String reportNo, String purok, String title, String severityKey,
                        String severityLabel, String statusKey, String statusLabel, String reportedDate,
                        boolean archived) {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);

    public static HazardRow from(Ticket ticket, ZoneId zoneId, boolean archived) {
        String severityKey = ticket.getPriority().name().toLowerCase(Locale.ROOT);
        String statusKey = ticket.getStatus().name().toLowerCase(Locale.ROOT);
        return new HazardRow(
                ticket.getId(),
                ticket.getTicketNo(),
                ticket.getPurok(),
                ticket.getTitle(),
                severityKey,
                ticket.getPriority().getLabel(),
                statusKey,
                hazardStatusLabel(ticket),
                DATE_FORMAT.format(ticket.getCreatedAt().atZone(zoneId)),
                archived
        );
    }

    private static String hazardStatusLabel(Ticket ticket) {
        return switch (ticket.getStatus()) {
            case OPEN -> "Reported";
            case REFERRED -> "Referred";
            case RESOLVED -> "Resolved";
            default -> ticket.getStatus().getLabel();
        };
    }
}
