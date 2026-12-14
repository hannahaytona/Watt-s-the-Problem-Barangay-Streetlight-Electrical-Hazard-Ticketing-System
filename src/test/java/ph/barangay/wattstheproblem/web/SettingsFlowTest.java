package ph.barangay.wattstheproblem.web;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import ph.barangay.wattstheproblem.settings.AppSettingRepository;
import ph.barangay.wattstheproblem.settings.AppSettingService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SettingsFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppSettingRepository settingRepository;

    @Autowired
    private AppSettingService settings;

    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        settingRepository.deleteAll();
        settings.initializeDefaults();
        session = new MockHttpSession();
        session.setAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME, "Maya Santos");
        session.setAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID, 1L);
    }

    @AfterEach
    void restoreDefaults() {
        settingRepository.deleteAll();
        settings.initializeDefaults();
    }

    @Test
    void settingsCanBeSavedReadAndRenderedOnSettingsAndHazardPages() throws Exception {
        mockMvc.perform(get("/settings").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Emergency contacts")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("aria-current=\"page\"")));

        mockMvc.perform(post("/settings").session(session)
                        .param("hotlineLabel", "Barangay Emergency Hotline")
                        .param("hotlineNumber", "0917 123 4567")
                        .param("batelecNumber", "+63 (2) 8123-4567"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("successMessage", "Settings saved"))
                .andExpect(redirectedUrl("/settings"));

        assertEquals("Barangay Emergency Hotline", settingRepository.findById(AppSettingService.HOTLINE_LABEL_KEY)
                .orElseThrow().getValue());
        assertEquals("0917 123 4567", settings.getEmergencyContacts().hotlineNumber());
        assertEquals("+63 (2) 8123-4567", settings.getEmergencyContacts().batelecNumber());

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Emergency hotline"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Barangay Emergency Hotline"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("tel:"))));
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Emergency hotline"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Barangay Emergency Hotline"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("tel:"))));
        mockMvc.perform(get("/hazards").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Call: ")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("0917 123 4567")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BATELEC: ")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("+63 (2) 8123-4567")));

        mockMvc.perform(post("/settings").session(session)
                        .param("hotlineLabel", "<img src=x onerror=alert(1)>")
                        .param("hotlineNumber", "0917 123 4567")
                        .param("batelecNumber", ""))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/settings").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "value=\"&lt;img src=x onerror=alert(1)&gt;\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("<img src=x onerror=alert(1)>"))));
    }

    @Test
    void invalidContactNumbersShowInlineErrorsWithoutSaving() throws Exception {
        mockMvc.perform(post("/settings").session(session)
                        .param("hotlineLabel", "Emergency hotline")
                        .param("hotlineNumber", "Call 911")
                        .param("batelecNumber", "123456789012345678901"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Use only digits, spaces, +, -, or parentheses.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Use no more than 20 characters.")));

        assertEquals("", settings.getEmergencyContacts().hotlineNumber());
        assertEquals("", settings.getEmergencyContacts().batelecNumber());
    }

    @Test
    void clearActionRemovesOnlyTheSelectedNumber() throws Exception {
        mockMvc.perform(post("/settings").session(session)
                        .param("hotlineLabel", "Emergency hotline")
                        .param("hotlineNumber", "0917 123 4567")
                        .param("batelecNumber", "0918 123 4567"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/settings/clear").session(session).param("settingKey", "hotline_number"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/settings"));

        assertEquals("", settings.getEmergencyContacts().hotlineNumber());
        assertEquals("0918 123 4567", settings.getEmergencyContacts().batelecNumber());
    }
}