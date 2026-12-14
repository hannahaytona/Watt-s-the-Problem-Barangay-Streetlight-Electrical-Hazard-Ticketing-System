package ph.barangay.wattstheproblem.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import ph.barangay.wattstheproblem.dashboard.DashboardAttentionProvider;
import ph.barangay.wattstheproblem.dashboard.DashboardDataProvider;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketForm;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketService;
import ph.barangay.wattstheproblem.ticket.TicketType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;

@Controller
public class DashboardController {

    static final String AUTHENTICATED_CONTACT_NAME = "authenticatedContactName";
    static final String AUTHENTICATED_ACCOUNT_ID = "authenticatedAccountId";
    private static final DateTimeFormatter MONTH_LABEL_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private static final Map<String, WorkspacePage> PAGES = Map.of(
            "/dashboard", new WorkspacePage("dashboard", "Dashboard")
    );

    private final DashboardDataProvider dashboardDataProvider;
    private final DashboardAttentionProvider dashboardAttentionProvider;
    private final TicketService ticketService;

    public DashboardController(DashboardDataProvider dashboardDataProvider,
                               DashboardAttentionProvider dashboardAttentionProvider, TicketService ticketService) {
        this.dashboardDataProvider = dashboardDataProvider;
        this.dashboardAttentionProvider = dashboardAttentionProvider;
        this.ticketService = ticketService;
    }

    @GetMapping("/dashboard")
    public String workspace(HttpServletRequest request, HttpSession session,
                            @RequestParam(required = false) String month, Model model) {
        Object contactName = session.getAttribute(AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(AUTHENTICATED_ACCOUNT_ID);
        if (!(contactName instanceof String name) || name.isBlank() || !(accountId instanceof Long id)) {
            return "redirect:/login";
        }

        String path = request.getRequestURI().substring(request.getContextPath().length());
        WorkspacePage page = PAGES.get(path);
        model.addAttribute("activePage", page.key());
        model.addAttribute("pageTitle", page.title());
        model.addAttribute("contactName", name);
        model.addAttribute("ticketDetailPage", false);
        model.addAttribute("ticketForm", new TicketForm());
        if ("dashboard".equals(page.key())) {
            addDashboardModel(model, parseMonth(month), id);
        }
        return "workspace";
    }

    @PostMapping("/dashboard/tickets")
    public String createTicket(
            @Valid @ModelAttribute("ticketForm") TicketForm form,
            BindingResult bindingResult,
            @RequestParam(required = false) String month,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        Object contactName = session.getAttribute(AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(AUTHENTICATED_ACCOUNT_ID);
        if (!(contactName instanceof String name) || name.isBlank() || !(accountId instanceof Long id)) {
            return "redirect:/login";
        }

        YearMonth selectedMonth = parseMonth(month);
        if (bindingResult.hasErrors()) {
            model.addAttribute("activePage", "dashboard");
            model.addAttribute("pageTitle", "Dashboard");
            model.addAttribute("contactName", name);
            model.addAttribute("ticketTypes", TicketType.values());
            model.addAttribute("ticketModalOpen", true);
            addDashboardModel(model, selectedMonth, id);
            return "workspace";
        }

        Ticket ticket = ticketService.create(id, form);
        redirectAttributes.addFlashAttribute("successMessage", "Ticket " + ticket.getTicketNo() + " created");
        return "redirect:/dashboard?month=" + selectedMonth;
    }

    private void addDashboardModel(Model model, YearMonth selectedMonth, Long accountId) {
        model.addAttribute("selectedMonth", selectedMonth);
        model.addAttribute("selectedMonthValue", selectedMonth.toString());
        model.addAttribute("selectedMonthLabel", selectedMonth.format(MONTH_LABEL_FORMAT));
        model.addAttribute("dashboardData", dashboardDataProvider.getDashboardData(selectedMonth, accountId));
        model.addAttribute("urgentTickets", dashboardAttentionProvider.getUrgentTickets(accountId));
        model.addAttribute("lowStockItems", dashboardAttentionProvider.getLowStockItems(accountId));
        model.addAttribute("ticketTypes", TicketType.values());
        model.addAttribute("ticketPriorities", TicketPriority.values());
    }

    private YearMonth parseMonth(String month) {
        if (month != null && !month.isBlank()) {
            try {
                return YearMonth.parse(month);
            } catch (DateTimeParseException ignored) {
                return YearMonth.now();
            }
        }
        return YearMonth.now();
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    private record WorkspacePage(String key, String title) {
    }
}