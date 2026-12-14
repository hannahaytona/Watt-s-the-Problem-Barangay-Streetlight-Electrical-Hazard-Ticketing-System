package ph.barangay.wattstheproblem.inventory;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class EditPartForm {

    @NotBlank(message = "Enter a part name.")
    @Size(max = 160, message = "Part name must be 160 characters or fewer.")
    private String name;

    @NotBlank(message = "Choose a category.")
    private String category;

    @Size(max = 80, message = "Category name must be 80 characters or fewer.")
    private String otherCategory;

    @NotNull(message = "Enter a quantity.")
    @Min(value = 0, message = "Quantity cannot be negative.")
    private Integer quantity;

    @Min(value = 1, message = "Reorder level must be at least 1.")
    private Integer reorderLevel;

    public boolean isOtherSelected() {
        return InventoryCategory.OTHER.getLabel().equalsIgnoreCase(category);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getOtherCategory() {
        return otherCategory;
    }

    public void setOtherCategory(String otherCategory) {
        this.otherCategory = otherCategory;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Integer getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(Integer reorderLevel) {
        this.reorderLevel = reorderLevel;
    }
}
