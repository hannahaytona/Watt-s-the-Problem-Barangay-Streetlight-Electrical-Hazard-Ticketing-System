package ph.barangay.wattstheproblem.desktop;

import javafx.application.Application;
import org.springframework.boot.SpringApplication;
import ph.barangay.wattstheproblem.WattstheProblemApplication;

import java.util.Arrays;

/**
 * Launcher for the desktop build.
 *
 * <p>The JavaFX launcher refuses to start when a class that extends
 * {@link Application} is used as the main class directly from the classpath.
 * Keeping a separate launcher class avoids that restriction and also keeps the
 * JavaFX runtime out of the Spring Boot application class.</p>
 */
public final class DesktopLauncher {

    private DesktopLauncher() {
    }

    public static void main(String[] args) {
        if (isWebProfileActive(args)) {
            SpringApplication.run(WattstheProblemApplication.class, args);
            return;
        }
        Application.launch(WattDesktopApplication.class, args);
    }

    private static boolean isWebProfileActive(String[] args) {
        String activeProfiles = Arrays.stream(args)
                .filter(argument -> argument.startsWith("--spring.profiles.active="))
                .map(argument -> argument.substring("--spring.profiles.active=".length()))
                .reduce((first, second) -> second)
                .orElse(null);
        if (activeProfiles == null) {
            activeProfiles = System.getProperty("spring.profiles.active");
        }
        if (activeProfiles == null) {
            activeProfiles = System.getenv("SPRING_PROFILES_ACTIVE");
        }
        if (activeProfiles == null) {
            return false;
        }
        return Arrays.stream(activeProfiles.split(","))
                .map(String::trim)
                .anyMatch("web"::equals);
    }
}
