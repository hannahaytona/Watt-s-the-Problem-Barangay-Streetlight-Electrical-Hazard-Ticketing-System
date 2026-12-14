package ph.barangay.wattstheproblem.web;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import ph.barangay.wattstheproblem.account.Account;
import ph.barangay.wattstheproblem.account.AccountRepository;
import ph.barangay.wattstheproblem.account.AccountService;
import ph.barangay.wattstheproblem.electrician.ElectricianRepository;
import ph.barangay.wattstheproblem.inventory.InventoryItem;
import ph.barangay.wattstheproblem.inventory.InventoryItemRepository;
import ph.barangay.wattstheproblem.inventory.StockMovement;
import ph.barangay.wattstheproblem.inventory.StockMovementRepository;
import ph.barangay.wattstheproblem.inventory.StockMovementType;
import ph.barangay.wattstheproblem.referral.FollowUpRepository;
import ph.barangay.wattstheproblem.referral.Referral;
import ph.barangay.wattstheproblem.referral.ReferralRepository;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketStatus;
import ph.barangay.wattstheproblem.ticket.TicketType;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ReportFlowTest {

    private static final String PASSWORD = "BarangayPass123";
    private static final YearMonth MAY = YearMonth.of(2026, 5);
    private static final ZoneId ZONE = ZoneId.systemDefault();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountService accounts;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private ReferralRepository referralRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    @Autowired
    private ElectricianRepository electricianRepository;

    private Account owner;
    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        owner = register("staff-" + UUID.randomUUID() + "@barangay.gov.ph", "Maya Santos");
        session = new MockHttpSession();
        session.setAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME, owner.getContactName());
        session.setAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID, owner.getId());
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    @Test
    void reportsSummarizeOnlyTheOwnersMonthlyActivity() throws Exception {
        Ticket streetlightA = ticketRepository.save(ticket("SL-2026-0001", TicketType.STREETLIGHT,
                "Lamp out on Mabini", "Purok 1", TicketStatus.RESOLVED, MAY, 2, 4, owner));
        Ticket streetlightB = ticketRepository.save(ticket("SL-2026-0002", TicketType.STREETLIGHT,
                "Flickering lamp", "Purok 2", TicketStatus.RESOLVED, MAY, 3, 8, owner));
        Ticket hazardC = ticketRepository.save(ticket("HZ-2026-0001", TicketType.HAZARD,
                "Low-hanging wire", "Purok 1", TicketStatus.OPEN, MAY, 6, 0, owner, TicketPriority.URGENT));
        Ticket hazardD = ticketRepository.save(ticket("HZ-2026-0002", TicketType.HAZARD,
                "Exposed wiring", "Purok 3", TicketStatus.REFERRED, MAY, 9, 0, owner));
        ticketRepository.save(ticket("SL-2026-0003", TicketType.STREETLIGHT,
                "Lamp repaired from April", "Purok 4", TicketStatus.RESOLVED, YearMonth.of(2026, 4), 20,
                MAY, 7, owner));
        ticketRepository.save(ticket("SL-2026-0004", TicketType.STREETLIGHT,
                "New lamp request", "Purok 2", TicketStatus.OPEN, MAY, 12, 0, owner));

        referralRepository.save(new Referral("BT-2026-0001", hazardD, owner, at(MAY, 9, 10)));

        Account other = register("other-" + UUID.randomUUID() + "@barangay.gov.ph", "Alex Rivera");
        Ticket foreignHazard = ticketRepository.save(ticket("HZ-2026-0003", TicketType.HAZARD,
                "Foreign hazard", "Purok 9", TicketStatus.REFERRED, MAY, 10, 0, other));
        referralRepository.save(new Referral("BT-2026-0002", foreignHazard, other, at(MAY, 10, 10)));

        InventoryItem item = inventoryItemRepository.save(
                new InventoryItem("LED Bulb 50W", "LGT-050", "Lighting", 10, 5, owner));
        stockMovementRepository.save(new StockMovement(item, StockMovementType.IN, 5, "Delivery",
                at(MAY, 4, 9)));
        stockMovementRepository.save(new StockMovement(item, StockMovementType.OUT, 2, "Repair",
                at(MAY, 7, 9)));
        stockMovementRepository.save(new StockMovement(item, StockMovementType.IN, 3, "Old delivery",
                at(YearMonth.of(2026, 4), 15, 9)));

        String page = mockMvc.perform(get("/reports").session(session).param("month", "2026-05"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PERFORMANCE &amp; RECORDS")))
                .andExpect(content().string(containsString("May 2026")))
                .andExpect(content().string(not(containsString("Ticket activity"))))
                .andExpect(content().string(not(containsString("report-line-chart"))))
                .andExpect(content().string(containsString("Reports by purok")))
                .andExpect(content().string(containsString("Purok 1")))
                .andExpect(content().string(containsString("Purok 2")))
                .andExpect(content().string(containsString("Purok 3")))
                .andExpect(content().string(not(containsString("Purok 9"))))
                .andExpect(content().string(containsString("Monthly summary")))
                .andExpect(content().string(containsString("May 2026</span> overview")))
                .andExpect(content().string(containsString("Tickets logged (this month)")))
                .andExpect(content().string(containsString("Tickets resolved (this month)")))
                .andExpect(content().string(containsString("Resolution rate")))
                .andExpect(content().string(containsString("Still open")))
                .andExpect(content().string(containsString("Urgent tickets")))
                .andExpect(content().string(containsString("Hazards referred to BATELEC")))
                .andExpect(content().string(containsString("Most active purok")))
                .andExpect(content().string(containsString("8.0 days")))
                .andReturn().getResponse().getContentAsString();

        assertTrue(page.contains("class=\"summary-card__value\">5</p>"));
        assertTrue(page.contains("class=\"summary-card__value\">3</p>"));
        assertTrue(page.contains("class=\"summary-card__value\">1</p>"));
        assertTrue(page.contains("class=\"report-summary-row__count\">2</span>"));
        assertEquals(7, page.split("class=\"report-summary-row__count\"", -1).length - 1);
        assertSummaryValue(page, "Tickets logged (this month)", "5");
        assertSummaryValue(page, "Tickets resolved (this month)", "3");
        assertSummaryValue(page, "Resolution rate", "60%");
        assertSummaryValue(page, "Still open", "2");
        assertSummaryValue(page, "Urgent tickets", "1");
        assertSummaryValue(page, "Hazards referred to BATELEC", "1");
        assertSummaryValue(page, "Most active purok", "Purok 1 (2 tickets)");

        mockMvc.perform(get("/reports").session(session).param("month", "2026-04"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("April 2026")))
                .andExpect(content().string(not(containsString("May 2026"))))
                .andExpect(content().string(containsString("Purok 4")))
                .andExpect(content().string(not(containsString("Purok 1"))))
                .andExpect(content().string(not(containsString("Foreign hazard"))));
    }

    @Test
    void reportsShowFriendlyEmptyStatesAndRejectAnonymousUsers() throws Exception {
        mockMvc.perform(get("/reports"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/reports").session(session).param("month", "2027-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("February 2027")))
                .andExpect(content().string(not(containsString("No ticket activity for"))))
                .andExpect(content().string(containsString("No tickets logged for")))
                .andExpect(content().string(containsString("class=\"report-summary-row__count\">0%</span>")))
                .andExpect(content().string(containsString("N/A")))
                .andExpect(content().string(containsString("Tickets logged")))
                .andExpect(content().string(containsString("Monthly summary")));
    }

    private Ticket ticket(String ticketNo, TicketType type, String title, String purok, TicketStatus status,
                          YearMonth createdMonth, int createdDay, int resolvedDay, Account account) {
        return ticket(ticketNo, type, title, purok, status, createdMonth, createdDay, resolvedDay, account,
                TicketPriority.NORMAL);
    }

    private Ticket ticket(String ticketNo, TicketType type, String title, String purok, TicketStatus status,
                          YearMonth createdMonth, int createdDay, int resolvedDay, Account account,
                          TicketPriority priority) {
        Instant createdAt = at(createdMonth, createdDay, 9);
        Instant resolvedAt = resolvedDay == 0 ? null : at(createdMonth, resolvedDay, 9);
        return new Ticket(ticketNo, type, title, purok, "Report fixture", status,
                priority, purok + ", Barangay Mabini", account.getContactName(), null,
                createdAt, resolvedAt, account);
    }

    private Ticket ticket(String ticketNo, TicketType type, String title, String purok, TicketStatus status,
                          YearMonth createdMonth, int createdDay, YearMonth resolvedMonth, int resolvedDay,
                          Account account) {
        return new Ticket(ticketNo, type, title, purok, "Report fixture", status,
                TicketPriority.NORMAL, purok + ", Barangay Mabini", account.getContactName(), null,
                at(createdMonth, createdDay, 9), at(resolvedMonth, resolvedDay, 9), account);
    }

    private Instant at(YearMonth month, int day, int hour) {
        return month.atDay(day).atTime(hour, 0).atZone(ZONE).toInstant();
    }

    private void assertSummaryValue(String page, String label, String value) {
        String row = "(?s).*<span class=\"report-summary-row__label\">" + Pattern.quote(label)
                + "</span>\\s*<span class=\"report-summary-row__count\">" + Pattern.quote(value) + "</span>.*";
        assertTrue(page.matches(row), label + " should show " + value);
    }

    private Account register(String email, String contactName) {
        RegistrationForm form = new RegistrationForm();
        form.setBarangayName("Barangay Mabini");
        form.setCity("Makati");
        form.setProvince("Metro Manila");
        form.setContactName(contactName);
        form.setPosition("Barangay Staff");
        form.setEmail(email);
        form.setMobile("09171234567");
        form.setPassword(PASSWORD);
        form.setConfirmPassword(PASSWORD);
        form.setAuthorized(true);
        assertTrue(accounts.register(form));
        return accountRepository.findByEmail(email).orElseThrow();
    }

    private void cleanDatabase() {
        stockMovementRepository.deleteAll();
        followUpRepository.deleteAll();
        referralRepository.deleteAll();
        ticketRepository.deleteAll();
        inventoryItemRepository.deleteAll();
        electricianRepository.deleteAll();
        accountRepository.deleteAll();
    }
}
