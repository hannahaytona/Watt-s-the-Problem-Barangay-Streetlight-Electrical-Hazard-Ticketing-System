package ph.barangay.wattstheproblem.ticket;

import jakarta.validation.constraints.NotNull;

public class TicketStatusForm {

    @NotNull(message = "Choose a status.")
    private TicketStatus status;

    public TicketStatus getStatus() {
        return status;
    }

    public void setStatus(TicketStatus status) {
        this.status = status;
    }
}