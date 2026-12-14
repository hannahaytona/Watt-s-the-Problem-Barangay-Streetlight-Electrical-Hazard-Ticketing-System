package ph.barangay.wattstheproblem.dashboard;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import ph.barangay.wattstheproblem.dashboard.DashboardAttentionProvider.LowStockItem;
import ph.barangay.wattstheproblem.inventory.InventoryItem;
import ph.barangay.wattstheproblem.inventory.InventoryItemRepository;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketStatus;

import java.util.List;

@Service
public class JpaDashboardAttentionProvider implements DashboardAttentionProvider {

    private final TicketRepository ticketRepository;
    private final InventoryItemRepository inventoryItemRepository;

    public JpaDashboardAttentionProvider(TicketRepository ticketRepository,
                                         InventoryItemRepository inventoryItemRepository) {
        this.ticketRepository = ticketRepository;
        this.inventoryItemRepository = inventoryItemRepository;
    }

    @Override
    public List<Ticket> getUrgentTickets(Long accountId) {
        if (accountId == null) {
            return List.of();
        }
        return ticketRepository.findTop5ByOwner_IdAndPriorityAndStatusNotOrderByCreatedAtDescIdDesc(
                accountId, TicketPriority.URGENT, TicketStatus.RESOLVED);
    }

    @Override
    public List<LowStockItem> getLowStockItems(Long accountId) {
        if (accountId == null) {
            return List.of();
        }
        return inventoryItemRepository.findLowStockForOwner(accountId, PageRequest.of(0, 5)).stream()
                .map(JpaDashboardAttentionProvider::toLowStockItem)
                .toList();
    }

    private static LowStockItem toLowStockItem(InventoryItem item) {
        int percent = item.getReorderLevel() == 0 ? 0
                : Math.max(0, Math.min(100, item.getQuantity() * 100 / item.getReorderLevel()));
        return new LowStockItem(item.getName(), item.getQuantity(), item.getReorderLevel(), percent);
    }
}