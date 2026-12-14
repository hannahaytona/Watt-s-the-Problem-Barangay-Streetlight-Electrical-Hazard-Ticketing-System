package ph.barangay.wattstheproblem.referral;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class FollowUpForm {

    @NotBlank(message = "Enter a follow-up note.")
    @Size(max = 1000, message = "Note must be 1000 characters or fewer.")
    private String note;

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
