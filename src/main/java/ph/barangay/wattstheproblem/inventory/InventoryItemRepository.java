package ph.barangay.wattstheproblem.inventory;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    @Query("select item from InventoryItem item where item.owner.id = :ownerId " +
            "and item.quantity <= item.reorderLevel order by item.quantity asc, item.id asc")
    List<InventoryItem> findLowStockForOwner(@Param("ownerId") Long ownerId, Pageable pageable);

    List<InventoryItem> findAllByOwner_IdOrderByNameAsc(Long ownerId);

    boolean existsByOwner_IdAndSkuIgnoreCase(Long ownerId, String sku);

    boolean existsByOwner_IdAndSkuIgnoreCaseAndIdNot(Long ownerId, String sku, Long id);

    @Query("select item.sku from InventoryItem item where item.owner.id = :ownerId " +
            "and lower(item.sku) like lower(concat(:prefix, '-%'))")
    List<String> findSkusByOwnerAndPrefix(@Param("ownerId") Long ownerId, @Param("prefix") String prefix);
}