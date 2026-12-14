package ph.barangay.wattstheproblem.referral;

public record ReferralRow(Long id, String referralNo, String title, String purok,
                          String statusKey, String statusLabel, boolean overdue) {

    public static ReferralRow from(Referral referral, ReferralStatus status) {
        return new ReferralRow(
                referral.getId(),
                referral.getReferralNo(),
                referral.getTicket().getTitle(),
                referral.getTicket().getPurok(),
                status.getKey(),
                status.getLabel(),
                status == ReferralStatus.OVERDUE
        );
    }
}
