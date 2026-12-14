package ph.barangay.wattstheproblem.web;

import ph.barangay.wattstheproblem.account.Account;
import ph.barangay.wattstheproblem.account.AccountRepository;
import ph.barangay.wattstheproblem.account.AccountService;
import ph.barangay.wattstheproblem.dashboard.DashboardAttentionProvider;
import ph.barangay.wattstheproblem.dashboard.DashboardDataProvider;
import ph.barangay.wattstheproblem.electrician.Electrician;
import ph.barangay.wattstheproblem.electrician.ElectricianRepository;
import ph.barangay.wattstheproblem.inventory.InventoryItem;
import ph.barangay.wattstheproblem.inventory.InventoryItemRepository;
import ph.barangay.wattstheproblem.referral.FollowUp;
import ph.barangay.wattstheproblem.referral.FollowUpRepository;
import ph.barangay.wattstheproblem.referral.Referral;
import ph.barangay.wattstheproblem.referral.ReferralRepository;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketForm;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketSchemaMigration;
import ph.barangay.wattstheproblem.ticket.TicketService;
import ph.barangay.wattstheproblem.ticket.TicketStatus;
import ph.barangay.wattstheproblem.ticket.TicketType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardFlowTest {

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
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private ElectricianRepository electricianRepository;

    @Autowired
    private ReferralRepository referralRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private TicketService ticketService;

    @Autowired
    private DashboardDataProvider dashboardDataProvider;

    @Autowired
    private DashboardAttentionProvider dashboardAttentionProvider;

    @Autowired
    private TicketSchemaMigration ticketSchemaMigration;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String email;
    private Long accountId;

    @BeforeEach
    void registerAccount() {
        followUpRepository.deleteAll();
        referralRepository.deleteAll();
        ticketRepository.deleteAll();
        inventoryItemRepository.deleteAll();
        electricianRepository.deleteAll();
        accountRepository.deleteAll();
        email = "staff-" + UUID.randomUUID() + "@barangay.gov.ph";
        RegistrationForm form = new RegistrationForm();
        form.setBarangayName("Barangay Mabini");
        form.setCity("Makati");
        form.setProvince("Metro Manila");
        form.setContactName("Maya Santos");
        form.setPosition("Barangay Captain");
        form.setEmail(email);
        form.setMobile("09171234567");
        form.setPassword(PASSWORD);
        assertTrue(accounts.register(form));
        accountId = accounts.authenticateAccount(email, PASSWORD).orElseThrow().id();
    }

    @Test
    void workspaceRoutesRedirectAnonymousUsersToLogin() throws Exception {
        for (String path : List.of("/dashboard", "/tickets", "/hazards", "/referrals", "/inventory", "/reports", "/settings")) {
            mockMvc.perform(get(path))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    void successfulLoginOpensDashboardAndAllWorkspacePages() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .param("email", email)
                        .param("password", PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Maya Santos")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("OPERATIONS OVERVIEW")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Search tickets, locations, or parts...")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("id=\"new-ticket-dialog\""))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Urgent Attention")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No urgent items")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Low Stock")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("All stock levels are healthy")));

        mockMvc.perform(get("/tickets").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Streetlight Tickets")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Repair tickets")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"new-ticket-dialog\"")));

        mockMvc.perform(get("/hazards").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hazard Reports")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Reported hazards")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("New Hazard Report")));

        mockMvc.perform(get("/referrals").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BATELEC Referrals")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Referral queue")));

        mockMvc.perform(get("/reports").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PERFORMANCE &amp; RECORDS")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Ticket activity"))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Monthly summary")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Tickets logged (this month)")));

        mockMvc.perform(get("/inventory").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SPARE PARTS")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Spare parts")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Tracked parts")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No parts found")));
    }

    @Test
    void streetlightListFiltersAndShowsAllOwnersStreetlightTickets() throws Exception {
        MockHttpSession session = login();
        for (int index = 1; index <= 10; index++) {
            TicketForm form = ticketForm(TicketType.STREETLIGHT, "Lamp issue " + index,
                    index % 2 == 0 ? "Purok 2" : "Purok 1", "Description " + index, false);
            if (index == 1) {
                form.setPriority(TicketPriority.URGENT);
            }
            Ticket ticket = ticketService.create(accountId, form);
            if (index == 1) {
                ticketService.updateStatus(ticket.getId(), accountId, TicketStatus.IN_PROGRESS);
            }
        }
        ticketService.create(accountId,
                ticketForm(TicketType.HAZARD, "Hazard item", "Purok 1", "Do not list", true));

        MvcResult listResult = mockMvc.perform(get("/tickets").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Lamp issue 10")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Lamp issue 2")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Hazard item"))))
                .andReturn();
        String renderedList = listResult.getResponse().getContentAsString();
        assertEquals(10, renderedList.split("class=\"ticket-table__issue\"", -1).length - 1);
        assertTrue(renderedList.indexOf("Lamp issue 10") < renderedList.indexOf("Lamp issue 9"));
        assertTrue(renderedList.contains("Showing 1-10 of 10 tickets"));
        assertTrue(renderedList.contains("ticket-pagination"));
        assertTrue(renderedList.contains("Active"));
        assertTrue(renderedList.contains("Resolved"));
        assertTrue(renderedList.contains("All"));

        mockMvc.perform(get("/tickets").session(session).param("q", "lamp issue 1")
                        .param("status", "IN_PROGRESS").param("priority", "URGENT").param("purok", "Purok 1"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Lamp issue 1")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Lamp issue 10"))));
    }

    @Test
    void ticketFiltersRenderSelectedLabelsAndRetainQueryParameters() throws Exception {
        Ticket ticket = ticketService.create(accountId,
                ticketForm(TicketType.STREETLIGHT, "Lamp issue", "Purok 7", "Lamp is dark", false));
        ticketService.updateStatus(ticket.getId(), accountId, TicketStatus.IN_PROGRESS);

        mockMvc.perform(get("/tickets").session(login())
                        .param("q", "lamp").param("status", "IN_PROGRESS")
                        .param("priority", "NORMAL").param("purok", "Purok 7"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "id=\"ticket-filter-status-value\" class=\"custom-dropdown__value\">In Progress</span>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "id=\"ticket-filter-priority-value\" class=\"custom-dropdown__value\">Normal</span>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "id=\"ticket-filter-purok-value\" class=\"custom-dropdown__value\">Purok 7</span>")))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*<option[^>]*value=\"IN_PROGRESS\"[^>]*selected=\"selected\">In Progress</option>.*")))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*<option[^>]*value=\"NORMAL\"[^>]*selected=\"selected\">Normal</option>.*")))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*<option[^>]*value=\"Purok 7\"[^>]*selected=\"selected\">Purok 7</option>.*")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("name=\"page\""))))
                .andExpect(content().string(org.hamcrest.Matchers.matchesPattern(
                        "(?s).*<input name=\"q\" type=\"search\"[^>]*value=\"lamp\"[^>]*>.*")));
    }

    @Test
    void emptyStreetlightListShowsItsFriendlyEmptyState() throws Exception {
        mockMvc.perform(get("/tickets").session(login()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No tickets found")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ticket-pagination")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Showing 0-0 of 0 tickets")));
    }

    @Test
    void ticketViewsFilterCurrentMonthAndShowArchivedOnlyInAllView() throws Exception {
        MockHttpSession session = login();
        Ticket active = ticketService.create(accountId,
                ticketForm(TicketType.STREETLIGHT, "Current active", "Purok 1", "Description", false));
        Ticket recentResolved = ticketService.create(accountId,
                ticketForm(TicketType.STREETLIGHT, "Recent resolved", "Purok 1", "Description", false));
        ticketService.updateStatus(recentResolved.getId(), accountId, TicketStatus.RESOLVED);

        Account owner = accountRepository.findById(accountId).orElseThrow();
        Instant now = Instant.now();
        Ticket archived = new Ticket("SL-2020-9001", TicketType.STREETLIGHT, "Archived resolved",
                "Purok 1", "Description", TicketStatus.RESOLVED, TicketPriority.NORMAL, "Purok 1",
                "Maya Santos", null, now.minusSeconds(45L * 24 * 60 * 60),
                now.minusSeconds(31L * 24 * 60 * 60), owner);
        ticketRepository.save(archived);
        Ticket previousMonth = new Ticket("SL-2020-9002", TicketType.STREETLIGHT, "Previous month active",
                "Purok 1", "Description", TicketStatus.OPEN, TicketPriority.NORMAL, "Purok 1",
                "Maya Santos", null, YearMonth.now().minusMonths(1).atEndOfMonth().atTime(12, 0)
                .atZone(java.time.ZoneId.systemDefault()).toInstant(), null, owner);
        ticketRepository.save(previousMonth);

        mockMvc.perform(get("/tickets").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Current active")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Recent resolved"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Previous month active"))));

        mockMvc.perform(get("/tickets").session(session).param("view", "resolved"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Recent resolved")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Archived resolved"))));

        mockMvc.perform(get("/tickets").session(session).param("view", "all").param("month", "all"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Archived resolved")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Archived")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Previous month active")));

        assertEquals(TicketStatus.RESOLVED, ticketRepository.findById(archived.getId()).orElseThrow().getStatus());
        assertEquals(TicketStatus.OPEN, ticketRepository.findById(active.getId()).orElseThrow().getStatus());
    }

    @Test
    void ticketPaginationAndSortingPreserveAllSelectedFilters() throws Exception {
        for (int index = 1; index <= 12; index++) {
            ticketService.create(accountId,
                    ticketForm(TicketType.STREETLIGHT, "Pagination item " + index, "Purok 7", "Description", false));
        }

        mockMvc.perform(get("/tickets").session(login()).param("q", "pagination")
                        .param("status", "OPEN").param("priority", "NORMAL").param("purok", "Purok 7")
                        .param("month", YearMonth.now().toString()).param("page", "2")
                        .param("sort", "priority").param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Showing 11-12 of 12 tickets")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Pagination item 2")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Pagination item 1")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("q=pagination&amp;status=OPEN&amp;priority=NORMAL&amp;purok=Purok%207&amp;month=")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("direction=desc")));
    }

    @Test
    void ticketDetailsAreOwnerScopedAndStatusAndEditActionsPersist() throws Exception {
        Ticket ticket = ticketService.create(accountId,
                ticketForm(TicketType.STREETLIGHT, "Broken lamp", "Purok 4", "Lamp is dark", false));
        Account owner = accountRepository.findById(accountId).orElseThrow();
        electricianRepository.save(new Electrician("Ramon Cruz", owner));
        MockHttpSession session = login();

        mockMvc.perform(get("/tickets/" + ticket.getId()).session(session)
                        .param("q", "lamp out").param("status", "OPEN").param("priority", "NORMAL")
                        .param("purok", "Purok 4").param("view", "all")
                        .param("month", YearMonth.now().toString()).param("page", "2")
                        .param("sort", "priority").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("TICKET DETAIL")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ticket summary")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Back to tickets")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-ticket-delete-open")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("This cannot be undone.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("q=lamp%20out")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("view=all")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("page=2")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("sort=priority")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Reported by")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Activity timeline"))));

        RegistrationForm otherAccount = registrationForm("other-" + UUID.randomUUID() + "@barangay.gov.ph");
        assertTrue(accounts.register(otherAccount));
        MockHttpSession otherSession = (MockHttpSession) mockMvc.perform(post("/login")
                        .param("email", otherAccount.getEmail()).param("password", PASSWORD))
                .andReturn().getRequest().getSession(false);
        mockMvc.perform(get("/tickets/" + ticket.getId()).session(otherSession))
                .andExpect(status().isNotFound());

        MvcResult editResult = mockMvc.perform(post("/tickets/" + ticket.getId() + "/edit").session(session)
                        .param("title", "Lamp repaired request")
                        .param("purok", "Purok 5")
                        .param("exactLocation", "Mabini Street")
                        .param("description", "Replace the lamp")
                        .param("priority", "HIGH")
                        .param("assignedElectrician", "Ramon Cruz")
                        .param("returnQ", "lamp out").param("returnStatus", "OPEN")
                        .param("returnPriority", "NORMAL").param("returnPurok", "Purok 4")
                        .param("returnView", "all").param("returnMonth", YearMonth.now().toString())
                        .param("returnPage", "2").param("returnSort", "priority")
                        .param("returnDirection", "desc"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String editRedirect = editResult.getResponse().getRedirectedUrl();
        assertNotNull(editRedirect);
        assertTrue(editRedirect.contains("q=lamp"));
        assertTrue(editRedirect.contains("status=OPEN"));
        assertTrue(editRedirect.contains("priority=NORMAL"));
        assertTrue(editRedirect.contains("purok=Purok"));
        assertTrue(editRedirect.contains("view=all"));
        assertTrue(editRedirect.contains("month=" + YearMonth.now()));
        assertTrue(editRedirect.contains("page=2"));
        assertTrue(editRedirect.contains("sort=priority"));
        assertTrue(editRedirect.contains("direction=desc"));
        mockMvc.perform(get("/tickets/" + ticket.getId()).session(session)
                        .param("q", "lamp out").param("status", "OPEN").param("priority", "NORMAL")
                        .param("purok", "Purok 4").param("view", "all")
                        .param("month", YearMonth.now().toString()).param("page", "2")
                        .param("sort", "priority").param("direction", "desc")
                        .flashAttrs(editResult.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ticket updated successfully.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Back to tickets")));
        Ticket edited = ticketRepository.findById(ticket.getId()).orElseThrow();
        assertEquals("Lamp repaired request", edited.getTitle());
        assertEquals("Mabini Street", edited.getExactLocation());
        assertEquals(TicketPriority.HIGH, edited.getPriority());
        assertEquals("Ramon Cruz", edited.getAssignedElectrician());

        MvcResult statusResult = mockMvc.perform(post("/tickets/" + ticket.getId() + "/status").session(session)
                        .param("status", "RESOLVED")
                        .param("returnQ", "lamp out").param("returnStatus", "OPEN")
                        .param("returnPriority", "NORMAL").param("returnPurok", "Purok 4")
                        .param("returnView", "all").param("returnMonth", YearMonth.now().toString())
                        .param("returnPage", "2").param("returnSort", "priority")
                        .param("returnDirection", "desc"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        assertTrue(statusResult.getResponse().getRedirectedUrl().contains("page=2"));
        mockMvc.perform(get("/tickets/" + ticket.getId()).session(session)
                        .param("q", "lamp out").param("status", "OPEN").param("priority", "NORMAL")
                        .param("purok", "Purok 4").param("view", "all")
                        .param("month", YearMonth.now().toString()).param("page", "2")
                        .param("sort", "priority").param("direction", "desc")
                        .flashAttrs(statusResult.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ticket status updated.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Back to tickets")));
        Ticket resolved = ticketRepository.findById(ticket.getId()).orElseThrow();
        assertEquals(TicketStatus.RESOLVED, resolved.getStatus());
        assertNotNull(resolved.getResolvedAt());
        assertEquals(1, dashboardDataProvider.getDashboardData(YearMonth.now(), accountId).resolvedCount());
    }

    @Test
    void deletingStreetlightTicketRemovesRelatedReferralRecords() throws Exception {
        Ticket ticket = ticketService.create(accountId,
                ticketForm(TicketType.STREETLIGHT, "Lamp to delete", "Purok 4", "Lamp is dark", false));
        Account owner = accountRepository.findById(accountId).orElseThrow();
        Referral referral = referralRepository.saveAndFlush(
                new Referral("BT-2026-0001", ticket, owner, Instant.now()));
        followUpRepository.saveAndFlush(new FollowUp(referral, "Follow-up note", Instant.now()));
        MockHttpSession session = login();

        MvcResult deleteResult = mockMvc.perform(post("/tickets/{ticketId}/delete", ticket.getId()).session(session)
                        .param("returnQ", "lamp out")
                        .param("returnStatus", "OPEN")
                        .param("returnPriority", "NORMAL")
                        .param("returnPurok", "Purok 4")
                        .param("returnView", "all").param("returnMonth", YearMonth.now().toString())
                        .param("returnPage", "2").param("returnSort", "priority")
                        .param("returnDirection", "desc"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String redirect = deleteResult.getResponse().getRedirectedUrl();
        assertNotNull(redirect);
        assertTrue(redirect.startsWith("/tickets?q=lamp%20out"));
        assertTrue(redirect.contains("status=OPEN"));
        assertTrue(redirect.contains("priority=NORMAL"));
        assertTrue(redirect.contains("purok=Purok%204"));
        assertTrue(redirect.contains("view=all"));
        assertTrue(redirect.contains("page=2"));
        assertEquals("Ticket deleted.", deleteResult.getFlashMap().get("successMessage"));
        assertFalse(ticketRepository.existsById(ticket.getId()));
        assertEquals(0, referralRepository.count());
        assertEquals(0, followUpRepository.count());

        mockMvc.perform(get("/tickets").session(session).flashAttrs(deleteResult.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ticket deleted.")));
    }

    @Test
    void deletingMissingTicketRedirectsToListWithErrorMessage() throws Exception {
        MockHttpSession session = login();
        MvcResult deleteResult = mockMvc.perform(post("/tickets/999999/delete").session(session)
                        .param("returnQ", "lamp"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tickets?q=lamp"))
                .andReturn();

        assertEquals("Ticket was not found or has already been deleted.",
                deleteResult.getFlashMap().get("errorMessage"));
        mockMvc.perform(get("/tickets").session(session).flashAttrs(deleteResult.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Ticket was not found or has already been deleted.")));
    }

    @Test
    void addingElectricianStoresContactAndMakesThemAvailableForAssignment() throws Exception {
        Ticket ticket = ticketService.create(accountId,
                ticketForm(TicketType.STREETLIGHT, "Broken lamp", "Purok 4", "Lamp is dark", false));
        MockHttpSession session = login();

        mockMvc.perform(post("/tickets/" + ticket.getId() + "/electricians").session(session)
                        .param("name", "")
                        .param("contactNumber", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter an electrician name.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a contact number.")));

        mockMvc.perform(post("/tickets/" + ticket.getId() + "/electricians").session(session)
                        .param("name", "Ramon Cruz")
                        .param("contactNumber", "09171234567"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tickets/" + ticket.getId()));

        Electrician electrician = electricianRepository.findAllByOwner_IdOrderByNameAsc(accountId).get(0);
        assertEquals("Ramon Cruz", electrician.getName());
        assertEquals("09171234567", jdbcTemplate.queryForObject(
                "SELECT contact_number FROM electricians WHERE id = ?", String.class, electrician.getId()));
        assertEquals(accountId, electrician.getOwner().getId());

        mockMvc.perform(get("/tickets/" + ticket.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ramon Cruz")));
    }

    @Test
    void dashboardMonthSelectionUpdatesTheDisplayedPeriodAndSummary() throws Exception {
        YearMonth selectedMonth = YearMonth.now();
        ticketService.create(accountId, ticketForm(TicketType.STREETLIGHT, "Light out", "Purok 2", "No light", false));
        ticketService.create(accountId, ticketForm(TicketType.HAZARD, "Exposed wire", "Purok 4", "Wire down", true));
        assertTrue(ticketRepository.findAll().stream().anyMatch(ticket -> ticket.getTicketNo().matches("SL-\\d{4}-\\d{4}")));
        assertTrue(ticketRepository.findAll().stream().anyMatch(ticket -> ticket.getTicketNo().matches("HZ-\\d{4}-\\d{4}")));
        String monthLabel = selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .param("email", email)
                        .param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        mockMvc.perform(get("/dashboard").param("month", selectedMonth.toString()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(monthLabel)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Urgent Attention")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Ticket activity"))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Status breakdown")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("With BATELEC")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-status-counts=\"2,0,0,0\"")));
    }

    @Test
    void ticketSubmissionPersistsAnOwnedOpenTicketAndRefreshesDashboard() throws Exception {
        YearMonth selectedMonth = YearMonth.now();
        MockHttpSession session = login();

        MvcResult createResult = mockMvc.perform(post("/dashboard/tickets").session(session)
                        .param("type", "STREETLIGHT")
                        .param("title", "Streetlight out")
                        .param("purok", "Purok 5")
                        .param("description", "Lamp is not working")
                        .param("urgent", "true")
                        .param("month", selectedMonth.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard?month=" + selectedMonth))
                .andReturn();

        var savedTicket = ticketRepository.findAll().get(0);
        assertTrue(savedTicket.getTicketNo().matches("SL-\\d{4}-\\d{4}"));
        assertEquals("OPEN", savedTicket.getStatus().name());
        assertTrue(savedTicket.isUrgent());
        assertEquals(TicketPriority.URGENT, savedTicket.getPriority());
        assertEquals("Purok 5", savedTicket.getExactLocation());
        assertEquals("Maya Santos", savedTicket.getReportedBy());
        assertEquals(accountId, savedTicket.getOwner().getId());
        assertEquals("Ticket " + savedTicket.getTicketNo() + " created",
                createResult.getFlashMap().get("successMessage"));
        mockMvc.perform(get("/dashboard").session(session).param("month", selectedMonth.toString())
                        .flashAttrs(createResult.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Ticket " + savedTicket.getTicketNo() + " created")));
    }

    @Test
    void ticketCreatedFromListReturnsToListWithSuccessAndNewestTicketVisible() throws Exception {
        MockHttpSession session = login();
        ticketService.create(accountId,
                ticketForm(TicketType.STREETLIGHT, "Older streetlight issue", "Purok 2", "Older description", false));

        MvcResult createResult = mockMvc.perform(post("/tickets/create").session(session)
                        .param("type", "STREETLIGHT")
                        .param("title", "Newest streetlight issue")
                        .param("purok", "Purok 5")
                        .param("description", "A new streetlight report"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tickets"))
                .andReturn();

        Ticket created = ticketRepository.findAll().stream()
                .filter(ticket -> ticket.getTitle().equals("Newest streetlight issue"))
                .findFirst().orElseThrow();
        assertEquals("Ticket " + created.getTicketNo() + " created",
                createResult.getFlashMap().get("successMessage"));

        String listPage = mockMvc.perform(get("/tickets").session(session)
                        .flashAttrs(createResult.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Ticket " + created.getTicketNo() + " created")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Newest streetlight issue")))
                .andReturn().getResponse().getContentAsString();
        assertTrue(listPage.indexOf("Newest streetlight issue") < listPage.indexOf("Older streetlight issue"));
    }

    @Test
    void ticketSubmissionStoresSelectedPriorityAndExactLocation() throws Exception {
        mockMvc.perform(post("/dashboard/tickets").session(login())
                        .param("type", "HAZARD")
                        .param("title", "Damaged service wire")
                        .param("purok", "Purok 1")
                        .param("exactLocation", "Sampaguita Street near the school")
                        .param("priority", "HIGH")
                        .param("description", "Wire is hanging low"))
                .andExpect(status().is3xxRedirection());

        Ticket savedTicket = ticketRepository.findAll().get(0);
        assertEquals(TicketPriority.HIGH, savedTicket.getPriority());
        assertFalse(savedTicket.isUrgent());
        assertEquals("Sampaguita Street near the school", savedTicket.getExactLocation());
    }

    @Test
    void legacyTicketRowsKeepTheirDataAndBackfillNewFields() {
        Ticket ticket = ticketService.create(accountId,
                ticketForm(TicketType.HAZARD, "Old urgent ticket", "Purok 4", "Existing description", false));
        jdbcTemplate.update("UPDATE tickets SET urgent = TRUE, priority = 'NORMAL', exact_location = '', " +
                "reported_by = '' WHERE id = ?", ticket.getId());

        ticketSchemaMigration.run(new DefaultApplicationArguments(new String[0]));

        Ticket migrated = ticketRepository.findById(ticket.getId()).orElseThrow();
        assertEquals("Old urgent ticket", migrated.getTitle());
        assertEquals(TicketPriority.URGENT, migrated.getPriority());
        assertTrue(migrated.isUrgent());
        assertEquals("Purok 4", migrated.getExactLocation());
        assertEquals("Maya Santos", migrated.getReportedBy());
    }

    @Test
    void dashboardLimitsUrgentAndLowStockItemsToTheOwnerAndShowsLowestFirst() throws Exception {
        Account owner = accountRepository.findById(accountId).orElseThrow();
        for (int index = 1; index <= 6; index++) {
            TicketForm form = ticketForm(TicketType.HAZARD, "Urgent " + index, "Purok 1", "Description", false);
            form.setPriority(TicketPriority.URGENT);
            ticketService.create(accountId, form);
        }
        ticketRepository.saveAndFlush(new Ticket("HZ-2099-0001", TicketType.HAZARD, "Resolved urgent",
                "Purok 1", "Already resolved", TicketStatus.RESOLVED, TicketPriority.URGENT,
                "Purok 1", "Maya Santos", null, Instant.now().plusSeconds(1), Instant.now(), owner));

        RegistrationForm otherAccount = registrationForm("other-" + UUID.randomUUID() + "@barangay.gov.ph");
        assertTrue(accounts.register(otherAccount));
        Long otherAccountId = accounts.authenticateAccount(otherAccount.getEmail(), PASSWORD).orElseThrow().id();
        TicketForm otherTicket = ticketForm(TicketType.HAZARD, "Other barangay urgent", "Purok 2", "Description", true);
        ticketService.create(otherAccountId, otherTicket);

        inventoryItemRepository.saveAll(List.of(
                new InventoryItem("Out item", "TEST-000", "Controls", 0, 5, owner),
                new InventoryItem("Two left", "TEST-002", "Controls", 2, 5, owner),
                new InventoryItem("Three left", "TEST-003", "Controls", 3, 5, owner),
                new InventoryItem("At reorder", "TEST-005", "Lighting", 5, 5, owner),
                new InventoryItem("Ten left", "TEST-010", "Hardware", 10, 10, owner),
                new InventoryItem("Healthy", "TEST-011", "Lighting", 11, 10, owner),
                new InventoryItem("Other barangay", "OTHER-000", "Controls", 0, 5,
                        accountRepository.findById(otherAccountId).orElseThrow())
        ));

        var urgentTickets = dashboardAttentionProvider.getUrgentTickets(accountId);
        var lowStockItems = dashboardAttentionProvider.getLowStockItems(accountId);

        assertEquals(5, urgentTickets.size());
        assertEquals("Urgent 6", urgentTickets.get(0).getTitle());
        assertTrue(urgentTickets.stream().noneMatch(ticket -> ticket.getStatus() == TicketStatus.RESOLVED));
        assertEquals(List.of(0, 2, 3, 5, 10), lowStockItems.stream()
                .map(item -> item.quantity()).toList());
        assertEquals(5, lowStockItems.size());
        assertEquals(0, lowStockItems.get(0).progressPercent());
        assertEquals(100, lowStockItems.get(4).progressPercent());

        mockMvc.perform(get("/dashboard").session(login()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Urgent 6")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Out item")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("View hazards")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("View inventory")));
    }

    @Test
    void ticketListFormShowsInlineErrorsAndReopensWhenRequiredFieldsAreMissing() throws Exception {
        mockMvc.perform(post("/tickets/create").session(login()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-open=\"true\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Choose a ticket type.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a ticket title.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a purok or location.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Describe the issue.")));
        assertEquals(0, ticketRepository.count());
    }

    @Test
    void duplicateRegistrationRetainsTheExistingEmailErrorMessage() throws Exception {
        mockMvc.perform(post("/register")
                        .param("barangayName", "Barangay Mabini")
                        .param("city", "Makati")
                        .param("province", "Metro Manila")
                        .param("contactName", "Maya Santos")
                        .param("position", "Barangay Captain")
                        .param("email", email.toUpperCase())
                        .param("mobile", "09171234567")
                        .param("password", PASSWORD)
                        .param("confirmPassword", PASSWORD)
                        .param("authorized", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Email already registered.")));
    }

    @Test
    void dashboardDataIsLimitedToTheAuthenticatedAccountAndSelectedMonth() {
        ticketService.create(accountId, ticketForm(TicketType.STREETLIGHT, "Owned ticket", "Purok 1", "Description", false));
        RegistrationForm otherAccount = registrationForm("other-" + UUID.randomUUID() + "@barangay.gov.ph");
        assertTrue(accounts.register(otherAccount));
        Long otherAccountId = accounts.authenticateAccount(otherAccount.getEmail(), PASSWORD).orElseThrow().id();

        var ownerData = dashboardDataProvider.getDashboardData(YearMonth.now(), accountId);
        var otherData = dashboardDataProvider.getDashboardData(YearMonth.now(), otherAccountId);
        var otherMonthData = dashboardDataProvider.getDashboardData(YearMonth.now().minusMonths(1), accountId);

        assertEquals(1, ownerData.totalTickets());
        assertEquals(0, otherData.totalTickets());
        assertEquals(0, otherMonthData.totalTickets());
    }

    @Test
    void logoutInvalidatesWorkspaceSession() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .param("email", email)
                        .param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        mockMvc.perform(post("/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    private MockHttpSession login() throws Exception {
        MvcResult result = mockMvc.perform(post("/login").param("email", email).param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        mockMvc.perform(get("/dashboard").session(session)).andExpect(status().isOk());
        return session;
    }

    private TicketForm ticketForm(TicketType type, String title, String purok, String description, boolean urgent) {
        TicketForm form = new TicketForm();
        form.setType(type);
        form.setTitle(title);
        form.setPurok(purok);
        form.setDescription(description);
        form.setUrgent(urgent);
        return form;
    }

    private RegistrationForm registrationForm(String newEmail) {
        RegistrationForm form = new RegistrationForm();
        form.setBarangayName("Barangay Mabini");
        form.setCity("Makati");
        form.setProvince("Metro Manila");
        form.setContactName("Alex Rivera");
        form.setPosition("Barangay Staff");
        form.setEmail(newEmail);
        form.setMobile("09171234567");
        form.setPassword(PASSWORD);
        form.setConfirmPassword(PASSWORD);
        form.setAuthorized(true);
        return form;
    }
}
