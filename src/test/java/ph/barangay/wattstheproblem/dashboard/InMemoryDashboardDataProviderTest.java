package ph.barangay.wattstheproblem.dashboard;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryDashboardDataProviderTest {

    @Test
    void demoDataUsesTheRequestedMonthAndConsistentCounts() {
        YearMonth month = YearMonth.now();
        DashboardData data = new InMemoryDashboardDataProvider(true).getDashboardData(month, null);

        assertTrue(data.hasData());
        assertEquals(35, data.totalTickets());
        assertEquals(12, data.openCount());
        assertEquals(8, data.referredCount());
        assertEquals(6, data.inProgressCount());
        assertEquals(9, data.resolvedCount());
        assertEquals("12,8,6,9", data.statusCountsCsv());
    }

    @Test
    void previousMonthReturnsItsOwnDemoSample() {
        YearMonth month = YearMonth.now().minusMonths(1);
        DashboardData data = new InMemoryDashboardDataProvider(true).getDashboardData(month, null);

        assertTrue(data.hasData());
        assertEquals(22, data.totalTickets());
        assertEquals(8, data.openCount());
        assertEquals(5, data.referredCount());
        assertEquals(3, data.inProgressCount());
        assertEquals(6, data.resolvedCount());
        assertEquals("8,5,3,6", data.statusCountsCsv());

        DashboardData unseededMonth = new InMemoryDashboardDataProvider(true).getDashboardData(month.plusMonths(2), null);
        assertFalse(unseededMonth.hasData());
    }

    @Test
    void seedOffReturnsACompleteZeroedMonthForEmptyStates() {
        YearMonth month = YearMonth.of(2027, 2);
        DashboardData data = new InMemoryDashboardDataProvider(false).getDashboardData(month, null);

        assertFalse(data.hasData());
        assertEquals(0, data.totalTickets());
        assertEquals("0,0,0,0", data.statusCountsCsv());
    }
}