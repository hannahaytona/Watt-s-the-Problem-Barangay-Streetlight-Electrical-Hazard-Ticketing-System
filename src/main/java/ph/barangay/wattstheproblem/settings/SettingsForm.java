package ph.barangay.wattstheproblem.settings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class SettingsForm {

    @NotBlank(message = "Enter a hotline label.")
    @Size(max = 80, message = "The hotline label must be 80 characters or fewer.")
    private String hotlineLabel = AppSettingService.DEFAULT_HOTLINE_LABEL;

    @Size(max = 20, message = "Use no more than 20 characters.")
    @Pattern(regexp = "^[0-9+() -]*$", message = "Use only digits, spaces, +, -, or parentheses.")
    private String hotlineNumber = "";

    @Size(max = 20, message = "Use no more than 20 characters.")
    @Pattern(regexp = "^[0-9+() -]*$", message = "Use only digits, spaces, +, -, or parentheses.")
    private String batelecNumber = "";

    public String getHotlineLabel() {
        return hotlineLabel;
    }

    public void setHotlineLabel(String hotlineLabel) {
        this.hotlineLabel = hotlineLabel;
    }

    public String getHotlineNumber() {
        return hotlineNumber;
    }

    public void setHotlineNumber(String hotlineNumber) {
        this.hotlineNumber = hotlineNumber;
    }

    public String getBatelecNumber() {
        return batelecNumber;
    }

    public void setBatelecNumber(String batelecNumber) {
        this.batelecNumber = batelecNumber;
    }
}