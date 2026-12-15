package com.retroeditor.controller.update;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.service.AppLogger;
import com.retroeditor.service.update.InstallationInfo;
import com.retroeditor.service.update.ReleaseInfo;
import com.retroeditor.service.update.UpdateCheckResult;
import com.retroeditor.service.update.UpdateCheckService;
import com.retroeditor.service.update.UpdatePolicy;
import com.retroeditor.service.update.UpdatePreferences;
import com.retroeditor.util.AppInfo;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.text.MessageFormat;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Comprobación de actualizaciones desde la interfaz: al arrancar (en segundo
 * plano y sin molestar si falla) y desde Ayuda &gt; Buscar actualizaciones.
 * La consulta de red nunca corre en el hilo de JavaFX.
 */
public class UpdateController {

    private static final String LOG_TAG = "UPDATE";

    private final UpdateCheckService checkService;
    private final ConfigModel configModel;
    private final Runnable saveConfig;
    private final Supplier<Window> owner;
    private final Consumer<String> openUrl;
    private final Supplier<InstallationInfo> installation;
    private final Clock clock;
    private final AtomicBoolean checking = new AtomicBoolean(false);

    private ResourceBundle bundle;

    public UpdateController(ConfigModel configModel,
                            Runnable saveConfig,
                            Supplier<Window> owner,
                            Consumer<String> openUrl) {
        this(new UpdateCheckService(), configModel, saveConfig, owner, openUrl,
             InstallationInfo::current, Clock.systemUTC());
    }

    UpdateController(UpdateCheckService checkService,
                     ConfigModel configModel,
                     Runnable saveConfig,
                     Supplier<Window> owner,
                     Consumer<String> openUrl,
                     Supplier<InstallationInfo> installation,
                     Clock clock) {
        this.checkService = checkService;
        this.configModel = configModel;
        this.saveConfig = saveConfig;
        this.owner = owner;
        this.openUrl = openUrl;
        this.installation = installation;
        this.clock = clock;
    }

    public void setBundle(ResourceBundle bundle) {
        this.bundle = bundle;
    }

    /** Comprobación automática: como mucho una vez al día y solo avisa si hay algo nuevo. */
    public void checkOnStartup() {
        UpdatePreferences preferences = UpdatePreferences.load(configModel);
        if (!UpdatePolicy.shouldCheckOnStartup(installation.get(), preferences, clock.instant())) {
            return;
        }
        runCheck(result -> {
            if (result instanceof UpdateCheckResult.Failed failed) {
                AppLogger.logConsole(LOG_TAG, "Comprobación al iniciar sin resultado: "
                    + failed.reason() + " (" + failed.detail() + ")");
                return;
            }
            UpdatePreferences current = recordSuccessfulCheck();
            if (UpdatePolicy.shouldNotifyOnStartup(result, current)
                    && result instanceof UpdateCheckResult.Available available) {
                showAvailable(available);
            }
        });
    }

    /** Comprobación pedida por el usuario: siempre muestra el resultado. */
    public void checkManually() {
        runCheck(result -> {
            if (result instanceof UpdateCheckResult.Available available) {
                recordSuccessfulCheck();
                showAvailable(available);
            } else if (result instanceof UpdateCheckResult.UpToDate upToDate) {
                recordSuccessfulCheck();
                showInfo(Alert.AlertType.INFORMATION,
                    msg("update.upToDate.header", "Samaruc está actualizado."),
                    msgFmt("update.upToDate.content", "Tienes la versión {0}, la última publicada.",
                        upToDate.current().toString()));
            } else if (result instanceof UpdateCheckResult.Failed failed) {
                AppLogger.logConsole(LOG_TAG, "Comprobación fallida: " + failed.reason() + " (" + failed.detail() + ")");
                showInfo(Alert.AlertType.WARNING,
                    msg("update.failed.header", "No se ha podido comprobar si hay actualizaciones."),
                    failureText(failed.reason()));
            }
        });
    }

