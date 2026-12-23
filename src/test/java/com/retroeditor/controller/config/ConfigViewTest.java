package com.retroeditor.controller.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.retroeditor.service.build.CompilerChoice;
import com.retroeditor.service.build.Z88dkPlatform;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;

/**
 * Abre el diálogo de configuración real (FXML + controlador) en cada idioma,
 * con una carpeta de usuario temporal para no leer ni tocar la del equipo.
 */
class ConfigViewTest {

    private static final List<String> LANGUAGES = List.of("es", "en", "de", "fr", "it");

    /** Textos que son iguales en español y en otro idioma a propósito (nombres propios, flags…). */
    private static final Set<String> SAME_IN_EVERY_LANGUAGE = Set.of(
        "btnSeleccionarZ88dkBin", "btnSeleccionarGccBin", "btnSeleccionarCc65Bin", "btnSeleccionarAltirraBin",
        "btnSeleccionarViceBin", "btnAiSeleccionarBin", "btnAiSeleccionarDir",
        "tabCompilerGbdk", "tabCompilerZ88dk", "tabCompilerMakefile", "tabCompilerCc65",
        "lblGithubSection", "lblTituloConfig", "lblGbdkBundled", "lblAiStatus", "lblGithubStatus", "lblError",
        // Son correctos tal cual en varios idiomas.
        "tabGeneral", "tabEditor", "lblZ88dkTarget");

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
            assertEquals(List.of("tabEditor", "tabCompilador"),
                controller.tabsWithUnsavedChanges().stream().map(Tab::getId).toList());

