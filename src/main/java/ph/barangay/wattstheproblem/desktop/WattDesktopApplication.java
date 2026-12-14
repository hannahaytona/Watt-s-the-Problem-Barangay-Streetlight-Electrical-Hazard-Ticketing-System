package ph.barangay.wattstheproblem.desktop;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import ph.barangay.wattstheproblem.WattstheProblemApplication;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Native desktop shell for the existing Spring Boot application.
 *
 * <p>The embedded server always binds to loopback on an OS-assigned port. The
 * JavaFX window shows a loading screen while the server starts, then replaces
 * it with a WebView pointed at the login page.</p>
 */
public final class WattDesktopApplication extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(WattDesktopApplication.class);

    private static final String WINDOW_TITLE = "Watt's the Problem?";
    private static final String LOGIN_PATH = "/login";
    private static final Duration SERVER_READY_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration PAGE_LOAD_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration READY_POLL_INTERVAL = Duration.ofMillis(150);
    private static final String NAVY = "#1C2B4D";
    private static final String YELLOW = "#FFC81A";
    private static final String LIGHT_TEXT = "#D7DEEB";

    private final AtomicBoolean shuttingDown = new AtomicBoolean(false);

    private Stage primaryStage;
    private volatile ConfigurableApplicationContext springContext;
    private boolean loginSceneShown;
    private boolean pageLoadSucceeded;
    private PauseTransition pageLoadWatchdog;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        configureStage(stage);
        stage.setScene(createLoadingScene());
        stage.show();
        LOG.info("Desktop window shown; starting the embedded Spring Boot server");

        Thread startupThread = new Thread(this::startServerAndShowLogin, "watt-spring-startup");
        startupThread.setDaemon(true);
        startupThread.start();
    }

    @Override
    public void stop() {
        if (shuttingDown.compareAndSet(false, true)) {
            stopSpringContext();
        }
    }

    private void configureStage(Stage stage) {
        stage.setTitle(WINDOW_TITLE);
        stage.setWidth(1366);
        stage.setHeight(768);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setResizable(true);
        stage.centerOnScreen();

        Image icon = loadWindowIcon();
        if (icon != null) {
            stage.getIcons().add(icon);
        }

        stage.setOnCloseRequest(event -> {
            event.consume();
            shutdownAndExit(0);
        });
    }

    private Image loadWindowIcon() {
        var stream = WattDesktopApplication.class.getResourceAsStream("/images/watt-icon.png");
        if (stream == null) {
            System.err.println("Window icon not found at /images/watt-icon.png");
            return null;
        }

        Image icon = new Image(stream);
        if (icon.isError()) {
            System.err.println("Window icon could not be loaded: " + icon.getException());
            return null;
        }
        return icon;
    }

    private Scene createLoadingScene() {
        SVGPath rays = new SVGPath();
        rays.setContent("M50 0V6M11 24L17 28M89 24L83 28M4 53H11M89 53H96");
        rays.setFill(Color.TRANSPARENT);
        rays.setStroke(Color.web(YELLOW));
        rays.setStrokeWidth(3.5);
        rays.setStrokeLineCap(StrokeLineCap.ROUND);

        SVGPath bulb = new SVGPath();
        bulb.setContent(
                "M50 8C32 8 18 22 18 40C18 51 24 60 33 66C37 69 39 73 39 78"
                        + "L61 78C61 73 63 69 67 66C76 60 82 51 82 40C82 22 68 8 50 8Z"
                        + "M39 84H61V89H39Z"
                        + "M43 93H57V98H43Z"
        );
        bulb.setFill(Color.web(YELLOW));

        DropShadow glow = new DropShadow();
        glow.setColor(Color.web(YELLOW, 0.35));
        glow.setRadius(28);
        glow.setSpread(0.18);
        bulb.setEffect(glow);

        Group bulbGroup = new Group(rays, bulb);
        StackPane bulbFrame = new StackPane(bulbGroup);
        bulbFrame.setPrefSize(112, 112);
        bulbFrame.setMinSize(112, 112);
        bulbFrame.setMaxSize(112, 112);

        Label label = new Label("Starting...");
        label.setTextFill(Color.web(LIGHT_TEXT));
        label.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 18));

        VBox content = new VBox(24, bulbFrame, label);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(32));

        StackPane root = new StackPane(content);
        root.setStyle("-fx-background-color: " + NAVY + ";");
        return new Scene(root);
    }

    private void startServerAndShowLogin() {
        try {
            LOG.info("Starting the embedded Spring Boot server...");
            ConfigurableApplicationContext context = new SpringApplicationBuilder(WattstheProblemApplication.class)
                    .headless(false)
                    .properties(
                            "server.port=0",
                            "server.address=127.0.0.1",
                            "spring.main.banner-mode=off"
                    )
                    .run();

            this.springContext = context;

            if (shuttingDown.get()) {
                stopSpringContext();
                return;
            }

            if (!(context instanceof ServletWebServerApplicationContext webContext)) {
                throw new IllegalStateException("The embedded application is not a servlet web application.");
            }

            int port = webContext.getWebServer().getPort();
            if (port <= 0) {
                throw new IllegalStateException("The embedded server did not report a valid port.");
            }

            String loginUrl = "http://127.0.0.1:" + port + LOGIN_PATH;
            LOG.info("Embedded server is listening on {}", loginUrl);

            awaitServerReady(loginUrl);
            LOG.info("Server readiness check passed; creating the WebView on the JavaFX Application Thread");

            if (shuttingDown.get()) {
                return;
            }

            Platform.runLater(() -> openLoginPage(loginUrl));
        } catch (Throwable error) {
            if (!shuttingDown.get()) {
                showErrorAndExit(error);
            }
        }
    }

    private void awaitServerReady(String loginUrl) throws IOException, InterruptedException {
        LOG.info("Waiting for the server to answer {} ...", loginUrl);
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(loginUrl))
                .timeout(Duration.ofSeconds(2))
                .GET()
                .build();

        Instant deadline = Instant.now().plus(SERVER_READY_TIMEOUT);
        while (Instant.now().isBefore(deadline)) {
            try {
                HttpResponse<Void> response = client.send(
                        request,
                        HttpResponse.BodyHandlers.discarding()
                );
                if (response.statusCode() == 200) {
                    LOG.info("Server readiness check returned HTTP 200 from {}", loginUrl);
                    return;
                }
                LOG.debug("Server readiness check returned HTTP {}", response.statusCode());
            } catch (IOException exception) {
                // The server may still be binding its port; keep polling until the deadline.
                LOG.debug("Server readiness check has not succeeded yet: {}", exception.toString());
            }
            Thread.sleep(READY_POLL_INTERVAL.toMillis());
        }

        throw new IllegalStateException(
                "The local web server did not respond at " + loginUrl + " within "
                        + SERVER_READY_TIMEOUT.toSeconds() + " seconds."
        );
    }

    private void openLoginPage(String loginUrl) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> openLoginPage(loginUrl));
            return;
        }
        if (shuttingDown.get()) {
            LOG.info("Skipping creation of the login WebView because shutdown has started");
            return;
        }

        if (!isClassAvailable("netscape.javascript.JSObject")) {
            LOG.warn("netscape.javascript.JSObject is not available on this JDK (jdk.jsobject is missing). "
                    + "JavaFX Web is running from the classpath, so page rendering is unaffected; "
                    + "only JavaScript-to-Java bridge calls are unavailable.");
        }

        try {
            LOG.info("Creating the WebView on the JavaFX Application Thread");
            WebView webView = new WebView();
            WebEngine engine = webView.getEngine();
            engine.setJavaScriptEnabled(true);
            LOG.info("WebView created; JavaScript is enabled");

            engine.setOnError(event -> LOG.error("WebEngine error: {}", event.getMessage()));

            engine.getLoadWorker().exceptionProperty().addListener((observable, oldError, newError) -> {
                if (newError != null) {
                    LOG.error("WebView load exception", newError);
                }
            });

            engine.getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
                LOG.info("WebView load state: {} -> {}", oldState, newState);
                if (newState == Worker.State.SUCCEEDED) {
                    pageLoadSucceeded = true;
                    stopPageLoadWatchdog();
                    LOG.info("WebView finished loading {}", engine.getLocation());
                } else if (newState == Worker.State.FAILED) {
                    Throwable exception = engine.getLoadWorker().getException();
                    LOG.error("WebView failed to load {} (state {}, progress {})",
                            loginUrl, newState, engine.getLoadWorker().getProgress(), exception);
                    if (!shuttingDown.get()) {
                        showPageLoadError(buildLoadFailureMessage(
                                "The login page could not be loaded.",
                                loginUrl,
                                engine.getLoadWorker(),
                                exception
                        ), exception);
                    }
                } else if (newState == Worker.State.CANCELLED) {
                    // A cancelled navigation is not necessarily an error (for example,
                    // the user clicked a link while the previous page was loading).
                    LOG.warn("WebView load of {} was cancelled; the page watchdog will "
                            + "report an error if no page ever finishes loading", loginUrl);
                }
            });

            LOG.info("Starting WebView load of {}", loginUrl);
            engine.load(loginUrl);
            LOG.info("WebView load started");

            // Do not wait for Worker.State.SUCCEEDED before showing the page. That
            // state waits for every subresource, including the remote Google Fonts
            // stylesheet, which can hang for a long time on a slow/blocked network.
            // Showing the WebView now lets the local login page render immediately.
            showLoginPage(webView, "WebView load started");
            startPageLoadWatchdog(webView, loginUrl);
        } catch (Throwable error) {
            LOG.error("Could not create or start the WebView", error);
            showPageLoadError(
                    buildLoadFailureMessage(
                            "The application could not create the login WebView.",
                            loginUrl,
                            null,
                            error
                    ),
                    error
            );
        }
    }

    private void showLoginPage(WebView webView, String reason) {
        if (shuttingDown.get() || loginSceneShown) {
            return;
        }

        loginSceneShown = true;
        stopPageLoadWatchdog();
        LOG.info("Displaying the login page in the desktop window ({})", reason);
        primaryStage.setScene(new Scene(webView));
        primaryStage.setTitle(WINDOW_TITLE);
        primaryStage.show();
        LOG.info("Login page displayed");
    }

    private void startPageLoadWatchdog(WebView webView, String loginUrl) {
        stopPageLoadWatchdog();
        pageLoadWatchdog = new PauseTransition(javafx.util.Duration.seconds(PAGE_LOAD_TIMEOUT.toSeconds()));
        pageLoadWatchdog.setOnFinished(event -> {
            if (shuttingDown.get() || pageLoadSucceeded) {
                return;
            }

            String pageTitle = null;
            Throwable titleError = null;
            try {
                pageTitle = webView.getEngine().getTitle();
            } catch (Throwable error) {
                titleError = error;
                LOG.debug("Could not read the WebView page title while checking the page load", error);
            }

            if (pageTitle != null && !pageTitle.isBlank()) {
                LOG.warn("WebView load has not reached SUCCEEDED, but the page title is '{}'; "
                        + "treating the login page as displayed", pageTitle);
                stopPageLoadWatchdog();
                return;
            }

            Worker<?> worker = webView.getEngine().getLoadWorker();
            Throwable failure = worker.getException() != null ? worker.getException() : titleError;
            String message = buildLoadFailureMessage(
                    "The login page did not finish loading within "
                            + PAGE_LOAD_TIMEOUT.toSeconds() + " seconds.",
                    loginUrl,
                    worker,
                    failure
            );
            LOG.error("Timed out waiting for the login page. State={}, progress={}, exception={}",
                    worker.getState(), worker.getProgress(), failure, failure);
            showPageLoadError(message, failure);
        });
        pageLoadWatchdog.play();
        LOG.info("Started a {} second watchdog for the login page load", PAGE_LOAD_TIMEOUT.toSeconds());
    }

    private void stopPageLoadWatchdog() {
        if (pageLoadWatchdog != null) {
            pageLoadWatchdog.stop();
            pageLoadWatchdog = null;
        }
    }

    private static String buildLoadFailureMessage(
            String headline,
            String loginUrl,
            Worker<?> worker,
            Throwable error
    ) {
        StringBuilder message = new StringBuilder(headline);
        message.append(System.lineSeparator()).append(System.lineSeparator());
        message.append("URL: ").append(loginUrl);
        if (worker != null) {
            message.append(System.lineSeparator())
                    .append("WebView state: ").append(worker.getState())
                    .append(System.lineSeparator())
                    .append("Progress: ").append(Math.round(worker.getProgress() * 100)).append('%');
        }
        if (error != null) {
            message.append(System.lineSeparator())
                    .append("Reason: ").append(describe(error));
        } else {
            message.append(System.lineSeparator())
                    .append("Reason: the page did not finish loading. "
                            + "Check that the local server is still running and responsive.");
        }
        return message.toString();
    }

    private static boolean isClassAvailable(String className) {
        try {
            Class.forName(className, false, WattDesktopApplication.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError exception) {
            return false;
        }
    }

    private void shutdownAndExit(int status) {
        if (!shuttingDown.compareAndSet(false, true)) {
            return;
        }

        stopSpringContext();
        Platform.exit();
        System.exit(status);
    }

    private void showErrorAndExit(Throwable error) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> showErrorAndExit(error));
            return;
        }

        showFatalError("Watt's the Problem? could not start.", describe(error), error);
    }

    private void showPageLoadError(String message, Throwable error) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> showPageLoadError(message, error));
            return;
        }

        showFatalError("The login page could not be loaded.", message, error);
    }

    private void showFatalError(String headerText, String detail, Throwable error) {
        if (!shuttingDown.compareAndSet(false, true)) {
            return;
        }

        if (error != null) {
            LOG.error("Desktop error: {}", detail, error);
        } else {
            LOG.error("Desktop error: {}", detail);
        }

        stopPageLoadWatchdog();
        stopSpringContext();

        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(WINDOW_TITLE);
        alert.setHeaderText(headerText);
        Label reason = new Label(detail);
        reason.setWrapText(true);
        reason.setMaxWidth(520);
        alert.getDialogPane().setContent(reason);
        if (primaryStage != null && primaryStage.isShowing()) {
            alert.initOwner(primaryStage);
        }
        alert.showAndWait();

        Platform.exit();
        System.exit(1);
    }

    private synchronized void stopSpringContext() {
        ConfigurableApplicationContext context = springContext;
        springContext = null;
        if (context != null) {
            try {
                context.close();
            } catch (RuntimeException exception) {
                System.err.println("The embedded server did not shut down cleanly.");
                exception.printStackTrace(System.err);
            }
        }
    }

    private static String describe(Throwable error) {
        Objects.requireNonNull(error, "error");
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }

        String message = root.getMessage();
        if (message == null || message.isBlank()) {
            message = root.getClass().getSimpleName();
        }
        return message;
    }
}
