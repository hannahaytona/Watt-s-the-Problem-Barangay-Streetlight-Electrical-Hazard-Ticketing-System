package ph.barangay.wattstheproblem.dashboard;

import java.time.YearMonth;

public interface DashboardDataProvider {

    DashboardData getDashboardData(YearMonth month, Long accountId);
}