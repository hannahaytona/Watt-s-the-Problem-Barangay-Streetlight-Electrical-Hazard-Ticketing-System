package ph.barangay.wattstheproblem.inventory;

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
@Table(name = "inventory_items", uniqueConstraints =
        @UniqueConstraint(columnNames = {"owner_account_id", "sku"}))
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 40)
    private String sku;

    @Column(nullable = false, length = 80)
    private String category;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private int reorderLevel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_account_id", nullable = false)
    private Account owner;

    protected InventoryItem() {
    }

    public InventoryItem(String name, String sku, String category, int quantity, int reorderLevel, Account owner) {
        this.name = name;
        this.sku = sku;
        this.category = category;
        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
        this.owner = owner;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSku() {
        return sku;
    }

    public String getCategory() {
        return category;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public Account getOwner() {
        return owner;
    }

    public void updateDetails(String name, String category, int quantity, int reorderLevel) {
        this.name = name;
        this.category = category;
        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
    }

    public void increaseQuantity(int amount) {
        if (amount < 1) {
            throw new IllegalArgumentException("Quantity must be at least 1.");
        }
        this.quantity += amount;
    }

    public void decreaseQuantity(int amount) {
        if (amount < 1) {
            throw new IllegalArgumentException("Quantity must be at least 1.");
        }
        if (this.quantity < amount) {
            throw new IllegalArgumentException("Not enough stock");
        }
        this.quantity -= amount;
    }
}