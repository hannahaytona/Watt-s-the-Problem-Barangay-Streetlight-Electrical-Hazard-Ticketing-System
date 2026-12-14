package ph.barangay.wattstheproblem.web;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ph.barangay.wattstheproblem.settings.AppSettingService;
import ph.barangay.wattstheproblem.settings.SettingsForm;

@Controller
public class SettingsController {

    private final AppSettingService settings;

    public SettingsController(AppSettingService settings) {
        this.settings = settings;
    }

    @GetMapping("/settings")
    public String page(HttpSession session, Model model) {
        String contactName = authenticatedContactName(session);
        if (contactName == null) {
            return "redirect:/login";
        }
        preparePage(model, contactName, settings.getSettingsForm());
        return "workspace";
    }

    @PostMapping("/settings")
    public String save(@Valid @ModelAttribute("settingsForm") SettingsForm form,
                       BindingResult bindingResult, HttpSession session, Model model,
                       RedirectAttributes redirectAttributes) {
        String contactName = authenticatedContactName(session);
        if (contactName == null) {
            return "redirect:/login";
        }
        if (bindingResult.hasErrors()) {
            preparePage(model, contactName, form);
            return "workspace";
        }
        settings.save(form);
        redirectAttributes.addFlashAttribute("successMessage", "Settings saved");
        return "redirect:/settings";
    }

    @PostMapping("/settings/clear")
    public String clear(@RequestParam String settingKey, HttpSession session,
                        RedirectAttributes redirectAttributes) {
        if (authenticatedContactName(session) == null) {
            return "redirect:/login";
        }
        if (!AppSettingService.HOTLINE_NUMBER_KEY.equals(settingKey)
                && !AppSettingService.BATELEC_NUMBER_KEY.equals(settingKey)) {
            redirectAttributes.addFlashAttribute("errorMessage", "That number could not be cleared.");
            return "redirect:/settings";
        }
        settings.clearNumber(settingKey);
        redirectAttributes.addFlashAttribute("successMessage", "Settings saved");
        return "redirect:/settings";
    }

    private void preparePage(Model model, String contactName, SettingsForm form) {
        model.addAttribute("activePage", "settings");
        model.addAttribute("pageTitle", "Settings");
        model.addAttribute("contactName", contactName);
        model.addAttribute("ticketDetailPage", false);
        model.addAttribute("settingsForm", form);
    }

    private String authenticatedContactName(HttpSession session) {
        Object name = session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID);
        if (name instanceof String contactName && !contactName.isBlank() && accountId instanceof Long) {
            return contactName;
        }
        return null;
    }
}