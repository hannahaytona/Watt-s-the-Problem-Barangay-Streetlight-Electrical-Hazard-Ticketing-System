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
import ph.barangay.wattstheproblem.referral.ReferralRepository;
import ph.barangay.wattstheproblem.ticket.TicketRepository;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InventoryFlowTest {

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
    private StockMovementRepository stockMovementRepository;

    @Autowired
    private ElectricianRepository electricianRepository;

    @Autowired
    private ReferralRepository referralRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    private Long accountId;
    private Account owner;
    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        RegistrationForm form = registrationForm("staff-" + UUID.randomUUID() + "@barangay.gov.ph",
                "Maya Santos");
        assertTrue(accounts.register(form));
        owner = accountRepository.findByEmail(form.getEmail()).orElseThrow();
        accountId = owner.getId();
        session = new MockHttpSession();
        session.setAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME, "Maya Santos");
        session.setAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID, accountId);
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    @Test
    void inventoryPageShowsOnlyOwnedPartsWithFiltersAndPagination() throws Exception {
        List<InventoryItem> items = List.of(
                new InventoryItem("Part 01", "SKU-01", "Lighting", 0, 5, owner),
                new InventoryItem("Part 02", "SKU-02", "Hardware", 3, 5, owner),
                new InventoryItem("Part 03", "SKU-03", "Lighting", 20, 5, owner),
                new InventoryItem("Part 04", "SKU-04", "Hardware", 20, 5, owner),
                new InventoryItem("Part 05", "SKU-05", "Lighting", 20, 5, owner),
                new InventoryItem("Part 06", "SKU-06", "Hardware", 20, 5, owner),
                new InventoryItem("Part 07", "SKU-07", "Lighting", 20, 5, owner),
                new InventoryItem("Part 08", "SKU-08", "Hardware", 20, 5, owner),
                new InventoryItem("Part 09", "SKU-09", "Lighting", 20, 5, owner)
        );
        inventoryItemRepository.saveAll(items);

        Account other = accountRepository.findByEmail(
                registerOther("other-" + UUID.randomUUID() + "@barangay.gov.ph", "Alex Rivera")).orElseThrow();
        inventoryItemRepository.save(new InventoryItem("Foreign part", "OTH-01", "Controls", 0, 5, other));

        String firstPage = mockMvc.perform(get("/inventory").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Showing 1-8 of 9 parts")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Page 1 of 2")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Part 01")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Part 09</td>"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Foreign part"))))
                .andReturn().getResponse().getContentAsString();
        assertTrue(firstPage.indexOf("Part 01") < firstPage.indexOf("Part 02"));

        mockMvc.perform(get("/inventory").session(session).param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Showing 9-9 of 9 parts")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Part 09")));

        mockMvc.perform(get("/inventory").session(session).param("level", "out"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Showing 1-1 of 1 parts")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Part 01")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Part 02</td>"))));

        mockMvc.perform(get("/inventory").session(session).param("category", "Hardware"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Part 02")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Part 01</td>"))));

        mockMvc.perform(get("/inventory").session(session).param("q", "part 05"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Part 05")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Part 04</td>"))));
    }

    @Test
    void stockInAndOutRecordMovementsAndRefreshTheDashboardLowStockCard() throws Exception {
        InventoryItem item = inventoryItemRepository.save(
                new InventoryItem("LED Bulb", "LGT-001", "Lighting", 2, 5, owner));

        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("LED Bulb")));

        mockMvc.perform(post("/inventory/stock-in").session(session)
                        .param("category", "Lighting")
                        .param("itemId", item.getId().toString())
                        .param("quantity", "10")
                        .param("note", "Delivered by supplier"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inventory"))
                .andExpect(flash().attributeExists("successMessage"));

        InventoryItem afterIn = inventoryItemRepository.findById(item.getId()).orElseThrow();
        assertEquals(12, afterIn.getQuantity());
        List<StockMovement> movements = stockMovementRepository.findAll();
        assertEquals(1, movements.size());
        assertEquals(StockMovementType.IN, movements.get(0).getType());
        assertEquals(10, movements.get(0).getQuantity());
        assertEquals("Delivered by supplier", movements.get(0).getNote());

        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("LED Bulb"))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("All stock levels are healthy")));

        mockMvc.perform(post("/inventory/stock-out").session(session)
                        .param("category", "Lighting")
                        .param("itemId", item.getId().toString())
                        .param("quantity", "4")
                        .param("note", "Issued for repair"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inventory"));

        assertEquals(8, inventoryItemRepository.findById(item.getId()).orElseThrow().getQuantity());
        assertEquals(2, stockMovementRepository.count());
        StockMovement out = stockMovementRepository.findAll().stream()
                .filter(movement -> movement.getType() == StockMovementType.OUT)
                .findFirst().orElseThrow();
        assertEquals(4, out.getQuantity());
        assertEquals("Issued for repair", out.getNote());

        mockMvc.perform(post("/inventory/stock-out").session(session)
                        .param("category", "Lighting")
                        .param("itemId", item.getId().toString())
                        .param("quantity", "999"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Not enough stock")));
        assertEquals(8, inventoryItemRepository.findById(item.getId()).orElseThrow().getQuantity());
        assertEquals(2, stockMovementRepository.count());
    }

    @Test
    void stockAdjustmentRequiresCategoryAndPart() throws Exception {
        mockMvc.perform(post("/inventory/stock-in").session(session)
                        .param("quantity", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Choose a category.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Choose a part.")));

        mockMvc.perform(post("/inventory/stock-out").session(session)
                        .param("category", "Lighting")
                        .param("quantity", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Choose a part.")));
        assertEquals(0, stockMovementRepository.count());
    }

    @Test
    void addPartValidatesRequiredFieldsAndAcceptsOtherCategoryName() throws Exception {
        mockMvc.perform(get("/inventory").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SKU is generated automatically.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Reorder level is set automatically.")));

        mockMvc.perform(post("/inventory/create").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a part name.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Choose a category.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a quantity.")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Enter an SKU."))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Enter a reorder level."))));
        assertEquals(0, inventoryItemRepository.count());

        mockMvc.perform(post("/inventory/create").session(session)
                        .param("name", "Sign Board")
                        .param("category", "Other")
                        .param("quantity", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a category name.")));
        assertEquals(0, inventoryItemRepository.count());

        mockMvc.perform(post("/inventory/create").session(session)
                        .param("name", "Sign Board")
                        .param("category", "Other")
                        .param("otherCategory", "Signage")
                        .param("quantity", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inventory"));

        InventoryItem created = inventoryItemRepository.findAll().get(0);
        assertEquals("Signage", created.getCategory());
        assertEquals("OTH-001", created.getSku());
        assertEquals(10, created.getReorderLevel());
    }

    @Test
    void addPartGeneratesSequentialSkuAndDefaultReorderLevelPerCategory() throws Exception {
        inventoryItemRepository.saveAll(List.of(
                new InventoryItem("Existing Light", "LGT-005", "Lighting", 1, 15, owner),
                new InventoryItem("Later Light", "LGT-012", "Lighting", 1, 15, owner)
        ));
        Account other = accountRepository.findByEmail(
                registerOther("other-" + UUID.randomUUID() + "@barangay.gov.ph", "Alex Rivera")).orElseThrow();
        inventoryItemRepository.save(new InventoryItem("Foreign Light", "LGT-099", "Lighting", 1, 15, other));

        mockMvc.perform(post("/inventory/create").session(session)
                        .param("name", "LED Panel")
                        .param("category", "Lighting")
                        .param("quantity", "0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inventory"));

        mockMvc.perform(post("/inventory/create").session(session)
                        .param("name", "Motion Sensor")
                        .param("category", "Controls")
                        .param("quantity", "4"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/inventory/create").session(session)
                        .param("name", "Mounting Bracket")
                        .param("category", "Hardware")
                        .param("quantity", "3"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/inventory/create").session(session)
                        .param("name", "Ceramic Socket")
                        .param("category", "Electrical")
                        .param("quantity", "0"))
                .andExpect(status().is3xxRedirection());

        InventoryItem lighting = inventoryItemRepository.findAll().stream()
                .filter(item -> item.getName().equals("LED Panel")).findFirst().orElseThrow();
        assertEquals("LGT-013", lighting.getSku());
        assertEquals(15, lighting.getReorderLevel());

        InventoryItem controls = inventoryItemRepository.findAll().stream()
                .filter(item -> item.getName().equals("Motion Sensor")).findFirst().orElseThrow();
        assertEquals("CTL-001", controls.getSku());
        assertEquals(5, controls.getReorderLevel());

        InventoryItem hardware = inventoryItemRepository.findAll().stream()
                .filter(item -> item.getName().equals("Mounting Bracket")).findFirst().orElseThrow();
        assertEquals("HRD-001", hardware.getSku());
        assertEquals(10, hardware.getReorderLevel());

        InventoryItem electrical = inventoryItemRepository.findAll().stream()
                .filter(item -> item.getName().equals("Ceramic Socket")).findFirst().orElseThrow();
        assertEquals("ELC-001", electrical.getSku());
        assertEquals(10, electrical.getReorderLevel());

        mockMvc.perform(get("/inventory").session(session).param("q", "LGT-013"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("LED Panel")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(">Motion Sensor</td>"))));
    }

    @Test
    void editPartKeepsSkuAndAllowsReorderAndCategoryChanges() throws Exception {
        InventoryItem item = inventoryItemRepository.save(
                new InventoryItem("LED Bulb", "LGT-007", "Lighting", 4, 15, owner));

        mockMvc.perform(post("/inventory/" + item.getId() + "/edit").session(session)
                        .param("name", "LED Bulb 50W")
                        .param("category", "Controls")
                        .param("quantity", "9")
                        .param("reorderLevel", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inventory"));

        InventoryItem edited = inventoryItemRepository.findById(item.getId()).orElseThrow();
        assertEquals("LED Bulb 50W", edited.getName());
        assertEquals("LGT-007", edited.getSku());
        assertEquals("Controls", edited.getCategory());
        assertEquals(9, edited.getQuantity());
        assertEquals(3, edited.getReorderLevel());

        mockMvc.perform(post("/inventory/" + item.getId() + "/edit").session(session)
                        .param("name", "LED Bulb 50W")
                        .param("category", "Other")
                        .param("otherCategory", "Solar")
                        .param("quantity", "9"))
                .andExpect(status().is3xxRedirection());

        InventoryItem custom = inventoryItemRepository.findById(item.getId()).orElseThrow();
        assertEquals("Solar", custom.getCategory());
        assertEquals("LGT-007", custom.getSku());
        assertEquals(10, custom.getReorderLevel());

        mockMvc.perform(post("/inventory/" + item.getId() + "/edit").session(session)
                        .param("name", "LED Bulb 50W")
                        .param("category", "Other")
                        .param("quantity", "9"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a category name.")));

        mockMvc.perform(post("/inventory/" + item.getId() + "/edit").session(session)
                        .param("name", "LED Bulb 50W")
                        .param("category", "Controls")
                        .param("quantity", "9")
                        .param("reorderLevel", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Reorder level must be at least 1.")));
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
