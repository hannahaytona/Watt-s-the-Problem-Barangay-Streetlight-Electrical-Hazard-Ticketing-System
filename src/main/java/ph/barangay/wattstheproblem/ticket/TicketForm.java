package ph.barangay.wattstheproblem.ticket;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class TicketForm {

    @NotNull(message = "Choose a ticket type.")
    private TicketType type;

    @NotNull(message = "Choose a priority.")
    private TicketPriority priority = TicketPriority.NORMAL;

    @NotBlank(message = "Enter a ticket title.")
    @Size(max = 160, message = "Title must be 160 characters or fewer.")
    private String title;

    @NotBlank(message = "Enter a purok or location.")
    @Size(max = 120, message = "Purok must be 120 characters or fewer.")
    private String purok;

    @Size(max = 200, message = "Exact location must be 200 characters or fewer.")
    private String exactLocation;

    @NotBlank(message = "Describe the issue.")
    @Size(max = 2000, message = "Description must be 2000 characters or fewer.")
    private String description;

    public TicketType getType() {
        return type;
    }

    public void setType(TicketType type) {
        this.type = type;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public void setPriority(TicketPriority priority) {
        this.priority = priority;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getPurok() {
        return purok;
    }

    public void setPurok(String purok) {
        this.purok = purok;
    }

    public String getExactLocation() {
        return exactLocation;
    }

    public void setExactLocation(String exactLocation) {
        this.exactLocation = exactLocation;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isUrgent() {
        return priority == TicketPriority.URGENT;
    }

    public void setUrgent(boolean urgent) {
        if (urgent) {
            priority = TicketPriority.URGENT;
        } else if (priority == TicketPriority.URGENT) {
            priority = TicketPriority.NORMAL;
        }
    }
}