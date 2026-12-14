package ph.barangay.wattstheproblem.electrician;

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

@Entity
@Table(name = "electricians", uniqueConstraints =
        @UniqueConstraint(columnNames = {"owner_account_id", "name"}))
public class Electrician {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 40)
    private String contactNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_account_id", nullable = false)
    private Account owner;

    protected Electrician() {
    }

    public Electrician(String name, Account owner) {
        this(name, null, owner);
    }

    public Electrician(String name, String contactNumber, Account owner) {
        this.name = name;
        this.contactNumber = contactNumber;
        this.owner = owner;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public Account getOwner() {
        return owner;
    }
}