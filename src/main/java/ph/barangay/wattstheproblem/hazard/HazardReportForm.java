package ph.barangay.wattstheproblem.hazard;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class HazardReportForm {

    @NotBlank(message = "Enter a report title.")
    @Size(max = 160, message = "Title must be 160 characters or fewer.")
    private String title;

    @NotBlank(message = "Enter a purok.")
    @Size(max = 120, message = "Purok must be 120 characters or fewer.")
    private String purok;

    @NotBlank(message = "Choose a hazard type.")
    private String hazardType;

    @Size(max = 200, message = "Exact location must be 200 characters or fewer.")
    private String exactLocation;

    @NotBlank(message = "Describe the hazard.")
    @Size(max = 2000, message = "Description must be 2000 characters or fewer.")
    private String description;

    @NotBlank(message = "Enter who reported the hazard.")
    @Size(max = 120, message = "Reported by must be 120 characters or fewer.")
    private String reportedBy;

    private boolean immediateDanger;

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

    public String getHazardType() {
        return hazardType;
    }

    public void setHazardType(String hazardType) {
        this.hazardType = hazardType;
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

    public String getReportedBy() {
        return reportedBy;
    }

    public void setReportedBy(String reportedBy) {
        this.reportedBy = reportedBy;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public void setImmediateDanger(boolean immediateDanger) {
        this.immediateDanger = immediateDanger;
    }
}
