package ph.barangay.wattstheproblem.account;

import java.time.Instant;

/** Account details returned by the account service. */
public record BarangayAccount(
        Long id,
        String barangayName,
        String city,
        String province,
        String contactName,
        String position,
        String email,
        String mobile,
        String passwordHash,
        Instant registeredAt
) {
}
