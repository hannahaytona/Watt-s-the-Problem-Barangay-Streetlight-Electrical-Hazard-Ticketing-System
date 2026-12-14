package ph.barangay.wattstheproblem.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import ph.barangay.wattstheproblem.account.AccountRepository;
import ph.barangay.wattstheproblem.referral.FollowUpRepository;
import ph.barangay.wattstheproblem.referral.ReferralRepository;
import ph.barangay.wattstheproblem.ticket.TicketRepository;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.seed-demo=false")
@AutoConfigureMockMvc
class DashboardEmptyStateTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private ReferralRepository referralRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @BeforeEach
    void clearDatabase() {
        followUpRepository.deleteAll();
        referralRepository.deleteAll();
        ticketRepository.deleteAll();
        accountRepository.deleteAll();
    }

    @Test
    void dashboardShowsFriendlyEmptyStatesWithoutSeedData() throws Exception {
        mockMvc.perform(get("/dashboard")
                        .sessionAttr(DashboardController.AUTHENTICATED_CONTACT_NAME, "Maya Santos")
                        .sessionAttr(DashboardController.AUTHENTICATED_ACCOUNT_ID, 999L))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No urgent items")))
                .andExpect(content().string(containsString("All stock levels are healthy")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Ticket activity"))))
                .andExpect(content().string(containsString("No tickets to break down for")))
                .andExpect(content().string(containsString("00")));
    }
}