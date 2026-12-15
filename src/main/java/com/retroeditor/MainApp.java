package com.retroeditor;

import com.retroeditor.service.AppLogger;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    private static com.retroeditor.plugin.PluginManager pluginManager;
    private com.retroeditor.controller.MainController mainController;

    /**
     * Metodo de inicialización de la aplicación.
     */
    @Override
    public void start(Stage primaryStage) throws Exception {
        System.out.println("Iniciando IDE SamaruC...");
        
        try {
            FXMLLoader  loader  = new FXMLLoader(getClass().getResource("/views/MainView.fxml"));
            Parent      root    = loader.load();
            Scene       scene   = new Scene(root);

            System.out.println("FXML cargado correctamente");

            primaryStage.setTitle("SamaruC");
            primaryStage.setScene(scene);
            primaryStage.setMaximized(true);

            // Inicializar el gestor de plugins (carpeta plugins/ junto al directorio de trabajo)
            try {
                // Intentar obtener el controlador para poder pasarle la MenuBar a los plugins
                Object controller  = loader.getController();

                if (controller instanceof com.retroeditor.controller.MainController) {
                    mainController = (com.retroeditor.controller.MainController) controller;
                    pluginManager  = new com.retroeditor.plugin.PluginManager(primaryStage, scene, mainController.getMenuBar());
                } else {
                    pluginManager  = new com.retroeditor.plugin.PluginManager(primaryStage, scene, null);
                }

                pluginManager.loadPlugins();
                pluginManager.enablePlugins();

            } catch (Throwable t) {
                System.err.println("[Plugin] Failed to initialize PluginManager: " + t.getMessage());
                AppLogger.error("MainApp", "Error en start", t);
            }

            // Añadir favicon
            javafx.scene.image.Image favicon = new javafx.scene.image.Image(getClass().getResourceAsStream("/icons/favicon.png"));

            primaryStage.getIcons().clear();
            primaryStage.getIcons().add(favicon);
        primaryStage.setOnCloseRequest(event -> {
            if (mainController != null) {
                // Antes de cerrar la aplicación, pregunta por cada pestaña de
                // editor que tenga un cambio externo pendiente (Recargar /
                // Conservar mi versión / Cancelar). Si el usuario cancela
                // alguna, se aborta el cierre de la app.
                if (!mainController.confirmAllEditorTabsBeforeApplicationExit()) {
                    event.consume();
                    return;
                }
                mainController.shutdown();
            }
        });
            primaryStage.show();

        } catch (Exception e) {
            System.out.println("Exception during FXML loading or stage setup:");
            AppLogger.error("MainApp", "Error en start", e);
        }
    }

    /**
     * Punto de entrada de la aplciación
     * Entry point.
     */
    public static void main(String[] args) {
        com.retroeditor.service.AppLogger.installUncaughtExceptionHandler();
        launch(args);
    }

    /**
     * Metodo de parada de la aplicación, se llama al cerrar la ventana.
     */
    @Override
    public void stop() {
        if (mainController != null) {
            mainController.shutdown();
        }
    }

    /**
     * Devuelve el gestor de plugins de la aplicación.
     * Return plugin manager
     */
    public static com.retroeditor.plugin.PluginManager getPluginManager() { return pluginManager; }
}