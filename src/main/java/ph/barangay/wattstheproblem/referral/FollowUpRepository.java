package ph.barangay.wattstheproblem.referral;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FollowUpRepository extends JpaRepository<FollowUp, Long> {

    List<FollowUp> findAllByReferral_IdOrderByCreatedAtDescIdDesc(Long referralId);

    void deleteAllByReferral_Id(Long referralId);

    long countByReferral_Id(Long referralId);
}
