package ph.barangay.wattstheproblem.web;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import ph.barangay.wattstheproblem.settings.AppSettingService;

@ControllerAdvice(assignableTypes = HazardController.class)
public class EmergencyContactsAdvice {

    private final AppSettingService settings;

    public EmergencyContactsAdvice(AppSettingService settings) {
        this.settings = settings;
    }

    @ModelAttribute
    public void addEmergencyContacts(Model model) {
        model.addAttribute("emergencyContacts", settings.getEmergencyContacts());
    }
}