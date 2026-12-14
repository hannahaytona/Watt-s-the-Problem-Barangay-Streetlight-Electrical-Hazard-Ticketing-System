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
import ph.barangay.wattstheproblem.referral.FollowUpForm;
import ph.barangay.wattstheproblem.referral.FollowUpRow;
import ph.barangay.wattstheproblem.referral.Referral;
import ph.barangay.wattstheproblem.referral.ReferralRow;
import ph.barangay.wattstheproblem.referral.ReferralService;
import ph.barangay.wattstheproblem.referral.ReferralStatus;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Controller
public class ReferralController {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    private final ReferralService referralService;
    private final ZoneId zoneId = ZoneId.systemDefault();

    public ReferralController(ReferralService referralService) {
        this.referralService = referralService;
    }

    @GetMapping("/referrals")
    public String list(@RequestParam(required = false) Long id,
                       @RequestParam(required = false) String q,
                       HttpSession session, Model model) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        populateModel(model, session, accountId, id, q, new FollowUpForm());
        return "workspace";
    }

    @PostMapping("/referrals/{referralId}/follow-up")
    public String addFollowUp(@PathVariable Long referralId,
                              @Valid @ModelAttribute("followUpForm") FollowUpForm form,
                              BindingResult bindingResult,
                              HttpSession session, Model model,
                              RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        if (!bindingResult.hasErrors()) {
            try {
                referralService.addFollowUp(referralId, accountId, form);
                redirectAttributes.addFlashAttribute("successMessage", "Follow-up recorded.");
                return "redirect:/referrals?id=" + referralId;
            } catch (NoSuchElementException exception) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
        }
        populateModel(model, session, accountId, referralId, null, form);
        model.addAttribute("followUpModalOpen", true);
        return "workspace";
    }

    @PostMapping("/referrals/{referralId}/resolve")
    public String resolve(@PathVariable Long referralId, HttpSession session,
                          RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        try {
            Referral referral = referralService.findOwned(referralId, accountId)
                    .orElseThrow(() -> new NoSuchElementException("Referral not found"));
            referralService.resolve(referralId, accountId);
            redirectAttributes.addFlashAttribute("successMessage",
                    referral.getReferralNo() + " resolved and hazard marked resolved.");
        } catch (NoSuchElementException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return "redirect:/referrals?id=" + referralId;
    }

    private void populateModel(Model model, HttpSession session, Long accountId,
                               Long selectedId, String q, FollowUpForm followUpForm) {
        String query = q == null || q.isBlank() ? "" : q.trim();
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        Instant now = Instant.now();

        List<Referral> allReferrals = referralService.listForOwner(accountId);
        List<Referral> filtered = allReferrals.stream()
                .filter(referral -> matches(referral, normalizedQuery))
                .toList();

        List<ReferralRow> rows = filtered.stream()
                .map(referral -> ReferralRow.from(referral, ReferralStatus.of(referral, now)))
                .toList();

        Referral selected = null;
        if (selectedId != null) {
            selected = allReferrals.stream()
                    .filter(referral -> referral.getId().equals(selectedId))
                    .findFirst()
                    .orElse(null);
        } else if (!filtered.isEmpty()) {
            selected = filtered.get(0);
        }

        model.addAttribute("activePage", "referrals");
        model.addAttribute("pageTitle", "BATELEC Referrals");
        model.addAttribute("contactName", session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME));
        model.addAttribute("referralRows", rows);
        model.addAttribute("referralQuery", query);
        model.addAttribute("referralTotal", filtered.size());
        model.addAttribute("selectedReferral", selected);

        if (selected != null) {
            ReferralStatus status = ReferralStatus.of(selected, now);
            Instant dueAt = selected.getReferredAt().plusSeconds(2 * 24 * 60 * 60);
            model.addAttribute("selectedReferralStatus", status);
            model.addAttribute("selectedReferralStatusKey", status.getKey());
            model.addAttribute("selectedReferralStatusLabel", status.getLabel());
            model.addAttribute("selectedReferralDate",
                    DATE_FORMAT.format(selected.getReferredAt().atZone(zoneId)));
            model.addAttribute("selectedReferralDueDate", DATE_FORMAT.format(dueAt.atZone(zoneId)));
            model.addAttribute("selectedReferralStatusLine", statusLine(selected, status));
            model.addAttribute("selectedHazard", selected.getTicket());
            model.addAttribute("selectedReferralLocation", locationOf(selected));
            model.addAttribute("selectedReferralFollowUps", referralService.followUps(selected.getId(), accountId)
                    .stream()
                    .map(followUp -> FollowUpRow.from(followUp, zoneId))
                    .toList());
        }

        if (followUpForm == null) {
            followUpForm = new FollowUpForm();
        }
        model.addAttribute("followUpForm", followUpForm);
    }

    private boolean matches(Referral referral, String query) {
        if (query.isEmpty()) {
            return true;
        }
        String title = referral.getTicket().getTitle().toLowerCase(Locale.ROOT);
        String purok = referral.getTicket().getPurok().toLowerCase(Locale.ROOT);
        String referralNo = referral.getReferralNo().toLowerCase(Locale.ROOT);
        return title.contains(query) || purok.contains(query) || referralNo.contains(query);
    }

    private String locationOf(Referral referral) {
        String exactLocation = referral.getTicket().getExactLocation();
        return exactLocation == null || exactLocation.isBlank()
                ? referral.getTicket().getPurok() : exactLocation;
    }

    private String statusLine(Referral referral, ReferralStatus status) {
        return switch (status) {
            case RESOLVED -> "Resolved on "
                    + DATE_FORMAT.format(referral.getResolvedAt().atZone(zoneId)) + ".";
            case OVERDUE -> "Follow-up overdue. Contact BATELEC for an update.";
            case REFERRED -> "Awaiting BATELEC follow-up. Due "
                    + DATE_FORMAT.format(referral.getReferredAt().plusSeconds(2 * 24 * 60 * 60)
                    .atZone(zoneId)) + ".";
        };
    }

    private Long authenticatedAccount(HttpSession session) {
        Object name = session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID);
        return name instanceof String contact && !contact.isBlank() && accountId instanceof Long id ? id : null;
    }
}
