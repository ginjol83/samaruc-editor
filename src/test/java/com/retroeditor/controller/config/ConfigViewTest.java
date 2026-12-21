package com.retroeditor.controller.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Labeled;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TextField;

/**
 * Abre el diálogo de configuración real (FXML + controlador) en cada idioma,
 * con una carpeta de usuario temporal para no leer ni tocar la del equipo.
 */
class ConfigViewTest {

    private static final List<String> LANGUAGES = List.of("es", "en", "de", "fr", "it");

    /** Textos que son iguales en español y en inglés a propósito (nombres propios, flags…). */
    private static final Set<String> SAME_IN_EVERY_LANGUAGE = Set.of(
        "btnSeleccionarSpectrumBin", "btnSeleccionarCpcBin", "btnSeleccionarSmsBin", "btnSeleccionarGgBin",
        "btnSeleccionarMsxBin", "btnSeleccionarGccBin", "btnSeleccionarCc65Bin", "btnSeleccionarAltirraBin",
        "btnSeleccionarViceBin", "btnAiSeleccionarBin", "btnAiSeleccionarDir",
        "tabCompilerGbdk", "tabCompilerMakefile", "tabGitHub", "tabCompilerZ88dkSpectrum", "tabCompilerZ88dkCpc",
        "tabCompilerZ88dkSms", "tabCompilerZ88dkGameGear", "tabCompilerZ88dkMsx", "tabCompilerCc65",
        "lblTituloConfig", "lblGbdkBundled", "lblAiStatus", "lblGithubStatus", "lblError",
        // "Plugins" y "Target Z88DK:" son correctos tal cual en varios idiomas.
        "tabPlugins", "lblZ88dkSpectrumTarget", "lblZ88dkCpcTarget", "lblZ88dkSmsTarget",
        "lblZ88dkGameGearTarget", "lblZ88dkMsxTarget");

    private static Path home;

    private static String originalHome;

    @BeforeAll
    static void initJfx() throws IOException {
        // JavaFX extrae sus DLL en la carpeta de usuario: se arranca antes de cambiarla.
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
        Platform.setImplicitExit(false);
        home = Files.createTempDirectory("samaruc-config-view");
        originalHome = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
    }

    @AfterAll
    static void restoreHome() throws IOException {
        System.setProperty("user.home", originalHome);
        try (var paths = Files.walk(home)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        }
    }

    @Test
    void loadsInEveryLanguageWithoutUntranslatedTextsOrPendingChanges() throws Exception {
        Map<String, String> spanish = texts("es");
        Set<String> untranslated = new TreeSet<>();
        for (String language : LANGUAGES) {
            Map<String, String> texts = texts(language);
            texts.forEach((id, text) -> assertTrue(!text.isBlank() || id.startsWith("lbl") && id.endsWith("Status")
                || id.equals("lblError") || id.equals("lblMarketplaceInfo"), language + ": " + id + " sin texto"));
            if (!language.equals("es")) {
                texts.forEach((id, text) -> {
                    if (text.equals(spanish.get(id)) && !SAME_IN_EVERY_LANGUAGE.contains(id) && !text.isBlank()) {
                        untranslated.add(language + ":" + id + "=" + text);
                    }
                });
            }
        }
        assertEquals(Set.of(), untranslated, "textos que se quedan en español");
    }

    @Test
    void tracksUnsavedChangesPerTab() throws Exception {
        writeConfig("en");
        onFx(() -> {
            ConfigController controller = load().getController();
            assertEquals(List.of(), controller.tabsWithUnsavedChanges(), "recien abierto no hay cambios");
            return null;
        });
        onFx(() -> {
            FXMLLoader loader = load();
            ConfigController controller = loader.getController();
            CheckBox wrap = (CheckBox) loader.getNamespace().get("chkWrapLines");
            wrap.setSelected(!wrap.isSelected());
            @SuppressWarnings("unchecked")
            Spinner<Integer> threshold = (Spinner<Integer>) loader.getNamespace().get("spProjectDetectThreshold");
            threshold.getValueFactory().setValue(150);
            assertEquals(100, threshold.getValue(), "el umbral se limita a 0–100");
            assertEquals(List.of("tabAppearance", "tabCompilador"),
                controller.tabsWithUnsavedChanges().stream().map(Tab::getId).toList());

            wrap.setSelected(!wrap.isSelected());
            ((TextField) loader.getNamespace().get("txtMarketplaceUrl")).setText("http://127.0.0.1:9/otro.json");
            assertEquals(List.of("tabCompilador", "tabPlugins"),
                controller.tabsWithUnsavedChanges().stream().map(Tab::getId).toList());
            return null;
        });
    }

    private static Map<String, String> texts(String language) throws Exception {
        writeConfig(language);
        return onFx(() -> {
            FXMLLoader loader = load();
            Map<String, String> texts = new TreeMap<>();
            loader.getNamespace().forEach((id, value) -> {
                if (value instanceof Labeled labeled) texts.put(id, labeled.getText() == null ? "" : labeled.getText());
                if (value instanceof Tab tab) texts.put(id, tab.getText() == null ? "" : tab.getText());
            });
            return texts;
        });
    }

    private static FXMLLoader load() throws IOException {
        FXMLLoader loader = new FXMLLoader(ConfigViewTest.class.getResource("/views/ConfigView.fxml"));
        loader.load();
        // Como ConfigDialogCoordinator: recarga desde el modelo después de crearlo.
        ((ConfigController) loader.getController()).reloadFromModel();
        return loader;
    }

    private static void writeConfig(String language) throws IOException {
        // Catalogo de plugins en un puerto local cerrado: el diálogo lo pide al abrirse.
        Files.writeString(home.resolve(".retroeditor.properties"),
            "idioma=" + language + "\nmarketplace_catalog_url=http\\://127.0.0.1\\:9/plugins.json\n",
            StandardCharsets.ISO_8859_1);
    }

    private interface FxCall<T> {
        T call() throws Exception;
    }

    private static <T> T onFx(FxCall<T> action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                result.set(action.call());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        assertTrue(latch.await(30, TimeUnit.SECONDS), "FX task timed out");
        if (error.get() != null) {
            fail("Unexpected exception on FX thread", error.get());
        }
        return result.get();
    }
}
