package ph.barangay.wattstheproblem.web;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import ph.barangay.wattstheproblem.account.AccountService;
import ph.barangay.wattstheproblem.account.BarangayAccount;
import ph.barangay.wattstheproblem.ticket.DemoTicketSeeder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Objects;
import java.util.Optional;

@Controller
public class AuthController {

    private final AccountService accounts;
    private final DemoTicketSeeder demoTicketSeeder;

    public AuthController(AccountService accounts, DemoTicketSeeder demoTicketSeeder) {
        this.accounts = accounts;
        this.demoTicketSeeder = demoTicketSeeder;
    }

    @GetMapping("/login")
    public String loginPage(Model model) {
        if (!model.containsAttribute("loginForm")) {
            model.addAttribute("loginForm", new LoginForm());
        }
        return "login";
    }

    @PostMapping("/login")
    public String login(
            @Valid @ModelAttribute("loginForm") LoginForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes,
            HttpServletRequest request
    ) {
        if (bindingResult.hasErrors()) {
            form.setPassword("");
            return "login";
        }

        Optional<BarangayAccount> account = accounts.authenticateAccount(form.getEmail(), form.getPassword());
        if (account.isEmpty()) {
            form.setPassword("");
            bindingResult.reject("invalidCredentials", "Email or password is incorrect.");
            return "login";
        }

        request.getSession(true).setAttribute(
                DashboardController.AUTHENTICATED_CONTACT_NAME,
                account.get().contactName()
        );
        request.getSession(true).setAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID, account.get().id());
        redirectAttributes.addFlashAttribute("successMessage", "Signed in successfully.");
        return "redirect:/dashboard";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        if (!model.containsAttribute("registrationForm")) {
            model.addAttribute("registrationForm", new RegistrationForm());
        }
        return "register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registrationForm") RegistrationForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes
    ) {
        boolean databaseWasEmpty = demoTicketSeeder.databaseIsEmpty();
        if (!Objects.equals(form.getPassword(), form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match.");
        }

        if (!form.isAuthorized()) {
            bindingResult.rejectValue(
                    "authorized",
                    "authorized.required",
                    "Please confirm that you are an authorized representative of this barangay."
            );
        }

        if (bindingResult.hasErrors()) {
            clearPasswords(form);
            return "register";
        }

        if (!accounts.register(form)) {
            bindingResult.rejectValue("email", "email.exists", "Email already registered.");
            clearPasswords(form);
            return "register";
        }

        if (databaseWasEmpty) {
            accounts.findAccountByEmail(form.getEmail())
                    .ifPresent(account -> demoTicketSeeder.seedForFirstAccount(account.id(), true));
        }

        redirectAttributes.addFlashAttribute("successMessage", "Account created. You can now log in.");
        return "redirect:/login";
    }

    private static void clearPasswords(RegistrationForm form) {
        form.setPassword("");
        form.setConfirmPassword("");
    }
}
