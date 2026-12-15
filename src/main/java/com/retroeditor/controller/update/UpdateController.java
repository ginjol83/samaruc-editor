package com.retroeditor.controller.update;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.service.AppLogger;
import com.retroeditor.service.update.InstallationInfo;
import com.retroeditor.service.update.ReleaseAsset;
import com.retroeditor.service.update.ReleaseInfo;
import com.retroeditor.service.update.UpdateCheckResult;
import com.retroeditor.service.update.UpdateCheckService;
import com.retroeditor.service.update.UpdateDownloadService;
import com.retroeditor.service.update.UpdateDownloadService.DownloadResult;
import com.retroeditor.service.update.UpdateInstaller;
import com.retroeditor.service.update.UpdatePolicy;
import com.retroeditor.service.update.UpdatePreferences;
import com.retroeditor.util.AppInfo;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.text.MessageFormat;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Comprobación de actualizaciones desde la interfaz: al arrancar (en segundo
 * plano y sin molestar si falla) y desde Ayuda &gt; Buscar actualizaciones.
 * En una instalación de Windows ofrece además descargar el MSI, verificarlo y
 * cerrar Samaruc para instalarlo. La red nunca se usa desde el hilo de JavaFX.
 */
public class UpdateController {

    private static final String LOG_TAG = "UPDATE";
    private static final double MEGABYTE = 1024.0 * 1024.0;

    /** Lo que el control de actualizaciones necesita de la ventana principal para cerrarla. */
    public interface AppExit {
        /** Hay pestañas con cambios sin guardar. */
        boolean hasUnsavedChanges();

        /** Guarda todas las pestañas (como Archivo &gt; Guardar todo). */
        void saveAll();

        /** Las mismas comprobaciones que al cerrar la ventana; {@code false} si el usuario cancela. */
        boolean confirmExit();

        /** Cierra Samaruc de forma ordenada. */
        void exit();
    }

