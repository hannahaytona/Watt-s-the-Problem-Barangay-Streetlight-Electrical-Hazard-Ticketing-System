package ph.barangay.wattstheproblem.settings;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AppSettingService implements ApplicationRunner {

    public static final String HOTLINE_LABEL_KEY = "hotline_label";
    public static final String HOTLINE_NUMBER_KEY = "hotline_number";
    public static final String BATELEC_NUMBER_KEY = "batelec_number";
    public static final String DEFAULT_HOTLINE_LABEL = "Emergency hotline";

    private final AppSettingRepository repository;

    public AppSettingService(AppSettingRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        initializeDefaults();
    }

    @Transactional
    public void initializeDefaults() {
        saveIfMissing(HOTLINE_LABEL_KEY, DEFAULT_HOTLINE_LABEL);
        saveIfMissing(HOTLINE_NUMBER_KEY, "");
        saveIfMissing(BATELEC_NUMBER_KEY, "");
    }

    @Transactional(readOnly = true)
    public EmergencyContacts getEmergencyContacts() {
        Map<String, String> values = repository.findAll().stream()
                .collect(Collectors.toMap(AppSetting::getKey, AppSetting::getValue));
        return new EmergencyContacts(
                values.getOrDefault(HOTLINE_LABEL_KEY, DEFAULT_HOTLINE_LABEL),
                values.getOrDefault(HOTLINE_NUMBER_KEY, ""),
                values.getOrDefault(BATELEC_NUMBER_KEY, "")
        );
    }

    @Transactional(readOnly = true)
    public SettingsForm getSettingsForm() {
        EmergencyContacts contacts = getEmergencyContacts();
        SettingsForm form = new SettingsForm();
        form.setHotlineLabel(contacts.hotlineLabel());
        form.setHotlineNumber(contacts.hotlineNumber());
        form.setBatelecNumber(contacts.batelecNumber());
        return form;
    }

    @Transactional
    public void save(SettingsForm form) {
        saveValue(HOTLINE_LABEL_KEY, form.getHotlineLabel());
        saveValue(HOTLINE_NUMBER_KEY, form.getHotlineNumber());
        saveValue(BATELEC_NUMBER_KEY, form.getBatelecNumber());
    }

    @Transactional
    public void clearNumber(String key) {
        if (HOTLINE_NUMBER_KEY.equals(key) || BATELEC_NUMBER_KEY.equals(key)) {
            repository.deleteById(key);
        }
    }

    private void saveIfMissing(String key, String value) {
        if (!repository.existsById(key)) {
            repository.save(new AppSetting(key, value));
        }
    }

    private void saveValue(String key, String value) {
        AppSetting setting = repository.findById(key).orElseGet(() -> new AppSetting(key, ""));
        setting.setValue(value == null ? "" : value.trim());
        repository.save(setting);
    }
}