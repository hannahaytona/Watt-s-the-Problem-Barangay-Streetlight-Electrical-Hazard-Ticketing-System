package ph.barangay.wattstheproblem.referral;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public record FollowUpRow(String note, String date) {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.ENGLISH);

    public static FollowUpRow from(FollowUp followUp, ZoneId zoneId) {
        return new FollowUpRow(
                followUp.getNote(),
                DATE_FORMAT.format(followUp.getCreatedAt().atZone(zoneId))
        );
    }
}
