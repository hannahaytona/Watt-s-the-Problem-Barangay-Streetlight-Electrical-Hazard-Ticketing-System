package ph.barangay.wattstheproblem.dashboard;

import java.time.YearMonth;
import java.util.List;

import ph.barangay.wattstheproblem.dashboard.DashboardData.StatusCount;
import org.springframework.beans.factory.annotation.Value;

public class InMemoryDashboardDataProvider implements DashboardDataProvider {

    private static final List<StatusCount> CURRENT_STATUSES = List.of(
            new StatusCount("open", "Open", 12),
            new StatusCount("referred", "Referred", 8),
            new StatusCount("in-progress", "In Progress", 6),
            new StatusCount("resolved", "Resolved", 9)
    );
    private static final List<StatusCount> PREVIOUS_STATUSES = List.of(
            new StatusCount("open", "Open", 8),
            new StatusCount("referred", "Referred", 5),
            new StatusCount("in-progress", "In Progress", 3),
            new StatusCount("resolved", "Resolved", 6)
    );

    private final boolean seedDemo;

    public InMemoryDashboardDataProvider(@Value("${app.seed-demo:false}") boolean seedDemo) {
        this.seedDemo = seedDemo;
    }

    @Override
    public DashboardData getDashboardData(YearMonth month, Long accountId) {
        DemoMonth demoMonth = seedDemo ? demoMonth(month) : null;
        if (demoMonth == null) {
            return emptyData();
        }

        List<StatusCount> statuses = demoMonth.statuses();
        int open = statuses.get(0).count();
        int referred = statuses.get(1).count();
        int inProgress = statuses.get(2).count();
        int resolved = statuses.get(3).count();
        int total = statuses.stream().mapToInt(StatusCount::count).sum();
        return new DashboardData(open, referred, inProgress, resolved, total, statuses);
    }

    private DemoMonth demoMonth(YearMonth month) {
        YearMonth currentMonth = YearMonth.now();
        if (month.equals(currentMonth)) {
            return new DemoMonth(CURRENT_STATUSES);
        }
        if (month.equals(currentMonth.minusMonths(1))) {
            return new DemoMonth(PREVIOUS_STATUSES);
        }
        return null;
    }

    private DashboardData emptyData() {
        List<StatusCount> statuses = List.of(
                new StatusCount("open", "Open", 0),
                new StatusCount("referred", "Referred", 0),
                new StatusCount("in-progress", "In Progress", 0),
                new StatusCount("resolved", "Resolved", 0)
        );
        return new DashboardData(0, 0, 0, 0, 0, statuses);
    }

    private record DemoMonth(List<StatusCount> statuses) {
    }
}