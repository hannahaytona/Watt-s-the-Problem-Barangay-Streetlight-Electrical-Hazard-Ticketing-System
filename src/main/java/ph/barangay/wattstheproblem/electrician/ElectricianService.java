package ph.barangay.wattstheproblem.electrician;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ph.barangay.wattstheproblem.account.Account;
import ph.barangay.wattstheproblem.account.AccountRepository;

@Service
public class ElectricianService {

    private final AccountRepository accountRepository;
    private final ElectricianRepository electricianRepository;

    public ElectricianService(AccountRepository accountRepository, ElectricianRepository electricianRepository) {
        this.accountRepository = accountRepository;
        this.electricianRepository = electricianRepository;
    }

    @Transactional
    public Electrician create(Long ownerId, ElectricianForm form) {
        String name = form.getName().trim();
        if (electricianRepository.existsByOwner_IdAndName(ownerId, name)) {
            throw new IllegalArgumentException("An electrician with this name already exists.");
        }
        Account owner = accountRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Barangay account not found."));
        Electrician electrician = new Electrician(name, form.getContactNumber().trim(), owner);
        return electricianRepository.save(electrician);
    }
}