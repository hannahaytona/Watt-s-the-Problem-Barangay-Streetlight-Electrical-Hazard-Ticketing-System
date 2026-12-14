package ph.barangay.wattstheproblem.ticket;

public enum TicketStatus {
    OPEN("Reported"),
    REFERRED("Referred"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}