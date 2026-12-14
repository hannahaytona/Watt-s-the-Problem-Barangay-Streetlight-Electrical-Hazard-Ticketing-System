package ph.barangay.wattstheproblem.ticket;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ph.barangay.wattstheproblem.account.Account;

import java.time.Instant;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 12)
    private String ticketNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketType type;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 120)
    private String purok;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketStatus status;

    @Column(nullable = false)
    private boolean urgent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) default 'NORMAL'")
    private TicketPriority priority;

    @Column(name = "exact_location", nullable = false, length = 200,
            columnDefinition = "varchar(200) default ''")
    private String exactLocation;

    @Column(name = "reported_by", nullable = false, length = 120,
            columnDefinition = "varchar(120) default ''")
    private String reportedBy;

    @Column(name = "hazard_type", nullable = false, length = 80,
            columnDefinition = "varchar(80) default ''")
    private String hazardType = "";

    @Column(name = "assigned_electrician", length = 120)
    private String assignedElectrician;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant resolvedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_account_id", nullable = false)
    private Account owner;

    protected Ticket() {
    }

    public Ticket(String ticketNo, TicketType type, String title, String purok, String description,
                  TicketStatus status, boolean urgent, Instant createdAt, Instant resolvedAt, Account owner) {
        this(ticketNo, type, title, purok, description, status,
                urgent ? TicketPriority.URGENT : TicketPriority.NORMAL, purok, owner.getContactName(), null,
                createdAt, resolvedAt, owner);
    }

    public Ticket(String ticketNo, TicketType type, String title, String purok, String description,
                  TicketStatus status, TicketPriority priority, String exactLocation, String reportedBy,
                  String assignedElectrician, Instant createdAt, Instant resolvedAt, Account owner) {
        this.ticketNo = ticketNo;
        this.type = type;
        this.title = title;
        this.purok = purok;
        this.description = description;
        this.status = status;
        this.priority = priority == null ? TicketPriority.NORMAL : priority;
        this.urgent = this.priority == TicketPriority.URGENT;
        this.exactLocation = exactLocation;
        this.reportedBy = reportedBy;
        this.assignedElectrician = assignedElectrician;
        this.createdAt = createdAt;
        this.resolvedAt = resolvedAt;
        this.owner = owner;
    }

    public Long getId() {
        return id;
    }

    public String getTicketNo() {
        return ticketNo;
    }

    public TicketType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getPurok() {
        return purok;
    }

    public String getDescription() {
        return description;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public boolean isUrgent() {
        return urgent;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public String getExactLocation() {
        return exactLocation;
    }

    public String getReportedBy() {
        return reportedBy;
    }

    public String getHazardType() {
        return hazardType;
    }

    public void setHazardType(String hazardType) {
        this.hazardType = hazardType == null ? "" : hazardType.trim();
    }

    public String getAssignedElectrician() {
        return assignedElectrician;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Account getOwner() {
        return owner;
    }

    public void updateDetails(String title, String purok, String exactLocation, String description,
                              TicketPriority priority, String assignedElectrician) {
        this.title = title;
        this.purok = purok;
        this.exactLocation = exactLocation;
        this.description = description;
        this.priority = priority;
        this.urgent = priority == TicketPriority.URGENT;
        this.assignedElectrician = assignedElectrician;
    }

    public void updateStatus(TicketStatus status, Instant updatedAt) {
        this.status = status;
        this.resolvedAt = status == TicketStatus.RESOLVED ? updatedAt : null;
    }
}