    private final UpdateCheckService checkService;
    private final UpdateDownloadService downloadService;
    private final UpdateInstaller installer;
    private final AppExit appExit;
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
                            Consumer<String> openUrl,
                            AppExit appExit) {
        this.checkService = new UpdateCheckService();
        this.downloadService = new UpdateDownloadService(AppInfo.getVersion());
        this.installer = new UpdateInstaller();
        this.appExit = appExit;
        this.configModel = configModel;
        this.saveConfig = saveConfig;
        this.owner = owner;
        this.openUrl = openUrl;
        this.installation = InstallationInfo::current;
        this.clock = Clock.systemUTC();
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
                AppLogger.logConsole(LOG_TAG, msgFmt("update.log.startupFailed", "Comprobación al iniciar sin resultado: {0} ({1})",
                    failed.reason().toString(), failed.detail()));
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
                AppLogger.logConsole(LOG_TAG, msgFmt("update.log.checkFailed", "Comprobación fallida: {0} ({1})",
                    failed.reason().toString(), failed.detail()));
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

        Optional<ReleaseAsset> installable = installableAsset(release);
        ButtonType install = new ButtonType(msg("update.button.install", "Actualizar ahora"), ButtonBar.ButtonData.OK_DONE);
        ButtonType web = new ButtonType(msg("update.button.web", "Ver en la web"),
            installable.isPresent() ? ButtonBar.ButtonData.HELP : ButtonBar.ButtonData.OK_DONE);
        ButtonType skip = new ButtonType(msg("update.button.skip", "Omitir esta versión"), ButtonBar.ButtonData.OTHER);
        ButtonType later = new ButtonType(msg("update.button.later", "Más tarde"), ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner.get());
        alert.setTitle(msg("update.title", "Actualizaciones de Samaruc"));
        alert.setHeaderText(msgFmt("update.available.header", "Samaruc {0} está disponible (tienes la {1}).",
            release.version().toString(), available.current().toString()));
        alert.getDialogPane().setContent(content);
        alert.setResizable(true);
        if (installable.isPresent()) {
            alert.getButtonTypes().setAll(install, web, skip, later);
        } else {
            alert.getButtonTypes().setAll(web, skip, later);
        }

        ButtonType choice = alert.showAndWait().orElse(later);
        if (choice == install && installable.isPresent()) {
            download(release, installable.get());
        } else if (choice == web) {
            openUrl.accept(release.htmlUrl().toString());
        } else if (choice == skip) {
            UpdatePreferences.load(configModel).withSkippedVersion(release.version()).store(configModel);
            saveConfig.run();
            AppLogger.logConsole(LOG_TAG, msgFmt("update.log.skipped", "Versión omitida: {0}", release.version().toString()));
        }
    }

    /** El MSI se ofrece solo si Samaruc se instaló con él y la release publica su SHA-256. */
    private Optional<ReleaseAsset> installableAsset(ReleaseInfo release) {
        if (!installation.get().canInstallUpdates()) {
            return Optional.empty();
        }
        return release.windowsInstaller().filter(asset -> asset.sha256().isPresent());
    }

    private void download(ReleaseInfo release, ReleaseAsset asset) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicReference<long[]> pendingProgress = new AtomicReference<>();

        Label status = new Label(msgFmt("update.download.header", "Descargando Samaruc {0}...",
            release.version().toString()));
        ProgressBar bar = new ProgressBar(0);
        bar.setMaxWidth(Double.MAX_VALUE);
        Label amount = new Label(" ");
        Button cancel = new Button(msg("update.download.cancel", "Cancelar"));
        cancel.setCancelButton(true);
        HBox buttons = new HBox(cancel);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        VBox root = new VBox(10, status, bar, amount, buttons);
        root.setPadding(new Insets(16));
        root.setPrefWidth(420);

        Stage stage = new Stage();
        Window ownerWindow = owner.get();
        if (ownerWindow != null) {
            stage.initOwner(ownerWindow);
            stage.initModality(Modality.WINDOW_MODAL);
            if (ownerWindow instanceof Stage ownerStage) {
                stage.getIcons().setAll(ownerStage.getIcons());
            }
        }
        stage.setTitle(msg("update.title", "Actualizaciones de Samaruc"));
        stage.setResizable(false);
        stage.setScene(new Scene(root));
        cancel.setOnAction(event -> {
            cancelled.set(true);
            cancel.setDisable(true);
        });
        stage.setOnCloseRequest(event -> {
            cancelled.set(true);
            cancel.setDisable(true);
            event.consume();
        });
        stage.show();

        Thread worker = new Thread(() -> {
            DownloadResult result = downloadService.download(asset, UpdateDownloadService.defaultDownloadDir(),
                (done, total) -> {
                    // Solo se encola una actualización de la interfaz a la vez.
                    if (pendingProgress.getAndSet(new long[] {done, total}) == null) {
                        Platform.runLater(() -> {
                            long[] latest = pendingProgress.getAndSet(null);
                            if (latest != null) {
                                showProgress(bar, amount, latest[0], latest[1]);
                            }
                        });
                    }
                },
                cancelled::get);
            Platform.runLater(() -> {
                stage.hide();
                onDownloadFinished(release, result);
            });
        }, "samaruc-update-download");
        worker.setDaemon(true);
        worker.start();
    }

    private void showProgress(ProgressBar bar, Label amount, long done, long total) {
        if (total > 0) {
            bar.setProgress(Math.min(1.0, (double) done / total));
            amount.setText(msgFmt("update.download.progress", "{0} de {1} MB",
                String.format(locale(), "%.1f", done / MEGABYTE),
                String.format(locale(), "%.1f", total / MEGABYTE)));
        } else {
            bar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
            amount.setText(msgFmt("update.download.progressUnknown", "{0} MB",
                String.format(locale(), "%.1f", done / MEGABYTE)));
        }
    }

    private void onDownloadFinished(ReleaseInfo release, DownloadResult result) {
        if (result instanceof DownloadResult.Downloaded downloaded) {
            AppLogger.logConsole(LOG_TAG, msgFmt("update.log.downloaded", "Instalador descargado y verificado: {0}", downloaded.file().toString()));
            confirmAndInstall(release, downloaded.file());
        } else if (result instanceof DownloadResult.Cancelled) {
            AppLogger.logConsole(LOG_TAG, msg("update.log.cancelled", "Descarga cancelada por el usuario"));
        } else if (result instanceof DownloadResult.Failed failed) {
            AppLogger.logConsole(LOG_TAG, msgFmt("update.log.downloadFailed", "Descarga fallida: {0} ({1})",
                failed.reason().toString(), failed.detail()));
            showInfo(Alert.AlertType.ERROR,
                msg("update.download.failed.header", "No se ha podido descargar la actualización."),
                downloadFailureText(failed));
        }
    }

    private void confirmAndInstall(ReleaseInfo release, Path msi) {
        ButtonType installNow = new ButtonType(msg("update.button.installNow", "Instalar y cerrar Samaruc"),
            ButtonBar.ButtonData.OK_DONE);
        ButtonType later = new ButtonType(msg("update.button.later", "Más tarde"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(owner.get());
        confirm.setTitle(msg("update.title", "Actualizaciones de Samaruc"));
        confirm.setHeaderText(msgFmt("update.install.header", "La actualización a Samaruc {0} está lista.",
            release.version().toString()));
        confirm.setContentText(msg("update.install.content",
            "Samaruc se cerrará para instalar la nueva versión. Windows puede pedir permiso de administrador. "
                + "Cuando termine, vuelve a abrir Samaruc."));
        confirm.getButtonTypes().setAll(installNow, later);
        if (confirm.showAndWait().orElse(later) != installNow) {
            return;
        }
        if (!readyToExit()) {
            return;
        }

        UpdateInstaller.Result launched = installer.launch(msi, ProcessHandle.current().pid());
        if (launched instanceof UpdateInstaller.Result.Started started) {
            AppLogger.logConsole(LOG_TAG, msgFmt("update.log.launched", "Instalación de {0} lanzada; registro de msiexec en {1}",
                release.version().toString(), started.log().toString()));
            appExit.exit();
        } else if (launched instanceof UpdateInstaller.Result.Failed failed) {
            AppLogger.logConsole(LOG_TAG, msgFmt("update.log.launchFailed", "No se pudo lanzar la instalación: {0}", failed.detail()));
            showInfo(Alert.AlertType.ERROR,
                msg("update.install.failed.header", "No se ha podido iniciar la instalación."),
                msgFmt("update.install.failed.content",
                    "Samaruc sigue abierto. Puedes instalar a mano el fichero {0}", msi.toString()));
        }
    }

    /** Guarda lo pendiente (si el usuario quiere) y pasa las comprobaciones de cierre. */
    private boolean readyToExit() {
        if (appExit.hasUnsavedChanges()) {
            ButtonType saveAll = new ButtonType(msg("update.button.saveAll", "Guardar todo y continuar"),
                ButtonBar.ButtonData.OK_DONE);
            ButtonType cancel = new ButtonType(msg("update.download.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
            Alert ask = new Alert(Alert.AlertType.WARNING);
            ask.initOwner(owner.get());
            ask.setTitle(msg("update.title", "Actualizaciones de Samaruc"));
            ask.setHeaderText(msg("update.unsaved.header", "Hay archivos sin guardar."));
            ask.setContentText(msg("update.unsaved.content", "Guárdalos antes de actualizar para no perder cambios."));
            ask.getButtonTypes().setAll(saveAll, cancel);
            if (ask.showAndWait().orElse(cancel) != saveAll) {
                return false;
            }
            appExit.saveAll();
            if (appExit.hasUnsavedChanges()) {
                showInfo(Alert.AlertType.WARNING,
                    msg("update.unsaved.header", "Hay archivos sin guardar."),
                    msg("update.unsaved.stillDirty", "Algunos archivos siguen sin guardar. Guárdalos y vuelve a intentarlo."));
                return false;
            }
        }
        return appExit.confirmExit();
    }

    private String downloadFailureText(DownloadResult.Failed failed) {
        return switch (failed.reason()) {
            case NO_CHECKSUM -> msg("update.download.failed.noChecksum",
                "La versión publicada no incluye la huella SHA-256 del instalador y no se puede comprobar. Descárgala desde la web.");
            case INVALID_ASSET -> msg("update.download.failed.invalidAsset", "El nombre del instalador publicado no es válido.");
            case NO_SPACE -> msgFmt("update.download.failed.noSpace", "No hay espacio suficiente en el disco ({0}).",
                failed.detail());
            case NETWORK -> msg("update.download.failed.network",
                "Se ha perdido la conexión durante la descarga. Vuelve a intentarlo.");
            case HTTP_ERROR -> msgFmt("update.download.failed.httpError",
                "GitHub ha respondido con un error al descargar ({0}).", failed.detail());
            case SIZE_MISMATCH -> msg("update.download.failed.sizeMismatch",
                "El fichero descargado está incompleto. Vuelve a intentarlo.");
            case CHECKSUM_MISMATCH -> msg("update.download.failed.checksum",
                "El fichero descargado no coincide con el publicado y se ha borrado. Vuelve a intentarlo; si se repite, descárgalo desde la web.");
            case IO -> msgFmt("update.download.failed.io", "No se ha podido guardar el instalador: {0}", failed.detail());
        };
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