            wrap.setSelected(!wrap.isSelected());
            ((TextField) loader.getNamespace().get("txtMarketplaceUrl")).setText("http://127.0.0.1:9/otro.json");
            assertEquals(List.of("tabCompilador", "tabExtensions"),
                controller.tabsWithUnsavedChanges().stream().map(Tab::getId).toList());
            return null;
        });
    }

    @Test
    void savesOnlyWhenEverythingIsValidAndKeepsTheOptionsOfEachZ88dkPlatform() throws Exception {
        writeConfig("en");
        onFx(() -> {
            FXMLLoader loader = load();
            ConfigController controller = loader.getController();
            ComboBox<Z88dkPlatform> platform = node(loader, "comboZ88dkPlatform");
            TextField target = node(loader, "txtZ88dkTarget");
            TextField defines = node(loader, "txtZ88dkDefines");

            platform.setValue(Z88dkPlatform.MSX);
            assertEquals("+msx", target.getText());
            assertEquals(List.of(), controller.tabsWithUnsavedChanges(), "mirar otra plataforma no es un cambio");

            defines.setText("PARA_MSX");
            platform.setValue(Z88dkPlatform.SMS);
            assertEquals("", defines.getText());
            target.setText("sms");
            assertEquals(List.of("tabCompilador"), ids(controller));

            platform.setValue(Z88dkPlatform.SPECTRUM);
            this.<CheckBox>node(loader, "chkWrapLines").setSelected(true);
            assertFalse(controller.saveUnsavedChanges(), "un target sin + no se guarda");
            assertEquals(Z88dkPlatform.SMS, platform.getValue(), "se ve la plataforma con el error");
            assertFalse(this.<Label>node(loader, "lblError").getText().isBlank());
            assertEquals(null, saved().getProperty("z88dk_msx_defines"));

            target.setText("+sms");
            assertTrue(controller.saveUnsavedChanges());
            assertEquals(List.of(), controller.tabsWithUnsavedChanges());
            assertEquals("PARA_MSX", saved().getProperty("z88dk_msx_defines"));
            assertEquals("", saved().getProperty("z88dk_defines"));
            assertEquals("true", saved().getProperty("word_wrap"));
            return null;
        });
    }

    @Test
    void theZ88dkPathIsUsedForAllPlatformsOnlyWhenItIsEdited() throws Exception {
        writeConfig("en");
        Files.writeString(home.resolve(".retroeditor.properties"), "cpc_bin=C\\:/cpc/bin\nspectrum_bin=C\\:/zx/bin\n",
            StandardCharsets.ISO_8859_1, StandardOpenOption.APPEND);
        onFx(() -> {
            FXMLLoader loader = load();
            ConfigController controller = loader.getController();
            TextField bin = node(loader, "txtZ88dkBin");
            assertEquals("C:/zx/bin", bin.getText());
            assertTrue(this.<Label>node(loader, "lblZ88dkBinMixed").isVisible());

            this.<TextField>node(loader, "txtMakeRunTarget").setText("probar");
            assertTrue(controller.saveUnsavedChanges());
            assertEquals("C:/cpc/bin", saved().getProperty("cpc_bin"));

            bin.setText(home.toString());
            assertTrue(controller.saveUnsavedChanges());
            for (Z88dkPlatform platform : Z88dkPlatform.values()) {
                assertEquals(home.toString(), saved().getProperty(platform.binKey()), platform.name());
            }
            assertFalse(this.<Label>node(loader, "lblZ88dkBinMixed").isVisible());
            return null;
        });
    }

    @Test
    void savesTheCompilerWithItsPlatformAndEmulator() throws Exception {
        writeConfig("en");
        onFx(() -> {
            FXMLLoader loader = load();
            ConfigController controller = loader.getController();
            ComboBox<CompilerChoice> compiler = node(loader, "comboCompilador");
            TabPane options = node(loader, "tabPaneCompilerOptions");
            assertEquals(CompilerChoice.GBDK, compiler.getValue());

            options.getSelectionModel().select(this.<Tab>node(loader, "tabCompilerGcc"));
            assertEquals(CompilerChoice.GBDK, compiler.getValue(), "mirar otra subpestaña no cambia el compilador");

            compiler.setValue(CompilerChoice.Z88DK_GAME_GEAR);
            assertEquals("tabCompilerZ88dk", options.getSelectionModel().getSelectedItem().getId());
            assertTrue(controller.saveUnsavedChanges());
            assertEquals("z88dk", saved().getProperty("compilador_seleccionado"));
            assertEquals("gg", saved().getProperty("z88dk_profile"));
            assertEquals("Emulicious", saved().getProperty("emulador_seleccionado"));

            compiler.setValue(CompilerChoice.CC65_NES);
            assertTrue(controller.saveUnsavedChanges());
            assertEquals("nes", saved().getProperty("cc65_target"));
            assertEquals("Mesen", saved().getProperty("emulador_seleccionado"));
            return null;
        });
    }

    @Test
    void changingTheLanguageKeepsTheRestOfWhatWasEdited() throws Exception {
        writeConfig("es");
        onFx(() -> {
            FXMLLoader loader = load();
            ConfigController controller = loader.getController();
            int[] languageChanges = {0};
            controller.setOnLanguageChanged(() -> languageChanges[0]++);

            this.<CheckBox>node(loader, "chkEnableLogs").setSelected(true);
            assertTrue(controller.saveUnsavedChanges());
            assertEquals(0, languageChanges[0], "el idioma no ha cambiado");

            ComboBox<String> language = node(loader, "comboIdioma");
            language.setValue(language.getItems().stream().filter(name -> name.startsWith("English")).findFirst().orElseThrow());
            this.<ComboBox<CompilerChoice>>node(loader, "comboCompilador").setValue(CompilerChoice.Z88DK_MSX);
            this.<CheckBox>node(loader, "chkShowMinimap").setSelected(false);
            assertTrue(controller.saveUnsavedChanges());

            assertEquals(1, languageChanges[0]);
            assertEquals("Apply", this.<Button>node(loader, "btnApplyConfig").getText());
            assertEquals("en", saved().getProperty("idioma"));
            assertEquals("msx", saved().getProperty("z88dk_profile"));
            assertEquals("false", saved().getProperty("show_minimap"));
            assertEquals(CompilerChoice.Z88DK_MSX, this.<ComboBox<CompilerChoice>>node(loader, "comboCompilador").getValue());
            assertEquals(List.of(), controller.tabsWithUnsavedChanges());
            return null;
        });
    }

    private static List<String> ids(ConfigController controller) {
        return controller.tabsWithUnsavedChanges().stream().map(Tab::getId).toList();
    }

    @SuppressWarnings("unchecked")
    private <T> T node(FXMLLoader loader, String id) {
        return (T) loader.getNamespace().get(id);
    }

    private static Properties saved() throws IOException {
        Properties properties = new Properties();
        try (var in = Files.newInputStream(home.resolve(".retroeditor.properties"))) {
            properties.load(in);
        }
        return properties;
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
