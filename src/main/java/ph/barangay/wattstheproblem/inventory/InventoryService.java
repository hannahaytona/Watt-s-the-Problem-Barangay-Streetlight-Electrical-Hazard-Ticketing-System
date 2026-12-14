package ph.barangay.wattstheproblem.inventory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.barangay.wattstheproblem.account.Account;
import ph.barangay.wattstheproblem.account.AccountRepository;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class InventoryService {

    private static final int MAX_SKU_ATTEMPTS = 25;

    private final InventoryItemRepository inventoryItemRepository;
    private final StockMovementRepository stockMovementRepository;
    private final AccountRepository accountRepository;

    public InventoryService(InventoryItemRepository inventoryItemRepository,
                            StockMovementRepository stockMovementRepository,
                            AccountRepository accountRepository) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public List<InventoryItem> listItems(Long ownerId) {
        return inventoryItemRepository.findAllByOwner_IdOrderByNameAsc(ownerId);
    }

    public InventoryItem create(Long ownerId, AddPartForm form) {
        InventoryCategory category = InventoryCategory.fromLabel(form.getCategory());
        if (category == null) {
            throw new IllegalArgumentException("Choose a category.");
        }
        String categoryLabel = resolveCategoryLabel(category, form.getOtherCategory());
        Account owner = accountRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Barangay account not found."));

        for (int attempt = 0; attempt < MAX_SKU_ATTEMPTS; attempt++) {
            String sku = nextSku(ownerId, category.getSkuPrefix());
            InventoryItem item = new InventoryItem(form.getName().trim(), sku, categoryLabel,
                    form.getQuantity(), category.getDefaultReorderLevel(), owner);
            try {
                return inventoryItemRepository.saveAndFlush(item);
            } catch (DataIntegrityViolationException conflict) {
                // Another part took this SKU; generate the next number and try again.
            }
        }
        throw new IllegalStateException("Could not generate a unique SKU. Please try again.");
    }

    @Transactional
    public void update(Long itemId, Long ownerId, EditPartForm form) {
        InventoryItem item = requireOwnedItem(itemId, ownerId);
        InventoryCategory category = InventoryCategory.fromLabel(form.getCategory());
        if (category == null) {
            throw new IllegalArgumentException("Choose a category.");
        }
        String categoryLabel = resolveCategoryLabel(category, form.getOtherCategory());
        int reorderLevel = form.getReorderLevel() == null
                ? category.getDefaultReorderLevel()
                : form.getReorderLevel();
        item.updateDetails(form.getName().trim(), categoryLabel, form.getQuantity(), reorderLevel);
    }

    @Transactional
    public InventoryItem stockIn(Long itemId, Long ownerId, int quantity, String note) {
        InventoryItem item = requireOwnedItem(itemId, ownerId);
        item.increaseQuantity(quantity);
        recordMovement(item, StockMovementType.IN, quantity, note);
        return item;
    }

    @Transactional
    public InventoryItem stockOut(Long itemId, Long ownerId, int quantity, String note) {
        InventoryItem item = requireOwnedItem(itemId, ownerId);
        item.decreaseQuantity(quantity);
        recordMovement(item, StockMovementType.OUT, quantity, note);
        return item;
    }

    @Transactional(readOnly = true)
    public InventoryItem requireOwnedItem(Long itemId, Long ownerId) {
        return inventoryItemRepository.findById(itemId)
                .filter(item -> item.getOwner().getId().equals(ownerId))
                .orElseThrow(() -> new NoSuchElementException("Inventory item not found"));
    }

    private String nextSku(Long ownerId, String prefix) {
        String marker = prefix + "-";
        int highest = 0;
        for (String sku : inventoryItemRepository.findSkusByOwnerAndPrefix(ownerId, prefix)) {
            if (sku == null || !sku.regionMatches(true, 0, marker, 0, marker.length())) {
                continue;
            }
            String suffix = sku.substring(marker.length());
            if (!suffix.chars().allMatch(Character::isDigit)) {
                continue;
            }
            try {
                highest = Math.max(highest, Integer.parseInt(suffix));
            } catch (NumberFormatException ignored) {
                // Ignore SKUs with numbers too large to compare.
            }
        }
        return String.format("%s-%03d", prefix, highest + 1);
    }

    private String resolveCategoryLabel(InventoryCategory category, String otherCategory) {
        if (category != InventoryCategory.OTHER) {
            return category.getLabel();
        }
        String customName = otherCategory == null ? "" : otherCategory.trim();
        if (customName.isEmpty()) {
            throw new IllegalArgumentException("Enter a category name.");
        }
        return customName;
    }

    private void recordMovement(InventoryItem item, StockMovementType type, int quantity, String note) {
        String trimmedNote = note == null || note.isBlank() ? null : note.trim();
        stockMovementRepository.save(new StockMovement(item, type, quantity, trimmedNote, Instant.now()));
    }
}
