package ph.barangay.wattstheproblem.electrician;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ElectricianForm {

    @NotBlank(message = "Enter an electrician name.")
    @Size(max = 120, message = "Name must be 120 characters or fewer.")
    private String name;

    @NotBlank(message = "Enter a contact number.")
    @Size(max = 40, message = "Contact number must be 40 characters or fewer.")
    private String contactNumber;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }
}