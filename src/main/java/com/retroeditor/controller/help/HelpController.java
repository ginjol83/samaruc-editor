package com.retroeditor.controller.help;

import java.net.URI;
import java.util.Optional;
import java.util.ResourceBundle;

import com.retroeditor.service.AppLogger;
import com.retroeditor.service.HelpDocumentService;
import com.retroeditor.service.UserActionMonitor;
import com.retroeditor.util.AppInfo;
import com.retroeditor.util.SystemBrowser;

/**
 * Menú Ayuda. Los manuales y la documentación de las toolchains se abren en el navegador del
 * sistema (antes, en ventanas WebView).
 */
public class HelpController {

    private final HelpDocumentService helpDocuments = new HelpDocumentService(AppInfo.getVersion());
    private ResourceBundle bundle;

    public void setBundle(ResourceBundle bundle) {
        this.bundle = bundle;
    }

    private String msg(String key, String fallback) {
        if (bundle == null || !bundle.containsKey(key)) return fallback;
        return bundle.getString(key);
    }
    /**
     * Muestra una ventana emergente con los créditos de la aplicación.
     */
    public void onShowCredits() {
        UserActionMonitor.creditsShown();
        
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);

        alert.setTitle      (msg("menu.help.credits", "Créditos"));
        alert.setHeaderText ("Samaru C Retro Editor v" + AppInfo.getVersion());
        alert.setContentText("Desarrollado por Andres Gimenez © 2025\n\n¡Gracias por usar Samaru C Retro Editor!");
        alert.showAndWait   ();
    }
    
    /**
     * Abre el manual de usuario HTML en el navegador del sistema.
     */
    public void onOpenManual() {
        UserActionMonitor.manualOpened();
        openHelpDocument(
            "/manual.html",
            msg("menu.help.manual", "Manual de usuario"),
            msg("help.manual.fallback", "Manual no disponible"),
            null
        );
    }

    /**
     * Abre el manual de usuario directamente en la sección de atajos de teclado.
     */
    public void onOpenKeyboardShortcuts() {
        UserActionMonitor.keyboardShortcutsOpened();
        openHelpDocument(
            "/manual.html",
            msg("menu.help.keyboardShortcuts", "Atajos de teclado"),
            msg("help.shortcuts.fallback", "Atajos de teclado no disponibles"),
            "atajos-teclado"
        );
    }

    /**
     * Abre el manual de BASIC (inclusiones y rangos de numeracion) en el navegador del sistema.
     */
    public void onOpenBasicManual() {
        UserActionMonitor.basicManualOpened();
        openHelpDocument(
            "/manual-basic.html",
            msg("menu.help.basicManual", "Manual de BASIC"),
            msg("help.basicManual.fallback", "Manual de BASIC no disponible"),
            null
        );
    }

    /**
     * Abre las licencias de librerias de terceros usadas por la aplicacion.
     */
    public void onOpenThirdPartyLicenses() {
        UserActionMonitor.licensesOpened();
        openHelpDocument(
            "/third-party-licenses.html",
            msg("menu.help.licenses", "Licencias de terceros"),
            msg("help.licenses.fallback", "Licencias no disponibles"),
            null
        );
    }

    /**
     * Abre el manual de desarrollo de plugins en el navegador del sistema.
     */
    public void onOpenPluginManual() {
        UserActionMonitor.pluginManualOpened();
        openHelpDocument(
            "/manual-plugins.html",
            msg("menu.help.pluginsManual", "Manual de plugins"),
            msg("help.pluginsManual.fallback", "Manual de plugins no disponible"),
            null
        );
    }

    /**
     * Abre la documentación oficial de GBDK-2020 en el navegador del sistema.
     */
    public void onOpenGbdkDocs() {
        UserActionMonitor.gbdkDocsOpened();
        openUrl("https://gbdk.org/docs/api/index.html", msg("menu.help.gbdkDocs", "Documentación GBDK-2020"));
    }

    /**
     * Abre la documentación oficial de Z88DK en el navegador del sistema.
     */
    public void onOpenZ88dkDocs() {
        // Podríamos añadir una acción específica en UserActionMonitor si fuera necesario
        openUrl("https://github.com/z88dk/z88dk/wiki", msg("menu.help.z88dkDocs", "Documentación Z88DK"));
    }

    /**
     * Abre la documentación oficial de CC65 (Atari / C64 / NES) en el navegador del sistema.
     */
    public void onOpenCc65Docs() {
        openUrl("https://cc65.github.io/", msg("menu.help.cc65Docs", "Documentación CC65"));
    }

    /**
     * Abre la documentación oficial de openMSX en el navegador del sistema.
     */
    public void onOpenOpenMsxDocs() {
        openUrl("https://openmsx.org/manual/", msg("menu.help.openMsxDocs", "Documentación openMSX"));
    }

    /**
     * Abre la documentación oficial de Mesen en el navegador del sistema.
     */
    public void onOpenMesenDocs() {
        openUrl("https://www.mesen.ca/", msg("menu.help.mesenDocs", "Documentación Mesen"));
    }

    /**
     * Abre en el explorador de archivos la carpeta con {@code samaruc.log}, para adjuntarlo
     * al informar de un fallo. Se hace en segundo plano: el explorador puede tardar en responder.
     */
    public void onOpenLogsFolder() {
        java.nio.file.Path dir = AppLogger.logFile().directory();
        Thread opener = new Thread(() -> {
            try {
                java.nio.file.Files.createDirectories(dir);
                if (!java.awt.Desktop.isDesktopSupported()
                        || !java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.OPEN)) {
                    throw new java.io.IOException("Desktop.open no soportado");
                }
                java.awt.Desktop.getDesktop().open(dir.toFile());
            } catch (Exception ex) {
                AppLogger.error("HelpController", "No se pudo abrir la carpeta de registros " + dir, ex);
                javafx.application.Platform.runLater(() -> {
                    javafx.scene.control.Alert alert =
                        new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                    alert.setTitle(msg("menu.help.openLogs", "Abrir carpeta de registros"));
                    alert.setHeaderText(null);
                    alert.setContentText(msg("help.logs.location", "Los registros de Samaruc están en:") + "\n" + dir);
                    alert.showAndWait();
                });
            }
        }, "samaruc-open-logs");
        opener.setDaemon(true);
        opener.start();
    }

    /**
     * Copia el manual del JAR a una carpeta temporal (en segundo plano) y lo abre en el
     * navegador. {@code resourcePath} es la ruta del recurso, p. ej. {@code /manual.html}.
     */
    private void openHelpDocument(String resourcePath, String title, String missingMessage, String anchor) {
        Thread worker = new Thread(() -> {
            try {
                Optional<URI> uri = helpDocuments.prepare(resourcePath, anchor);
                if (uri.isEmpty()) {
                    javafx.application.Platform.runLater(() -> showHelpError(title, missingMessage));
                    return;
                }
                SystemBrowser.open(uri.get(), ex -> showHelpError(title, browserError(uri.get().toString())));
            } catch (Exception ex) {
                AppLogger.error("HelpController", "No se pudo preparar " + resourcePath, ex);
                javafx.application.Platform.runLater(() -> showHelpError(title, missingMessage));
            }
        }, "samaruc-help");
        worker.setDaemon(true);
        worker.start();
    }

    private void openUrl(String url, String title) {
        SystemBrowser.open(url, ex -> showHelpError(title, browserError(url)));
    }

    private String browserError(String target) {
        return msg("help.browser.error", "No se pudo abrir el navegador. Puedes abrirlo manualmente en:")
            + "\n" + target;
    }

    private void showHelpError(String title, String message) {
        javafx.scene.control.Alert alert =
            new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

}
