package ph.barangay.wattstheproblem.dashboard;

import ph.barangay.wattstheproblem.ticket.Ticket;

import java.util.List;

public interface DashboardAttentionProvider {

    List<Ticket> getUrgentTickets(Long accountId);

    List<LowStockItem> getLowStockItems(Long accountId);

    record LowStockItem(String name, int quantity, int reorderLevel, int progressPercent) {
    }
}