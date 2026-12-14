package ph.barangay.wattstheproblem.account;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import ph.barangay.wattstheproblem.web.RegistrationForm;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountService(AccountRepository accountRepository, PasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * @return {@code false} when the email has already been registered.
     */
    public boolean register(RegistrationForm form) {
        String email = normalizeEmail(form.getEmail());
        Account account = new Account(
                form.getBarangayName().trim(),
                form.getCity().trim(),
                form.getProvince().trim(),
                form.getContactName().trim(),
                form.getPosition().trim(),
                email,
                normalizeMobile(form.getMobile()),
                passwordEncoder.encode(form.getPassword()),
                Instant.now()
        );

        try {
            accountRepository.saveAndFlush(account);
            return true;
        } catch (DataIntegrityViolationException exception) {
            return false;
        }
    }

    public boolean authenticate(String email, String password) {
        return authenticateAccount(email, password).isPresent();
    }

    public Optional<BarangayAccount> authenticateAccount(String email, String password) {
        if (email == null || password == null) {
            return Optional.empty();
        }

        return accountRepository.findByEmail(normalizeEmail(email))
                .filter(account -> passwordEncoder.matches(password, account.getPasswordHash()))
                .map(AccountService::toBarangayAccount);
    }

    public Optional<BarangayAccount> findAccountByEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return accountRepository.findByEmail(normalizeEmail(email)).map(AccountService::toBarangayAccount);
    }

    private static BarangayAccount toBarangayAccount(Account account) {
        return new BarangayAccount(
                account.getId(), account.getBarangayName(), account.getCity(), account.getProvince(),
                account.getContactName(), account.getPosition(), account.getEmail(), account.getMobile(),
                account.getPasswordHash(), account.getRegisteredAt());
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeMobile(String mobile) {
        return mobile == null ? "" : mobile.replaceAll("[\\s-]", "");
    }
}
