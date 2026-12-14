package ph.barangay.wattstheproblem.ticket;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    long countByTypeAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            TicketType type, Instant start, Instant end);

    List<Ticket> findAllByOwner_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
            Long ownerId, Instant start, Instant end);

    List<Ticket> findAllByOwner_IdAndResolvedAtGreaterThanEqualAndResolvedAtLessThan(
            Long ownerId, Instant start, Instant end);

    List<Ticket> findAllByOwner_IdAndTypeOrderByCreatedAtDescIdDesc(Long ownerId, TicketType type);

    List<Ticket> findTop5ByOwner_IdAndPriorityAndStatusNotOrderByCreatedAtDescIdDesc(
            Long ownerId, TicketPriority priority, TicketStatus status);

    Optional<Ticket> findByIdAndOwner_Id(Long id, Long ownerId);

    @Query(value = "select t from Ticket t where t.owner.id = :ownerId and t.type = :type " +
            "and (:status is null or t.status = :status) " +
            "and (:priority is null or t.priority = :priority) " +
            "and (:purok is null or t.purok = :purok) " +
            "and (cast(:query as string) is null or lower(t.ticketNo) like concat('%', cast(:query as string), '%') " +
            "or lower(t.title) like concat('%', cast(:query as string), '%') " +
            "or lower(t.purok) like concat('%', cast(:query as string), '%') " +
            "or lower(t.exactLocation) like concat('%', cast(:query as string), '%')) " +
            "order by t.createdAt desc, t.id desc")
    List<Ticket> searchOwnedByType(@Param("ownerId") Long ownerId, @Param("type") TicketType type,
                                   @Param("status") TicketStatus status,
                                   @Param("priority") TicketPriority priority,
                                   @Param("purok") String purok, @Param("query") String query);

    @Query("select distinct t.purok from Ticket t where t.owner.id = :ownerId and t.type = :type " +
            "order by t.purok asc")
    List<String> findPuroksForOwnerAndType(@Param("ownerId") Long ownerId, @Param("type") TicketType type);
}