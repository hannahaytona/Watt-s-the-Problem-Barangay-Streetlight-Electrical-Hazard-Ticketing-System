package ph.barangay.wattstheproblem.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class RegistrationForm {

    @NotBlank(message = "Barangay name is required.")
    @Size(max = 120, message = "Barangay name must be 120 characters or fewer.")
    private String barangayName;

    @NotBlank(message = "City / Municipality is required.")
    @Size(max = 120, message = "City / Municipality must be 120 characters or fewer.")
    private String city;

    @NotBlank(message = "Province is required.")
    @Size(max = 120, message = "Province must be 120 characters or fewer.")
    private String province;

    @NotBlank(message = "Contact person full name is required.")
    @Size(max = 120, message = "Contact person full name must be 120 characters or fewer.")
    private String contactName;

    @NotBlank(message = "Position / Role is required.")
    @Size(max = 120, message = "Position / Role must be 120 characters or fewer.")
    private String position;

    @NotBlank(message = "Official email address is required.")
    @Email(message = "Enter a valid email address.")
    @Size(max = 160, message = "Email address is too long.")
    private String email;

    @NotBlank(message = "Mobile number is required.")
    @Pattern(
            regexp = "^(?:09\\d{9}|\\+639\\d{9}|09\\d{2}[ -]?\\d{3}[ -]?\\d{4}|\\+63[ -]?9\\d{2}[ -]?\\d{3}[ -]?\\d{4})$",
            message = "Enter a valid PH mobile number (09XXXXXXXXX or +639XXXXXXXXX)."
    )
    private String mobile;

    @NotBlank(message = "Password is required.")
    @Size(min = 8, max = 128, message = "Password must be at least 8 characters.")
    private String password;

    @NotBlank(message = "Please confirm your password.")
    private String confirmPassword;

    private boolean authorized;

    public String getBarangayName() {
        return barangayName;
    }

    public void setBarangayName(String barangayName) {
        this.barangayName = barangayName;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getProvince() {
        return province;
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public String getContactName() {
        return contactName;
    }

    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public boolean isAuthorized() {
        return authorized;
    }

    public void setAuthorized(boolean authorized) {
        this.authorized = authorized;
    }
}
