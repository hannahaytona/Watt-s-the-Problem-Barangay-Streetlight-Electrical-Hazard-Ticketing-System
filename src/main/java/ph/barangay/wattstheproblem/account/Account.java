package ph.barangay.wattstheproblem.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String barangayName;

    @Column(nullable = false, length = 120)
    private String city;

    @Column(nullable = false, length = 120)
    private String province;

    @Column(nullable = false, length = 120)
    private String contactName;

    @Column(nullable = false, length = 120)
    private String position;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    @Column(nullable = false, length = 24)
    private String mobile;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false)
    private Instant registeredAt;

    protected Account() {
    }

    public Account(String barangayName, String city, String province, String contactName, String position,
                   String email, String mobile, String passwordHash, Instant registeredAt) {
        this.barangayName = barangayName;
        this.city = city;
        this.province = province;
        this.contactName = contactName;
        this.position = position;
        this.email = email;
        this.mobile = mobile;
        this.passwordHash = passwordHash;
        this.registeredAt = registeredAt;
    }

    public Long getId() {
        return id;
    }

    public String getBarangayName() {
        return barangayName;
    }

    public String getCity() {
        return city;
    }

    public String getProvince() {
        return province;
    }

    public String getContactName() {
        return contactName;
    }

    public String getPosition() {
        return position;
    }

    public String getEmail() {
        return email;
    }

    public String getMobile() {
        return mobile;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Instant getRegisteredAt() {
        return registeredAt;
    }
}