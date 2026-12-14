package ph.barangay.wattstheproblem.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    long countByItem_Owner_IdAndTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Long ownerId, StockMovementType type, Instant start, Instant end);
}
