package ph.barangay.wattstheproblem.inventory;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class StockAdjustmentForm {

    @NotBlank(message = "Choose a category.")
    private String category;

    @NotNull(message = "Choose a part.")
    private Long itemId;

    @NotNull(message = "Enter a quantity.")
    @Min(value = 1, message = "Enter a quantity of at least 1.")
    private Integer quantity;

    @Size(max = 500, message = "Note must be 500 characters or fewer.")
    private String note;

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
