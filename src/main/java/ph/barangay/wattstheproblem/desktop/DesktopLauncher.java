package ph.barangay.wattstheproblem.desktop;

import javafx.application.Application;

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
        Application.launch(WattDesktopApplication.class, args);
    }
}
