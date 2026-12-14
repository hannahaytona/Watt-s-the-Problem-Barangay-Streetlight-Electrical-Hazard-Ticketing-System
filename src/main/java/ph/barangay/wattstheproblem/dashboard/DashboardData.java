package ph.barangay.wattstheproblem.dashboard;

import java.util.List;
import java.util.stream.Collectors;

public record DashboardData(int openCount, int referredCount, int inProgressCount, int resolvedCount,
                            int totalTickets, List<StatusCount> statusBreakdown) {

    public DashboardData {
        statusBreakdown = List.copyOf(statusBreakdown);
    }

    public boolean hasData() {
        return totalTickets > 0;
    }

    public String statusCountsCsv() {
        return statusBreakdown.stream()
                .map(status -> Integer.toString(status.count()))
                .collect(Collectors.joining(","));
    }

    public record StatusCount(String key, String label, int count) {
    }
}