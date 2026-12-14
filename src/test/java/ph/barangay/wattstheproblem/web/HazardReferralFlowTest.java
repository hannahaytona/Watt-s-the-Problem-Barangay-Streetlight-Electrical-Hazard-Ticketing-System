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
import ph.barangay.wattstheproblem.inventory.InventoryItemRepository;
import ph.barangay.wattstheproblem.inventory.StockMovementRepository;
import ph.barangay.wattstheproblem.referral.FollowUp;
import ph.barangay.wattstheproblem.referral.FollowUpRepository;
import ph.barangay.wattstheproblem.referral.Referral;
import ph.barangay.wattstheproblem.referral.ReferralRepository;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketStatus;
import ph.barangay.wattstheproblem.ticket.TicketType;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HazardReferralFlowTest {

    private static final String PASSWORD = "BarangayPass123";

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
        RegistrationForm form = registrationForm("staff-" + UUID.randomUUID() + "@barangay.gov.ph",
                "Maya Santos");
        assertTrue(accounts.register(form));
        owner = accountRepository.findByEmail(form.getEmail()).orElseThrow();
        session = new MockHttpSession();
        session.setAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME, "Maya Santos");
        session.setAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID, owner.getId());
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    @Test
    void hazardListShowsOnlyOwnedHazardsAndAppliesFilters() throws Exception {
        Ticket openHazard = ticketRepository.save(hazard("HZ-2026-0001", "Low-hanging wire", "Purok 1",
                TicketStatus.OPEN, TicketPriority.NORMAL, Instant.now()));
        Ticket urgentHazard = ticketRepository.save(hazard("HZ-2026-0002", "Exposed wiring", "Purok 2",
                TicketStatus.OPEN, TicketPriority.URGENT, Instant.now().minusSeconds(60)));
        ticketRepository.save(hazard("HZ-2026-0003", "Damaged pole", "Purok 3",
                TicketStatus.RESOLVED, TicketPriority.NORMAL, Instant.now().minusSeconds(120)));

        Account other = accountRepository.findByEmail(
                registerOther("other-" + UUID.randomUUID() + "@barangay.gov.ph", "Alex Rivera")).orElseThrow();
        Ticket foreign = hazard("HZ-2026-0004", "Foreign hazard", "Purok 9", TicketStatus.OPEN,
                TicketPriority.URGENT, Instant.now());
        foreign = new Ticket(foreign.getTicketNo(), foreign.getType(), foreign.getTitle(), foreign.getPurok(),
                foreign.getDescription(), foreign.getStatus(), foreign.getPriority(), foreign.getExactLocation(),
                foreign.getReportedBy(), null, foreign.getCreatedAt(), null, other);
        foreign.setHazardType("Damaged pole");
        ticketRepository.save(foreign);

        String page = mockMvc.perform(get("/hazards").session(session).param("view", "all"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hazard Reports")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Reported hazards")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Low-hanging wire")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Exposed wiring")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Damaged pole")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Foreign hazard"))))
                .andReturn().getResponse().getContentAsString();
        assertTrue(page.indexOf("HZ-2026-0001") < page.indexOf("HZ-2026-0002"));

        mockMvc.perform(get("/hazards").session(session).param("severity", "URGENT"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Exposed wiring</td>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Low-hanging wire</td>"))));

        mockMvc.perform(get("/hazards").session(session).param("view", "resolved").param("status", "RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Damaged pole</td>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Exposed wiring</td>"))));

        mockMvc.perform(get("/hazards").session(session).param("q", "purok 2"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Exposed wiring</td>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Low-hanging wire</td>"))));
    }

    @Test
    void hazardListUsesTenRowPaginationAndKeepsViewAndFiltersInLinks() throws Exception {
        for (int index = 1; index <= 12; index++) {
            ticketRepository.save(hazard(String.format("HZ-2026-%04d", index), "Hazard item " + index,
                    "Purok 4", TicketStatus.OPEN, TicketPriority.NORMAL, Instant.now().minusSeconds(index)));
        }

        String firstPage = mockMvc.perform(get("/hazards").session(session).param("q", "hazard")
                        .param("severity", "NORMAL").param("status", "OPEN").param("purok", "Purok 4"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Showing 1-10 of 12 hazards")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("page=2")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("view=active")))
                .andReturn().getResponse().getContentAsString();
        assertEquals(10, firstPage.split("class=\"ticket-table__issue\"", -1).length - 1);

        mockMvc.perform(get("/hazards").session(session).param("q", "hazard")
                        .param("severity", "NORMAL").param("status", "OPEN").param("purok", "Purok 4")
                        .param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Showing 11-12 of 12 hazards")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hazard item 11")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hazard item 12")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Active")));
    }

    @Test
    void saveOnlyCreatesReportedHazardWithoutReferral() throws Exception {
        mockMvc.perform(post("/hazards").session(session)
                        .param("title", "Loose wire over the footpath")
                        .param("purok", "Purok 4")
                        .param("hazardType", "Low-hanging wire")
                        .param("exactLocation", "Mabini Street near the school")
                        .param("description", "The wire hangs low enough to touch.")
                        .param("reportedBy", "Maya Santos")
                        .param("action", "save"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/hazards"))
                .andExpect(flash().attributeExists("successMessage"));

        Ticket hazard = ticketRepository.findAll().get(0);
        assertEquals(TicketType.HAZARD, hazard.getType());
        assertEquals(TicketStatus.OPEN, hazard.getStatus());
        assertEquals(TicketPriority.NORMAL, hazard.getPriority());
        assertEquals("Low-hanging wire", hazard.getHazardType());
        assertEquals("Mabini Street near the school", hazard.getExactLocation());
        assertEquals("Maya Santos", hazard.getReportedBy());
        assertTrue(hazard.getTicketNo().startsWith("HZ-"));
        assertEquals(0, referralRepository.count());
    }

    @Test
    void immediateDangerSetsUrgentAndReferCreatesReferral() throws Exception {
        mockMvc.perform(post("/hazards").session(session)
                        .param("title", "Sparking service drop")
                        .param("purok", "Purok 5")
                        .param("hazardType", "Exposed wiring")
                        .param("exactLocation", "Corner of Rizal and Luna")
                        .param("description", "Sparks are visible when it rains.")
                        .param("reportedBy", "Maya Santos")
                        .param("immediateDanger", "true")
                        .param("action", "refer"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/hazards"))
                .andExpect(flash().attributeExists("successMessage"));

        Ticket hazard = ticketRepository.findAll().get(0);
        assertEquals(TicketStatus.REFERRED, hazard.getStatus());
        assertEquals(TicketPriority.URGENT, hazard.getPriority());
        assertTrue(hazard.isUrgent());

        List<Referral> referrals = referralRepository.findAll();
        assertEquals(1, referrals.size());
        Referral referral = referrals.get(0);
        assertEquals(hazard.getId(), referral.getTicket().getId());
        assertEquals(owner.getId(), referral.getOwner().getId());
        assertTrue(referral.getReferralNo().startsWith("BT-"));

        mockMvc.perform(get("/referrals").session(session).param("id", referral.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sparking service drop")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(hazard.getTicketNo())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Follow-up due")));
    }

    @Test
    void referAndResolveFromHazardDetailUpdatesLinkedReferral() throws Exception {
        Ticket hazard = ticketRepository.save(hazard("HZ-2026-0007", "Damaged junction box", "Purok 6",
                TicketStatus.OPEN, TicketPriority.NORMAL, Instant.now()));

        mockMvc.perform(post("/hazards/" + hazard.getId() + "/refer").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/hazards/" + hazard.getId()));

        Ticket referred = ticketRepository.findById(hazard.getId()).orElseThrow();
        assertEquals(TicketStatus.REFERRED, referred.getStatus());
        Referral referral = referralRepository.findByTicket_IdAndOwner_Id(hazard.getId(), owner.getId())
                .orElseThrow();

        mockMvc.perform(get("/hazards/" + hazard.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Damaged junction box")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(referral.getReferralNo())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Mark resolved")));

        mockMvc.perform(post("/hazards/" + hazard.getId() + "/resolve").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/hazards/" + hazard.getId()));

        assertEquals(TicketStatus.RESOLVED,
                ticketRepository.findById(hazard.getId()).orElseThrow().getStatus());
        assertTrue(referralRepository.findById(referral.getId()).orElseThrow().isResolved());
    }

    @Test
    void overdueReferralRecordsFollowUpAndResolveClosesHazard() throws Exception {
        Ticket hazard = ticketRepository.save(hazard("HZ-2026-0008", "Loose service line", "Purok 7",
                TicketStatus.REFERRED, TicketPriority.URGENT, Instant.now().minus(3, ChronoUnit.DAYS)));
        Referral referral = referralRepository.save(new Referral("BT-2026-0001", hazard, owner,
                Instant.now().minus(3, ChronoUnit.DAYS)));

        mockMvc.perform(get("/referrals").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Referral queue")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Loose service line")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Overdue")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Follow-up overdue")));

        mockMvc.perform(post("/referrals/" + referral.getId() + "/follow-up").session(session)
                        .param("note", "Called BATELEC. Crew scheduled for tomorrow."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/referrals?id=" + referral.getId()))
                .andExpect(flash().attributeExists("successMessage"));

        List<FollowUp> followUps = followUpRepository.findAll();
        assertEquals(1, followUps.size());
        assertEquals("Called BATELEC. Crew scheduled for tomorrow.", followUps.get(0).getNote());

        mockMvc.perform(get("/referrals").session(session).param("id", referral.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Called BATELEC. Crew scheduled for tomorrow.")));

        mockMvc.perform(post("/referrals/" + referral.getId() + "/resolve").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/referrals?id=" + referral.getId()));

        assertTrue(referralRepository.findById(referral.getId()).orElseThrow().isResolved());
        assertEquals(TicketStatus.RESOLVED,
                ticketRepository.findById(hazard.getId()).orElseThrow().getStatus());
    }

    @Test
    void hazardReportRequiresHazardType() throws Exception {
        mockMvc.perform(post("/hazards").session(session)
                        .param("title", "Unknown issue")
                        .param("purok", "Purok 8")
                        .param("description", "Something looks wrong.")
                        .param("reportedBy", "Maya Santos")
                        .param("action", "save"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Choose a hazard type.")));

        assertEquals(0, ticketRepository.count());
        assertFalse(referralRepository.count() > 0);
    }

    private Ticket hazard(String ticketNo, String title, String purok, TicketStatus status,
                          TicketPriority priority, Instant createdAt) {
        Ticket ticket = new Ticket(ticketNo, TicketType.HAZARD, title, purok,
                "Reported electrical hazard.", status, priority, purok, "Maya Santos", null, createdAt, null,
                owner);
        ticket.setHazardType("Low-hanging wire");
        return ticket;
    }

    private String registerOther(String email, String contactName) {
        RegistrationForm form = registrationForm(email, contactName);
        assertTrue(accounts.register(form));
        return email;
    }

    private RegistrationForm registrationForm(String email, String contactName) {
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
        return form;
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
