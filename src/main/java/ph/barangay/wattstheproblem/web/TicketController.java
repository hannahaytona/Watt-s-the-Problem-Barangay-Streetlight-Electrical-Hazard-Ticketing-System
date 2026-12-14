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
import org.springframework.web.util.UriComponentsBuilder;
import ph.barangay.wattstheproblem.electrician.ElectricianForm;
import ph.barangay.wattstheproblem.electrician.ElectricianRepository;
import ph.barangay.wattstheproblem.electrician.ElectricianService;
import ph.barangay.wattstheproblem.ticket.Ticket;
import ph.barangay.wattstheproblem.ticket.TicketEditForm;
import ph.barangay.wattstheproblem.ticket.TicketForm;
import ph.barangay.wattstheproblem.ticket.TicketPriority;
import ph.barangay.wattstheproblem.ticket.TicketRepository;
import ph.barangay.wattstheproblem.ticket.TicketService;
import ph.barangay.wattstheproblem.ticket.TicketStatus;
import ph.barangay.wattstheproblem.ticket.TicketStatusForm;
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
public class TicketController {

    private static final DateTimeFormatter MONTH_LABEL_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
    private static final int PAGE_SIZE = 10;

    private final TicketRepository ticketRepository;
    private final TicketService ticketService;
    private final ElectricianRepository electricianRepository;
    private final ElectricianService electricianService;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public TicketController(TicketRepository ticketRepository, TicketService ticketService,
                            ElectricianRepository electricianRepository, ElectricianService electricianService) {
        this.ticketRepository = ticketRepository;
        this.ticketService = ticketService;
        this.electricianRepository = electricianRepository;
        this.electricianService = electricianService;
    }

