package ph.barangay.wattstheproblem.web;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ph.barangay.wattstheproblem.hazard.HazardReportForm;
import ph.barangay.wattstheproblem.hazard.HazardRow;
import ph.barangay.wattstheproblem.hazard.HazardType;
import ph.barangay.wattstheproblem.referral.Referral;
import ph.barangay.wattstheproblem.referral.ReferralService;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketService;
import ph.barangay.wattstheproblem.ticket.TicketStatus;
import ph.barangay.wattstheproblem.ticket.TicketType;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Controller
public class HazardController {

    private static final int PAGE_SIZE = 10;
    private static final DateTimeFormatter MONTH_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
    private static final List<TicketStatus> HAZARD_STATUSES =
            List.of(TicketStatus.OPEN, TicketStatus.REFERRED, TicketStatus.RESOLVED);

    private final TicketRepository ticketRepository;
    private final TicketService ticketService;
    private final ReferralService referralService;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public HazardController(TicketRepository ticketRepository, TicketService ticketService,
                            ReferralService referralService) {
        this.ticketRepository = ticketRepository;
        this.ticketService = ticketService;
        this.referralService = referralService;
    }

    @GetMapping("/hazards")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String severity,
                       @RequestParam(required = false) String status,
                       @RequestParam(required = false) String purok,
                       @RequestParam(required = false) String view,
                       @RequestParam(required = false) String month,
                       @RequestParam(required = false) Integer page,
                       @RequestParam(required = false) String sort,
                       @RequestParam(required = false) String direction,
                       HttpSession session, Model model) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        HazardReportForm form = new HazardReportForm();
        form.setReportedBy(contactName(session));
        populateListModel(model, session, accountId, q, severity, status, purok,
                view, month, page, sort, direction, form);
        return "workspace";
    }

    @PostMapping("/hazards")
    public String create(@Valid @ModelAttribute("hazardReportForm") HazardReportForm form,
                         BindingResult bindingResult,
                         @RequestParam(defaultValue = "save") String action,
                         HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        if (!bindingResult.hasErrors()) {
            try {
                Ticket ticket = ticketService.createHazard(accountId, form, "refer".equals(action));
                if ("refer".equals(action)) {
                    referralService.createFor(ticket);
                    redirectAttributes.addFlashAttribute("successMessage",
                            "Hazard " + ticket.getTicketNo() + " referred to BATELEC.");
                } else {
                    redirectAttributes.addFlashAttribute("successMessage",
                            "Hazard report " + ticket.getTicketNo() + " saved.");
                }
                return "redirect:/hazards";
            } catch (IllegalArgumentException exception) {
                bindingResult.rejectValue("hazardType", "invalid.hazardType", exception.getMessage());
            }
        }
        populateListModel(model, session, accountId, null, null, null, null,
                null, null, 1, null, null, form);
        model.addAttribute("hazardModalOpen", true);
        return "workspace";
    }

    @GetMapping("/hazards/{hazardId}")
    public String detail(@PathVariable Long hazardId, HttpSession session, Model model) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        Ticket hazard = findOwnedHazard(hazardId, accountId);
        addDetailModel(model, session, accountId, hazard);
        return "workspace";
    }

    @PostMapping("/hazards/{hazardId}/refer")
    public String refer(@PathVariable Long hazardId, HttpSession session,
                        RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        Ticket hazard = findOwnedHazard(hazardId, accountId);
        hazard = ticketService.referHazard(hazardId, accountId);
        referralService.createFor(hazard);
        redirectAttributes.addFlashAttribute("successMessage",
                "Hazard " + hazard.getTicketNo() + " referred to BATELEC.");
        return "redirect:/hazards/" + hazardId;
    }

    @PostMapping("/hazards/{hazardId}/resolve")
    public String resolve(@PathVariable Long hazardId, HttpSession session,
                          RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        Ticket hazard = findOwnedHazard(hazardId, accountId);
        hazard = ticketService.resolveHazard(hazardId, accountId);
        referralService.resolveForTicket(hazardId, accountId);
        redirectAttributes.addFlashAttribute("successMessage",
                "Hazard " + hazard.getTicketNo() + " marked resolved.");
        return "redirect:/hazards/" + hazardId;
    }

    private void populateListModel(Model model, HttpSession session, Long accountId,
                                   String q, String severity, String status, String purok,
                                   String view, String month, Integer page, String sort, String direction,
                                   HazardReportForm form) {
        String query = normalize(q);
        TicketPriority selectedSeverity = parsePriority(severity);
        TicketStatus selectedStatus = parseStatus(status);
        String selectedPurok = normalize(purok);
        String activeView = parseView(view);
        YearMonth currentMonth = YearMonth.now(zoneId);
        YearMonth selectedMonth = parseMonth(month, currentMonth);
        String selectedMonthValue = selectedMonth == null ? "all" : selectedMonth.toString();
        Instant archiveCutoff = Instant.now().minus(30, ChronoUnit.DAYS);

        List<Ticket> matchingHazards = ticketRepository.searchOwnedByType(accountId, TicketType.HAZARD,
                selectedStatus, selectedSeverity, selectedPurok,
                query == null ? null : query.toLowerCase(Locale.ROOT));
        List<Ticket> visibleHazards = matchingHazards.stream()
                .filter(ticket -> selectedMonth == null || YearMonth.from(ticket.getCreatedAt().atZone(zoneId))
                        .equals(selectedMonth))
                .filter(ticket -> activeView.equals("all")
                        || activeView.equals("resolved") && ticket.getStatus() == TicketStatus.RESOLVED
                        && !isArchived(ticket, archiveCutoff)
                        || activeView.equals("active") && ticket.getStatus() != TicketStatus.RESOLVED)
                .toList();
        String selectedSort = parseSort(sort);
        String selectedDirection = parseDirection(direction, selectedSort);
        List<Ticket> sortedHazards = sortTickets(visibleHazards, selectedSort, selectedDirection);
        int total = sortedHazards.size();
        int totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int pageNumber = Math.min(Math.max(page == null ? 1 : page, 1), totalPages);
        int fromIndex = (pageNumber - 1) * PAGE_SIZE;
        int toIndex = Math.min(fromIndex + PAGE_SIZE, total);
        List<HazardRow> rows = sortedHazards.subList(fromIndex, toIndex).stream()
                .map(ticket -> HazardRow.from(ticket, zoneId, isArchived(ticket, archiveCutoff)))
                .toList();
        List<Integer> pageNumbers = pageNumbers(pageNumber, totalPages);

        model.addAttribute("activePage", "hazards");
        model.addAttribute("pageTitle", "Hazard Reports");
        model.addAttribute("hazardDetailPage", false);
        model.addAttribute("contactName", contactName(session));
        model.addAttribute("hazardRows", rows);
        model.addAttribute("hazardTotal", total);
        model.addAttribute("pageNumber", pageNumber);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("showingFrom", total == 0 ? 0 : fromIndex + 1);
        model.addAttribute("showingTo", toIndex);
        model.addAttribute("pageNumbers", pageNumbers);
        model.addAttribute("showLeadingEllipsis", !pageNumbers.isEmpty() && pageNumbers.get(0) > 1);
        model.addAttribute("showTrailingEllipsis", !pageNumbers.isEmpty()
                && pageNumbers.get(pageNumbers.size() - 1) < totalPages);
        model.addAttribute("query", q == null ? "" : q);
        model.addAttribute("severityFilter", selectedSeverity == null ? "" : selectedSeverity.name());
        model.addAttribute("statusFilter", selectedStatus == null ? "" : selectedStatus.name());
        model.addAttribute("purokFilter", selectedPurok == null ? "" : selectedPurok);
        model.addAttribute("severityFilterLabel",
                selectedSeverity == null ? "All severities" : selectedSeverity.getLabel());
        model.addAttribute("statusFilterLabel",
                selectedStatus == null ? "All statuses" : selectedStatus.getLabel());
        model.addAttribute("purokFilterLabel",
                selectedPurok == null ? "All puroks" : selectedPurok);
        model.addAttribute("activeView", activeView);
        model.addAttribute("monthFilter", selectedMonthValue);
        model.addAttribute("selectedMonthValue", selectedMonthValue);
        model.addAttribute("selectedMonthLabel", selectedMonth == null ? "All months"
                : selectedMonth.format(MONTH_LABEL_FORMAT));
        model.addAttribute("monthOptions", monthOptions(accountId, TicketType.HAZARD, currentMonth));
        model.addAttribute("ticketSort", selectedSort);
        model.addAttribute("ticketDirection", selectedDirection);
        model.addAttribute("showClearFilters", query != null || selectedSeverity != null || selectedStatus != null
                || selectedPurok != null || selectedMonth == null || !activeView.equals("active"));
        model.addAttribute("paginationItemLabel", "hazards");
        model.addAttribute("hazardStatuses", HAZARD_STATUSES);
        model.addAttribute("hazardSeverities", TicketPriority.values());
        model.addAttribute("puroks", ticketRepository.findPuroksForOwnerAndType(accountId, TicketType.HAZARD));
        model.addAttribute("hazardTypes", HazardType.labels());
        if (form.getReportedBy() == null || form.getReportedBy().isBlank()) {
            form.setReportedBy(contactName(session));
        }
        model.addAttribute("hazardReportForm", form);
    }

    private String parseView(String view) {
        return view == null || !List.of("active", "resolved", "all").contains(view.toLowerCase(Locale.ROOT))
                ? "active" : view.toLowerCase(Locale.ROOT);
    }

    private YearMonth parseMonth(String value, YearMonth currentMonth) {
        if ("all".equalsIgnoreCase(value)) {
            return null;
        }
        try {
            return value == null || value.isBlank() ? currentMonth : YearMonth.parse(value);
        } catch (RuntimeException ignored) {
            return currentMonth;
        }
    }

    private String parseSort(String sort) {
        return sort == null ? "newest" : switch (sort.toLowerCase(Locale.ROOT)) {
            case "id", "ticketid", "ticketno" -> "id";
            case "priority", "severity" -> "priority";
            case "status" -> "status";
            default -> "newest";
        };
    }

    private String parseDirection(String direction, String sort) {
        if ("asc".equalsIgnoreCase(direction) || "desc".equalsIgnoreCase(direction)) {
            return direction.toLowerCase(Locale.ROOT);
        }
        return sort.equals("newest") ? "desc" : "asc";
    }

    private List<Ticket> sortTickets(List<Ticket> tickets, String sort, String direction) {
        Comparator<Ticket> newestFirst = Comparator.comparing(Ticket::getCreatedAt).reversed()
                .thenComparing(Ticket::getId, Comparator.reverseOrder());
        Comparator<Ticket> comparator = switch (sort) {
            case "id" -> Comparator.comparing(Ticket::getTicketNo, String.CASE_INSENSITIVE_ORDER);
            case "priority" -> Comparator.comparingInt(ticket -> ticket.getPriority().ordinal());
            case "status" -> Comparator.comparing(ticket -> ticket.getStatus().getLabel(),
                    String.CASE_INSENSITIVE_ORDER);
            default -> newestFirst;
        };
        if (!sort.equals("newest")) {
            if (direction.equals("desc")) {
                comparator = comparator.reversed();
            }
            comparator = comparator.thenComparing(newestFirst);
        }
        return tickets.stream().sorted(comparator).toList();
    }

    private boolean isArchived(Ticket ticket, Instant archiveCutoff) {
        return ticket.getStatus() == TicketStatus.RESOLVED && ticket.getResolvedAt() != null
                && ticket.getResolvedAt().isBefore(archiveCutoff);
    }

    private List<Integer> pageNumbers(int pageNumber, int totalPages) {
        int start = Math.max(1, pageNumber - 2);
        int end = Math.min(totalPages, start + 4);
        start = Math.max(1, end - 4);
        List<Integer> pages = new ArrayList<>();
        for (int page = start; page <= end; page++) {
            pages.add(page);
        }
        return pages;
    }

    private List<Map<String, String>> monthOptions(Long accountId, TicketType type, YearMonth currentMonth) {
        Set<YearMonth> months = new HashSet<>();
        months.add(currentMonth);
        ticketRepository.findAllByOwner_IdAndTypeOrderByCreatedAtDescIdDesc(accountId, type).stream()
                .map(ticket -> YearMonth.from(ticket.getCreatedAt().atZone(zoneId))).forEach(months::add);
        return months.stream().sorted(Comparator.reverseOrder())
                .map(month -> Map.of("value", month.toString(), "label", month.format(MONTH_LABEL_FORMAT)))
                .toList();
    }

    private void addDetailModel(Model model, HttpSession session, Long accountId, Ticket hazard) {
        Optional<Referral> referral = referralService.findForTicket(hazard.getId(), accountId);
        model.addAttribute("activePage", "hazards");
        model.addAttribute("pageTitle", hazard.getTicketNo());
        model.addAttribute("hazardDetailPage", true);
        model.addAttribute("contactName", contactName(session));
        model.addAttribute("hazard", hazard);
        model.addAttribute("hazardDate", DATE_FORMAT.format(hazard.getCreatedAt().atZone(zoneId)));
        model.addAttribute("hazardReferral", referral.orElse(null));
        model.addAttribute("hazardReferralDate", referral
                .map(value -> DATE_FORMAT.format(value.getReferredAt().atZone(zoneId)))
                .orElse(null));
        model.addAttribute("hazardCanRefer",
                referral.isEmpty() && hazard.getStatus() != TicketStatus.REFERRED
                        && hazard.getStatus() != TicketStatus.RESOLVED);
        model.addAttribute("hazardCanResolve", hazard.getStatus() != TicketStatus.RESOLVED);
    }

    private Ticket findOwnedHazard(Long hazardId, Long accountId) {
        return ticketService.findOwnedHazard(hazardId, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private String contactName(HttpSession session) {
        Object name = session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME);
        return name instanceof String contact ? contact : "";
    }

    private Long authenticatedAccount(HttpSession session) {
        Object name = session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID);
        return name instanceof String contact && !contact.isBlank() && accountId instanceof Long id ? id : null;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private TicketStatus parseStatus(String value) {
        try {
            TicketStatus parsed = value == null || value.isBlank() ? null : TicketStatus.valueOf(value);
            return parsed == null || !HAZARD_STATUSES.contains(parsed) ? null : parsed;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private TicketPriority parsePriority(String value) {
        try {
            return value == null || value.isBlank() ? null : TicketPriority.valueOf(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
