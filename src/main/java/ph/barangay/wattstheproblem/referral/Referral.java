package ph.barangay.wattstheproblem.referral;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import ph.barangay.wattstheproblem.account.Account;
import ph.barangay.wattstheproblem.ticket.Ticket;

import java.time.Instant;

@Entity
@Table(name = "referrals", uniqueConstraints = {
        @UniqueConstraint(name = "uk_referral_owner_no", columnNames = {"owner_account_id", "referral_no"}),
        @UniqueConstraint(name = "uk_referral_ticket", columnNames = {"ticket_id"})
})
public class Referral {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referral_no", nullable = false, length = 12)
    private String referralNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_account_id", nullable = false)
    private Account owner;

    @Column(name = "referred_at", nullable = false)
    private Instant referredAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Referral() {
    }

    public Referral(String referralNo, Ticket ticket, Account owner, Instant referredAt) {
        this.referralNo = referralNo;
        this.ticket = ticket;
        this.owner = owner;
        this.referredAt = referredAt;
    }

    public Long getId() {
        return id;
    }

    public String getReferralNo() {
        return referralNo;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public Account getOwner() {
        return owner;
    }

    public Instant getReferredAt() {
        return referredAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public boolean isResolved() {
        return resolvedAt != null;
    }

    public void resolve(Instant resolvedAt) {
        if (this.resolvedAt == null) {
            this.resolvedAt = resolvedAt == null ? Instant.now() : resolvedAt;
        }
    }
}
