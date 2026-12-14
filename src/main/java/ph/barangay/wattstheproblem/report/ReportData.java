package ph.barangay.wattstheproblem.report;

import java.util.List;

public record ReportData(
        int ticketsLogged,
        int ticketsResolved,
        int hazardsReferred,
        String averageRepairTime,
        int urgentTickets,
        int stillOpen,
        int resolutionRate,
        String mostActivePurokSummary,
        List<PurokReport> puroks
) {

    public ReportData {
        puroks = List.copyOf(puroks);
    }

    public boolean hasPuroks() {
        return !puroks.isEmpty();
    }

    public boolean hasTickets() {
        return ticketsLogged > 0;
    }

    public record PurokReport(String purok, int count, int percent) {
    }
}
