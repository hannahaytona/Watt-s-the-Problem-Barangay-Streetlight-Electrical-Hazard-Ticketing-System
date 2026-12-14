package ph.barangay.wattstheproblem.electrician;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ElectricianRepository extends JpaRepository<Electrician, Long> {

    List<Electrician> findAllByOwner_IdOrderByNameAsc(Long ownerId);

    boolean existsByOwner_IdAndName(Long ownerId, String name);
}