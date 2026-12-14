package ph.barangay.wattstheproblem.inventory;

public record InventoryRow(
        Long id,
        String name,
        String sku,
        String category,
        int quantity,
        int reorderLevel,
        String statusKey,
        String statusLabel,
        int progressPercent
) {

    public static InventoryRow from(InventoryItem item) {
        String statusKey;
        String statusLabel;
        if (item.getQuantity() == 0) {
            statusKey = "out";
            statusLabel = "Out";
        } else if (item.getQuantity() <= item.getReorderLevel()) {
            statusKey = "low";
            statusLabel = "Low";
        } else {
            statusKey = "in";
            statusLabel = "In stock";
        }
        int percent;
        if (item.getReorderLevel() == 0) {
            percent = item.getQuantity() > 0 ? 100 : 0;
        } else {
            percent = Math.max(0, Math.min(100, item.getQuantity() * 100 / item.getReorderLevel()));
        }
        return new InventoryRow(item.getId(), item.getName(), item.getSku(), item.getCategory(),
                item.getQuantity(), item.getReorderLevel(), statusKey, statusLabel, percent);
    }
}
