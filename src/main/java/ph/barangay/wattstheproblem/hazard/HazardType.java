package ph.barangay.wattstheproblem.hazard;

import java.util.Arrays;
import java.util.List;

public enum HazardType {
    LOW_HANGING_WIRE("Low-hanging wire"),
    EXPOSED_WIRING("Exposed wiring"),
    DAMAGED_POLE("Damaged pole"),
    LOOSE_SERVICE_LINE("Loose service line"),
    DAMAGED_JUNCTION_BOX("Damaged junction box"),
    OTHER("Other");

    private final String label;

    HazardType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static List<String> labels() {
        return Arrays.stream(values()).map(HazardType::getLabel).toList();
    }

    public static HazardType fromLabel(String label) {
        if (label == null) {
            return null;
        }
        String trimmed = label.trim();
        return Arrays.stream(values())
                .filter(type -> type.label.equalsIgnoreCase(trimmed))
                .findFirst()
                .orElse(null);
    }
}