    private void runCheck(Consumer<UpdateCheckResult> onFxThread) {
        if (!checking.compareAndSet(false, true)) {
            return;
        }
        String installed = AppInfo.getVersion();
        Thread worker = new Thread(() -> {
            UpdateCheckResult result;
            try {
                result = checkService.check(installed);
            } catch (RuntimeException ex) {
                result = new UpdateCheckResult.Failed(UpdateCheckResult.Reason.INVALID_RESPONSE,
                    String.valueOf(ex.getMessage()));
            }
            UpdateCheckResult finalResult = result;
            Platform.runLater(() -> {
                checking.set(false);
                onFxThread.accept(finalResult);
            });
        }, "samaruc-update-check");
        worker.setDaemon(true);
        worker.start();
    }

    private UpdatePreferences recordSuccessfulCheck() {
        UpdatePreferences updated = UpdatePreferences.load(configModel).withLastCheck(clock.instant());
        updated.store(configModel);
        saveConfig.run();
        return updated;
    }

    private void showAvailable(UpdateCheckResult.Available available) {
        ReleaseInfo release = available.release();

        Label summary = new Label(publishedText(release));
        summary.setWrapText(true);

        TextArea notes = new TextArea(release.notes().isBlank()
            ? msg("update.available.noNotes", "Esta versión no incluye notas.")
            : release.notes().strip());
        notes.setEditable(false);
        notes.setWrapText(true);
        notes.setPrefRowCount(12);
        notes.setPrefColumnCount(60);
        VBox.setVgrow(notes, Priority.ALWAYS);

        VBox content = new VBox(8, summary,
            new Label(msg("update.available.notes", "Novedades:")), notes);

        ButtonType web = new ButtonType(msg("update.button.web", "Ver en la web"), ButtonBar.ButtonData.OK_DONE);
        ButtonType skip = new ButtonType(msg("update.button.skip", "Omitir esta versión"), ButtonBar.ButtonData.OTHER);
        ButtonType later = new ButtonType(msg("update.button.later", "Más tarde"), ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner.get());
        alert.setTitle(msg("update.title", "Actualizaciones de Samaruc"));
        alert.setHeaderText(msgFmt("update.available.header", "Samaruc {0} está disponible (tienes la {1}).",
            release.version().toString(), available.current().toString()));
        alert.getDialogPane().setContent(content);
        alert.setResizable(true);
        alert.getButtonTypes().setAll(web, skip, later);

        ButtonType choice = alert.showAndWait().orElse(later);
        if (choice == web) {
            openUrl.accept(release.htmlUrl().toString());
        } else if (choice == skip) {
            UpdatePreferences.load(configModel).withSkippedVersion(release.version()).store(configModel);
            saveConfig.run();
            AppLogger.logConsole(LOG_TAG, "Versión omitida: " + release.version());
        }
    }

    private String publishedText(ReleaseInfo release) {
        return release.publishedAt()
            .map(instant -> DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                .withLocale(locale())
                .format(instant.atZone(ZoneId.systemDefault())))
            .map(date -> msgFmt("update.available.published", "Publicada el {0}.", date))
            .orElse("");
    }

    private String failureText(UpdateCheckResult.Reason reason) {
        return switch (reason) {
            case NETWORK -> msg("update.failed.network",
                "No se ha podido conectar con GitHub. Revisa la conexión a Internet.");
            case RATE_LIMITED -> msg("update.failed.rateLimited",
                "GitHub ha limitado las consultas por un tiempo. Vuelve a intentarlo más tarde.");
            case NOT_FOUND -> msg("update.failed.notFound", "Todavía no hay versiones publicadas.");
            case HTTP_ERROR -> msg("update.failed.httpError", "GitHub ha respondido con un error.");
            case INVALID_RESPONSE -> msg("update.failed.invalidResponse", "La respuesta de GitHub no es válida.");
            case CURRENT_VERSION_UNKNOWN -> msg("update.failed.unknownVersion",
                "No se conoce la versión instalada (¿es una versión de desarrollo?).");
        };
    }

    private void showInfo(Alert.AlertType type, String header, String content) {
        Alert alert = new Alert(type);
        alert.initOwner(owner.get());
        alert.setTitle(msg("update.title", "Actualizaciones de Samaruc"));
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private Locale locale() {
        return bundle != null ? bundle.getLocale() : Locale.getDefault();
    }

    private String msg(String key, String fallback) {
        if (bundle == null || !bundle.containsKey(key)) return fallback;
        return bundle.getString(key);
    }

    private String msgFmt(String key, String fallback, Object... args) {
        return new MessageFormat(msg(key, fallback), locale()).format(args);
    }
}