    @GetMapping("/tickets")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String status,
                       @RequestParam(required = false) String priority,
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
        populateTicketListModel(model, session, accountId, q, status, priority, purok,
                view, month, page, sort, direction, new TicketForm());
        return "workspace";
    }

    private void populateTicketListModel(Model model, HttpSession session, Long accountId,
                                         String q, String status, String priority, String purok,
                                         String view, String month, Integer page, String sort, String direction,
                                         TicketForm form) {
        String query = q == null || q.isBlank() ? null : q.trim().toLowerCase(Locale.ROOT);
        TicketStatus selectedStatus = parseStatus(status);
        TicketPriority selectedPriority = parsePriority(priority);
        String selectedPurok = purok == null || purok.isBlank() ? null : purok.trim();
        String activeView = parseView(view);
        YearMonth currentMonth = YearMonth.now(zoneId);
        YearMonth selectedMonth = parseMonth(month, currentMonth);
        String selectedMonthValue = selectedMonth == null ? "all" : selectedMonth.toString();
        Instant archiveCutoff = Instant.now().minus(30, ChronoUnit.DAYS);

        List<Ticket> matchingTickets = ticketRepository.searchOwnedByType(accountId, TicketType.STREETLIGHT,
                selectedStatus, selectedPriority, selectedPurok, query);
        List<Ticket> visibleTickets = matchingTickets.stream()
                .filter(ticket -> selectedMonth == null || YearMonth.from(ticket.getCreatedAt().atZone(zoneId))
                        .equals(selectedMonth))
                .filter(ticket -> activeView.equals("all")
                        || activeView.equals("resolved") && ticket.getStatus() == TicketStatus.RESOLVED
                        && !isArchived(ticket, archiveCutoff)
                        || activeView.equals("active") && ticket.getStatus() != TicketStatus.RESOLVED)
                .toList();
        String selectedSort = parseSort(sort);
        String selectedDirection = parseDirection(direction, selectedSort);
        List<Ticket> sortedTickets = sortTickets(visibleTickets, selectedSort, selectedDirection);
        int total = sortedTickets.size();
        int totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int pageNumber = Math.min(Math.max(page == null ? 1 : page, 1), totalPages);
        int fromIndex = (pageNumber - 1) * PAGE_SIZE;
        int toIndex = Math.min(fromIndex + PAGE_SIZE, total);
        List<Ticket> tickets = sortedTickets.subList(fromIndex, toIndex);
        List<Integer> pageNumbers = pageNumbers(pageNumber, totalPages);
        Set<Long> archivedTicketIds = new HashSet<>();
        tickets.stream().filter(ticket -> isArchived(ticket, archiveCutoff))
                .map(Ticket::getId).forEach(archivedTicketIds::add);
        List<Map<String, String>> monthOptions = monthOptions(accountId, TicketType.STREETLIGHT, currentMonth);

        model.addAttribute("activePage", "tickets");
        model.addAttribute("ticketDetailPage", false);
        model.addAttribute("pageTitle", "Streetlight Tickets");
        model.addAttribute("contactName", session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME));
        model.addAttribute("tickets", tickets);
        model.addAttribute("ticketTotal", total);
        model.addAttribute("pageNumber", pageNumber);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("showingFrom", total == 0 ? 0 : fromIndex + 1);
        model.addAttribute("showingTo", toIndex);
        model.addAttribute("pageNumbers", pageNumbers);
        model.addAttribute("showLeadingEllipsis", !pageNumbers.isEmpty() && pageNumbers.get(0) > 1);
        model.addAttribute("showTrailingEllipsis", !pageNumbers.isEmpty()
                && pageNumbers.get(pageNumbers.size() - 1) < totalPages);
        model.addAttribute("archivedTicketIds", archivedTicketIds);
        model.addAttribute("ticketStatuses", TicketStatus.values());
        model.addAttribute("ticketPriorities", TicketPriority.values());
        model.addAttribute("puroks", ticketRepository.findPuroksForOwnerAndType(accountId, TicketType.STREETLIGHT));
        model.addAttribute("statusFilter", selectedStatus == null ? "" : selectedStatus.name());
        model.addAttribute("priorityFilter", selectedPriority == null ? "" : selectedPriority.name());
        model.addAttribute("purokFilter", selectedPurok == null ? "" : selectedPurok);
        model.addAttribute("statusFilterLabel", selectedStatus == null ? "All statuses" : selectedStatus.getLabel());
        model.addAttribute("priorityFilterLabel", selectedPriority == null ? "All priorities" : selectedPriority.getLabel());
        model.addAttribute("purokFilterLabel", selectedPurok == null ? "All puroks" : selectedPurok);
        model.addAttribute("query", q == null ? "" : q);
        model.addAttribute("activeView", activeView);
        model.addAttribute("monthFilter", selectedMonthValue);
        model.addAttribute("monthOptions", monthOptions);
        model.addAttribute("selectedMonthValue", selectedMonthValue);
        model.addAttribute("selectedMonthLabel", selectedMonth == null ? "All months"
                : selectedMonth.format(MONTH_LABEL_FORMAT));
        model.addAttribute("ticketSort", selectedSort);
        model.addAttribute("ticketDirection", selectedDirection);
        model.addAttribute("showClearFilters", query != null || selectedStatus != null || selectedPriority != null
                || selectedPurok != null || selectedMonth == null || !activeView.equals("active"));
        addNewTicketForm(model, form);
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
            case "priority" -> "priority";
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

    @GetMapping("/tickets/{ticketId}")
    public String detail(@PathVariable Long ticketId,
                         @RequestParam(required = false) String q,
                         @RequestParam(required = false) String status,
                         @RequestParam(required = false) String priority,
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
        Ticket ticket = findOwnedTicket(ticketId, accountId);
        addDetailModel(model, session, ticket, accountId, q, status, priority, purok,
                view, month, page, sort, direction);
        model.addAttribute("electricianForm", new ElectricianForm());
        model.addAttribute("editForm", TicketEditForm.from(ticket));
        model.addAttribute("statusForm", new TicketStatusForm());
        model.addAttribute("electricians", electricianRepository.findAllByOwner_IdOrderByNameAsc(accountId));
        return "workspace";
    }

    @PostMapping("/tickets/{ticketId}/electricians")
    public String addElectrician(@PathVariable Long ticketId,
                                 @Valid @ModelAttribute("electricianForm") ElectricianForm form,
                                 BindingResult bindingResult, HttpSession session, Model model,
                                 @RequestParam(required = false) String returnQ,
                                 @RequestParam(required = false) String returnStatus,
                                 @RequestParam(required = false) String returnPriority,
                                 @RequestParam(required = false) String returnPurok,
                                 @RequestParam(required = false) String returnView,
                                 @RequestParam(required = false) String returnMonth,
                                 @RequestParam(required = false) Integer returnPage,
                                 @RequestParam(required = false) String returnSort,
                                 @RequestParam(required = false) String returnDirection,
                                 RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        Ticket ticket = findOwnedTicket(ticketId, accountId);
        if (!bindingResult.hasErrors()) {
            try {
                electricianService.create(accountId, form);
            } catch (IllegalArgumentException exception) {
                bindingResult.rejectValue("name", "duplicate.electrician", exception.getMessage());
            }
        }
        if (bindingResult.hasErrors()) {
            addDetailModel(model, session, ticket, accountId, returnQ, returnStatus, returnPriority, returnPurok,
                    returnView, returnMonth, returnPage, returnSort, returnDirection);
            model.addAttribute("editForm", TicketEditForm.from(ticket));
            model.addAttribute("statusForm", new TicketStatusForm());
            model.addAttribute("electricianForm", form);
            model.addAttribute("electricianModalOpen", true);
            return "workspace";
        }
        redirectAttributes.addFlashAttribute("successMessage", "Electrician added successfully.");
        return detailRedirect(ticketId, returnQ, returnStatus, returnPriority, returnPurok,
                returnView, returnMonth, returnPage, returnSort, returnDirection);
    }

    @PostMapping("/tickets/create")
    public String create(@Valid @ModelAttribute("ticketForm") TicketForm form, BindingResult bindingResult,
                         @RequestParam(required = false) String returnQ,
                         @RequestParam(required = false) String returnStatus,
                         @RequestParam(required = false) String returnPriority,
                         @RequestParam(required = false) String returnPurok,
                         HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        if (bindingResult.hasErrors()) {
            populateTicketListModel(model, session, accountId, returnQ, returnStatus,
                    returnPriority, returnPurok, null, null, null, null, null, form);
            model.addAttribute("ticketModalOpen", true);
            return "workspace";
        }
        Ticket ticket = ticketService.create(accountId, form);
        redirectAttributes.addFlashAttribute("successMessage", "Ticket " + ticket.getTicketNo() + " created");
        return "redirect:/tickets";
    }

    @PostMapping("/tickets/{ticketId}/status")
    public String updateStatus(@PathVariable Long ticketId,
                               @Valid @ModelAttribute("statusForm") TicketStatusForm form,
                               BindingResult bindingResult, HttpSession session, Model model,
                               @RequestParam(required = false) String returnQ,
                               @RequestParam(required = false) String returnStatus,
                               @RequestParam(required = false) String returnPriority,
                               @RequestParam(required = false) String returnPurok,
                               @RequestParam(required = false) String returnView,
                               @RequestParam(required = false) String returnMonth,
                               @RequestParam(required = false) Integer returnPage,
                               @RequestParam(required = false) String returnSort,
                               @RequestParam(required = false) String returnDirection,
                               RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        Ticket ticket = findOwnedTicket(ticketId, accountId);
        if (bindingResult.hasErrors()) {
            addDetailModel(model, session, ticket, accountId,
                    returnQ, returnStatus, returnPriority, returnPurok,
                    returnView, returnMonth, returnPage, returnSort, returnDirection);
            model.addAttribute("electricianForm", new ElectricianForm());
            model.addAttribute("editForm", TicketEditForm.from(ticket));
            model.addAttribute("statusForm", form);
            model.addAttribute("statusModalOpen", true);
            model.addAttribute("electricians", electricianRepository.findAllByOwner_IdOrderByNameAsc(accountId));
            return "workspace";
        }
        ticketService.updateStatus(ticketId, accountId, form.getStatus());
        redirectAttributes.addFlashAttribute("successMessage", "Ticket status updated.");
        return detailRedirect(ticketId, returnQ, returnStatus, returnPriority, returnPurok,
                returnView, returnMonth, returnPage, returnSort, returnDirection);
    }

    @PostMapping("/tickets/{ticketId}/edit")
    public String edit(@PathVariable Long ticketId, @Valid @ModelAttribute("editForm") TicketEditForm form,
                       BindingResult bindingResult, HttpSession session, Model model,
                       @RequestParam(required = false) String returnQ,
                       @RequestParam(required = false) String returnStatus,
                       @RequestParam(required = false) String returnPriority,
                       @RequestParam(required = false) String returnPurok,
                       @RequestParam(required = false) String returnView,
                       @RequestParam(required = false) String returnMonth,
                       @RequestParam(required = false) Integer returnPage,
                       @RequestParam(required = false) String returnSort,
                       @RequestParam(required = false) String returnDirection,
                       RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        Ticket ticket = findOwnedTicket(ticketId, accountId);
        if (!bindingResult.hasErrors()) {
            try {
                ticketService.updateDetails(ticketId, accountId, form);
            } catch (IllegalArgumentException exception) {
                bindingResult.rejectValue("assignedElectrician", "invalid.electrician", exception.getMessage());
            }
        }
        if (bindingResult.hasErrors()) {
            addDetailModel(model, session, ticket, accountId,
                    returnQ, returnStatus, returnPriority, returnPurok,
                    returnView, returnMonth, returnPage, returnSort, returnDirection);
            model.addAttribute("electricianForm", new ElectricianForm());
            model.addAttribute("editForm", form);
            model.addAttribute("statusForm", new TicketStatusForm());
            model.addAttribute("editModalOpen", true);
            model.addAttribute("electricians", electricianRepository.findAllByOwner_IdOrderByNameAsc(accountId));
            return "workspace";
        }
        redirectAttributes.addFlashAttribute("successMessage", "Ticket updated successfully.");
        return detailRedirect(ticketId, returnQ, returnStatus, returnPriority, returnPurok,
                returnView, returnMonth, returnPage, returnSort, returnDirection);
    }

    @PostMapping("/tickets/{ticketId}/delete")
    public String delete(@PathVariable Long ticketId,
                         @RequestParam(required = false) String returnQ,
                         @RequestParam(required = false) String returnStatus,
                         @RequestParam(required = false) String returnPriority,
                         @RequestParam(required = false) String returnPurok,
                         @RequestParam(required = false) String returnView,
                         @RequestParam(required = false) String returnMonth,
                         @RequestParam(required = false) Integer returnPage,
                         @RequestParam(required = false) String returnSort,
                         @RequestParam(required = false) String returnDirection,
                         HttpSession session, RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        if (ticketService.deleteStreetlightTicket(ticketId, accountId)) {
            redirectAttributes.addFlashAttribute("successMessage", "Ticket deleted.");
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Ticket was not found or has already been deleted.");
        }
        return ticketListRedirect(returnQ, returnStatus, returnPriority, returnPurok,
                returnView, returnMonth, returnPage, returnSort, returnDirection);
    }

    private void addDetailModel(Model model, HttpSession session, Ticket ticket, Long accountId,
                                String returnQuery, String returnStatus, String returnPriority,
                                String returnPurok, String returnView, String returnMonth,
                                Integer returnPage, String returnSort, String returnDirection) {
        model.addAttribute("activePage", "tickets");
        model.addAttribute("ticketDetailPage", true);
        model.addAttribute("pageTitle", ticket.getTicketNo());
        model.addAttribute("contactName", session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME));
        model.addAttribute("ticket", ticket);
        model.addAttribute("reportedDate", DATE_FORMAT.format(ticket.getCreatedAt().atZone(zoneId)));
        model.addAttribute("ticketPriorities", TicketPriority.values());
        model.addAttribute("ticketStatuses", TicketStatus.values());
        model.addAttribute("ticketStatusOptions", List.of(TicketStatus.OPEN, TicketStatus.IN_PROGRESS,
                TicketStatus.REFERRED, TicketStatus.RESOLVED));
        model.addAttribute("returnQuery", returnQuery == null ? "" : returnQuery);
        model.addAttribute("returnStatus", returnStatus == null ? "" : returnStatus);
        model.addAttribute("returnPriority", returnPriority == null ? "" : returnPriority);
        model.addAttribute("returnPurok", returnPurok == null ? "" : returnPurok);
        model.addAttribute("returnView", returnView == null ? "" : returnView);
        model.addAttribute("returnMonth", returnMonth == null ? "" : returnMonth);
        model.addAttribute("returnPage", returnPage == null ? "" : returnPage.toString());
        model.addAttribute("returnSort", returnSort == null ? "" : returnSort);
        model.addAttribute("returnDirection", returnDirection == null ? "" : returnDirection);
        model.addAttribute("electricians", electricianRepository.findAllByOwner_IdOrderByNameAsc(accountId));
    }

    private String detailRedirect(Long ticketId, String q, String status, String priority, String purok,
                                  String view, String month, Integer page, String sort, String direction) {
        UriComponentsBuilder query = UriComponentsBuilder.newInstance()
                .queryParamIfPresent("q", Optional.ofNullable(q).filter(value -> !value.isBlank()))
                .queryParamIfPresent("status", Optional.ofNullable(status).filter(value -> !value.isBlank()))
                .queryParamIfPresent("priority", Optional.ofNullable(priority).filter(value -> !value.isBlank()))
                .queryParamIfPresent("purok", Optional.ofNullable(purok).filter(value -> !value.isBlank()))
                .queryParamIfPresent("view", Optional.ofNullable(view).filter(value -> !value.isBlank()))
                .queryParamIfPresent("month", Optional.ofNullable(month).filter(value -> !value.isBlank()))
                .queryParamIfPresent("page", Optional.ofNullable(page).filter(value -> value > 0))
                .queryParamIfPresent("sort", Optional.ofNullable(sort).filter(value -> !value.isBlank()))
                .queryParamIfPresent("direction", Optional.ofNullable(direction).filter(value -> !value.isBlank()));
        String queryString = query.build().encode().getQuery();
        return "redirect:/tickets/" + ticketId + (queryString == null ? "" : "?" + queryString);
    }

    private String ticketListRedirect(String q, String status, String priority, String purok,
                                      String view, String month, Integer page, String sort, String direction) {
        UriComponentsBuilder query = UriComponentsBuilder.newInstance()
                .queryParamIfPresent("q", Optional.ofNullable(q).filter(value -> !value.isBlank()))
                .queryParamIfPresent("status", Optional.ofNullable(status).filter(value -> !value.isBlank()))
                .queryParamIfPresent("priority", Optional.ofNullable(priority).filter(value -> !value.isBlank()))
                .queryParamIfPresent("purok", Optional.ofNullable(purok).filter(value -> !value.isBlank()))
                .queryParamIfPresent("view", Optional.ofNullable(view).filter(value -> !value.isBlank()))
                .queryParamIfPresent("month", Optional.ofNullable(month).filter(value -> !value.isBlank()))
                .queryParamIfPresent("page", Optional.ofNullable(page).filter(value -> value > 0))
                .queryParamIfPresent("sort", Optional.ofNullable(sort).filter(value -> !value.isBlank()))
                .queryParamIfPresent("direction", Optional.ofNullable(direction).filter(value -> !value.isBlank()));
        String queryString = query.build().encode().getQuery();
        return "redirect:/tickets" + (queryString == null ? "" : "?" + queryString);
    }

    private void addNewTicketForm(Model model, TicketForm form) {
        form.setType(TicketType.STREETLIGHT);
        model.addAttribute("ticketForm", form);
        model.addAttribute("ticketTypes", TicketType.values());
        model.addAttribute("ticketPriorities", TicketPriority.values());
    }

    private Ticket findOwnedTicket(Long ticketId, Long accountId) {
        return ticketService.findOwnedTicket(ticketId, accountId)
                .filter(ticket -> ticket.getType() == TicketType.STREETLIGHT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Long authenticatedAccount(HttpSession session) {
        Object name = session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID);
        return name instanceof String contact && !contact.isBlank() && accountId instanceof Long id ? id : null;
    }

    private TicketStatus parseStatus(String value) {
        try {
            return value == null || value.isBlank() ? null : TicketStatus.valueOf(value);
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