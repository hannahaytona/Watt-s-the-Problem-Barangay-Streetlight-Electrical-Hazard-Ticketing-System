package ph.barangay.wattstheproblem.referral;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public enum ReferralStatus {
    REFERRED("Referred"),
    OVERDUE("Overdue"),
    RESOLVED("Resolved");

    private final String label;

    ReferralStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String getKey() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ReferralStatus of(Referral referral, Instant now) {
        if (referral.isResolved()) {
            return RESOLVED;
        }
        if (referral.getReferredAt().plus(2, ChronoUnit.DAYS).isBefore(now)) {
            return OVERDUE;
        }
        return REFERRED;
    }
}
