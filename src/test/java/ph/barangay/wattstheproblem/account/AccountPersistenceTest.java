package ph.barangay.wattstheproblem.account;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import ph.barangay.wattstheproblem.dashboard.DashboardDataProvider;
import ph.barangay.wattstheproblem.electrician.ElectricianRepository;
import ph.barangay.wattstheproblem.inventory.InventoryItemRepository;
import ph.barangay.wattstheproblem.referral.FollowUpRepository;
import ph.barangay.wattstheproblem.referral.ReferralRepository;
import ph.barangay.wattstheproblem.ticket.DemoTicketSeeder;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketType;
import ph.barangay.wattstheproblem.web.RegistrationForm;

import java.time.YearMonth;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class AccountPersistenceTest {

    private static final String PASSWORD = "BarangayPass123";

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private ElectricianRepository electricianRepository;

    @Autowired
    private ReferralRepository referralRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private AccountService accountService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DashboardDataProvider dashboardDataProvider;

    @BeforeEach
    void clearDatabase() {
        followUpRepository.deleteAll();
        referralRepository.deleteAll();
        ticketRepository.deleteAll();
        inventoryItemRepository.deleteAll();
        electricianRepository.deleteAll();
        accountRepository.deleteAll();
    }

    @Test
    void accountsAreStoredWithBcryptAndEmailLookupIsCaseInsensitive() {
        String email = uniqueEmail();
        assertTrue(accountService.register(registrationForm(email)));

        Account stored = accountRepository.findByEmail(email).orElseThrow();
        assertTrue(stored.getPasswordHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches(PASSWORD, stored.getPasswordHash()));
        assertEquals(stored.getId(), accountService.authenticateAccount(email.toUpperCase(), PASSWORD)
                .orElseThrow().id());
    }

    @Test
    void duplicateEmailKeepsTheExistingRegistrationFailureBehavior() {
        String email = uniqueEmail();
        assertTrue(accountService.register(registrationForm(email)));

        assertFalse(accountService.register(registrationForm(email.toUpperCase())));
        assertEquals(1, accountRepository.count());
    }

    @Test
    void ticketSearchAcceptsNullOptionalFilters() {
        String email = uniqueEmail();
        assertTrue(accountService.register(registrationForm(email)));
        Long accountId = accountService.authenticateAccount(email, PASSWORD).orElseThrow().id();

        DemoTicketSeeder seeder = new DemoTicketSeeder(true, accountRepository, ticketRepository,
                inventoryItemRepository, electricianRepository, referralRepository);
        seeder.seedForFirstAccount(accountId, true);

        assertFalse(ticketRepository.searchOwnedByType(accountId, TicketType.STREETLIGHT,
                null, null, null, null).isEmpty());
    }

    @Test
    void demoTicketsAreSeededOnceForTheFirstAccountOnly() {
        DemoTicketSeeder seeder = new DemoTicketSeeder(true, accountRepository, ticketRepository,
                inventoryItemRepository, electricianRepository, referralRepository);
        assertTrue(seeder.databaseIsEmpty());
        String firstEmail = uniqueEmail();
        assertTrue(accountService.register(registrationForm(firstEmail)));
        Long firstAccountId = accountService.authenticateAccount(firstEmail, PASSWORD).orElseThrow().id();

        seeder.seedForFirstAccount(firstAccountId, true);
        var currentMonthData = dashboardDataProvider.getDashboardData(YearMonth.now(), firstAccountId);
        assertEquals(35, currentMonthData.totalTickets());
        assertEquals(12, currentMonthData.openCount());
        assertEquals(8, currentMonthData.referredCount());
        assertEquals(6, currentMonthData.inProgressCount());
        assertEquals(9, currentMonthData.resolvedCount());
        assertEquals(57, ticketRepository.count());
        assertEquals(6, inventoryItemRepository.count());
        assertEquals(2, electricianRepository.count());
        assertTrue(inventoryItemRepository.findAll().stream()
                .anyMatch(item -> item.getSku().equals("ELC-027"))
                && inventoryItemRepository.findAll().stream()
                .anyMatch(item -> item.getSku().equals("ELC-040")));
        assertTrue(ticketRepository.findAll().stream()
                .filter(ticket -> ticket.getType().name().equals("HAZARD") && ticket.getPriority() == TicketPriority.URGENT)
                .count() >= 3);
        assertTrue(ticketRepository.findAll().stream()
                .filter(ticket -> ticket.getType() == TicketType.STREETLIGHT)
                .count() >= 10);
        assertTrue(ticketRepository.findAll().stream()
                .filter(ticket -> ticket.getType() == TicketType.HAZARD)
                .count() >= 6);
        assertTrue(referralRepository.count() >= 3);
        assertTrue(referralRepository.findAllByOwner_IdOrderByReferredAtDescIdDesc(firstAccountId).stream()
                .allMatch(referral -> referral.getTicket().getType() == TicketType.HAZARD));

        String secondEmail = uniqueEmail();
        assertTrue(accountService.register(registrationForm(secondEmail)));
        Long secondAccountId = accountService.authenticateAccount(secondEmail, PASSWORD).orElseThrow().id();
        seeder.seedForFirstAccount(secondAccountId, false);

        assertEquals(57, ticketRepository.count());
        assertEquals(0, dashboardDataProvider.getDashboardData(YearMonth.now(), secondAccountId).totalTickets());
    }

    private RegistrationForm registrationForm(String email) {
        RegistrationForm form = new RegistrationForm();
        form.setBarangayName("Barangay Mabini");
        form.setCity("Makati");
        form.setProvince("Metro Manila");
        form.setContactName("Maya Santos");
        form.setPosition("Barangay Captain");
        form.setEmail(email);
        form.setMobile("09171234567");
        form.setPassword(PASSWORD);
        return form;
    }

    private String uniqueEmail() {
        return "staff-" + UUID.randomUUID() + "@barangay.gov.ph";
    }
}