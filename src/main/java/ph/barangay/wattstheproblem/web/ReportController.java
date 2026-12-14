package ph.barangay.wattstheproblem.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import ph.barangay.wattstheproblem.report.ReportService;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

@Controller
public class ReportController {

    private static final DateTimeFormatter MONTH_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/reports")
    public String reports(@RequestParam(required = false) String month, HttpSession session, Model model) {
        Object contactName = session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID);
        if (!(contactName instanceof String name) || name.isBlank() || !(accountId instanceof Long id)) {
            return "redirect:/login";
        }

        YearMonth selectedMonth = parseMonth(month);
        model.addAttribute("activePage", "reports");
        model.addAttribute("pageTitle", "Reports");
        model.addAttribute("contactName", name);
        model.addAttribute("ticketDetailPage", false);
        model.addAttribute("selectedMonth", selectedMonth);
        model.addAttribute("selectedMonthValue", selectedMonth.toString());
        model.addAttribute("selectedMonthLabel", selectedMonth.format(MONTH_LABEL_FORMAT));
        model.addAttribute("reportData", reportService.build(selectedMonth, id));
        return "workspace";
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
}
