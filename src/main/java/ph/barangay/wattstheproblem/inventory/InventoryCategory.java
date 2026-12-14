package ph.barangay.wattstheproblem.inventory;

import java.util.Arrays;
import java.util.List;

public enum InventoryCategory {

    LIGHTING("Lighting", "LGT", 15),
    CONTROLS("Controls", "CTL", 5),
    HARDWARE("Hardware", "HRD", 10),
    ELECTRICAL("Electrical", "ELC", 10),
    OTHER("Other", "OTH", 10);

    private final String label;
    private final String skuPrefix;
    private final int defaultReorderLevel;

    InventoryCategory(String label, String skuPrefix, int defaultReorderLevel) {
        this.label = label;
        this.skuPrefix = skuPrefix;
        this.defaultReorderLevel = defaultReorderLevel;
    }

    public String getLabel() {
        return label;
    }

    public String getSkuPrefix() {
        return skuPrefix;
    }

    public int getDefaultReorderLevel() {
        return defaultReorderLevel;
    }

    public static InventoryCategory fromLabel(String label) {
        if (label == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(category -> category.label.equalsIgnoreCase(label.trim()))
                .findFirst()
                .orElse(null);
    }

    public static List<String> labels() {
        return Arrays.stream(values()).map(InventoryCategory::getLabel).toList();
    }
}
