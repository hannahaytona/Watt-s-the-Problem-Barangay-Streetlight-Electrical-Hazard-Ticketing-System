package ph.barangay.wattstheproblem.referral;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReferralRepository extends JpaRepository<Referral, Long> {

    @EntityGraph(attributePaths = {"ticket", "owner"})
    List<Referral> findAllByOwner_IdOrderByReferredAtDescIdDesc(Long ownerId);

    @EntityGraph(attributePaths = {"ticket", "owner"})
    Optional<Referral> findByIdAndOwner_Id(Long id, Long ownerId);

    @EntityGraph(attributePaths = {"ticket", "owner"})
    Optional<Referral> findByTicket_IdAndOwner_Id(Long ticketId, Long ownerId);

    List<Referral> findAllByTicket_Id(Long ticketId);

    long countByOwner_IdAndReferredAtGreaterThanEqualAndReferredAtLessThan(
            Long ownerId, Instant start, Instant end);
}
