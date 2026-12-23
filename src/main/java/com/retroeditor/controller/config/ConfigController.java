package com.retroeditor.controller.config;

import com.retroeditor.util.AppTheme;
import java.awt.Desktop;
import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.model.LanguageMarketplaceItem;
import com.retroeditor.model.WorkspaceModel;
import com.retroeditor.model.PluginMarketplaceItem;
import com.retroeditor.model.EditorTheme;
import com.retroeditor.model.BuiltInThemes;
import com.retroeditor.plugin.PluginInfo;
import com.retroeditor.plugin.PluginManager;
import com.retroeditor.service.ConfigRepository;
import com.retroeditor.service.AppLogger;
import com.retroeditor.service.LanguageMarketplaceService;
import com.retroeditor.service.LanguageService;
import com.retroeditor.service.PluginApplicationService;
import com.retroeditor.service.PluginMarketplaceService;
import com.retroeditor.service.PropertiesConfigRepository;
import com.retroeditor.service.ThemeCssGenerator;
import com.retroeditor.service.ThemeService;
import com.retroeditor.service.UserActionMonitor;
import com.retroeditor.service.WorkspaceService;
import com.retroeditor.service.build.CompileCommandService;
import com.retroeditor.service.build.CompilerChoice;
import com.retroeditor.service.build.Z88dkPlatform;
import com.retroeditor.service.build.Z88dkPlatformOptions;
import com.retroeditor.service.github.GitHubApiService;
import com.retroeditor.service.github.GitHubAuthService;
import com.retroeditor.service.ai.AiSettings;
import com.retroeditor.service.ai.AiSettingsRepository;
import com.retroeditor.service.syntax.SyntaxHighlighter;
import com.retroeditor.service.update.UpdatePreferences;
import com.retroeditor.util.FormChangeTracker;
import com.retroeditor.util.LineNumberGutter;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import org.fxmisc.richtext.CodeArea;

public class ConfigController {

    @FXML private TabPane          tabPaneConfig;
    @FXML private TabPane          tabPaneCompilerOptions;
    @FXML private TextField        txtGbdkDefines;
    @FXML private TextField        txtGbdkIncludes;
    @FXML private TextField        txtGbdkExtraArgs;
    @FXML private ComboBox<String> comboGbdkOptLevel;
    @FXML private CheckBox         chkGbdkOptSpeed;
    @FXML private CheckBox         chkGbdkUseLcc;
    @FXML private CheckBox         chkGbdkOptSize;
    @FXML private CheckBox         chkProjectDetectAutoApply;
    @FXML private CheckBox         chkEnableLogs;
    @FXML private CheckBox         chkShowHomeOnStartup;
    @FXML private CheckBox         chkCheckUpdatesOnStartup;
    @FXML private CheckBox         chkSyntaxCheckOnSave;
    @FXML private CheckBox         chkShowLineNumbers;
    @FXML private CheckBox         chkShowMinimap;
    @FXML private CheckBox         chkWrapLines;
    @FXML private Label            lblEditorZoom;
    @FXML private Spinner<Integer> spEditorZoom;
    @FXML private CheckBox         chkIndentGuides;
    @FXML private CheckBox         chkShowWhitespace;
    @FXML private CheckBox         chkHighlightOccurrences;
    @FXML private Label            lblColumnRuler;
    @FXML private Spinner<Integer> spColumnRuler;
    @FXML private CheckBox         chkTrimTrailingWhitespace;
    @FXML private CheckBox         chkInsertFinalNewline;
    @FXML private Spinner<Integer> spProjectDetectThreshold;
    @FXML private TextField        txtMakeExecutable;
    @FXML private TextField        txtMakeBuildTarget;
    @FXML private TextField        txtMakeRunTarget;
    @FXML private TextField        txtMakeExtraArgs;
    @FXML private TextField        txtGccBin;
    @FXML private TextField        txtGccDefines;
    @FXML private TextField        txtGccIncludes;
    @FXML private TextField        txtGccExtraArgs;
    @FXML private ComboBox<String> comboGccOptLevel;
    @FXML private Tab              tabCompilerGcc;
    @FXML private Label            lblGccBin;
    @FXML private Label            lblGccOpts;
    @FXML private Label            lblGccOptLevel;
    @FXML private Label            lblGccDefines;
    @FXML private Label            lblGccIncludes;
    @FXML private Label            lblGccExtraArgs;
    @FXML private Button           btnSeleccionarGccBin;
    @FXML private TextField        txtCc65Bin;
    @FXML private TextField        txtAltirraBin;
    @FXML private TextField        txtViceBin;
    @FXML private TextField        txtCc65Defines;
    @FXML private TextField        txtCc65Includes;
    @FXML private TextField        txtCc65ExtraArgs;
    @FXML private ComboBox<String> comboCc65OptLevel;
    @FXML private Tab              tabCompilerCc65;
    @FXML private Label            lblCc65Bin;
    @FXML private Label            lblAltirraBin;
    @FXML private Label            lblViceBin;
    @FXML private Label            lblCc65Opts;
    @FXML private Label            lblCc65OptLevel;
    @FXML private Label            lblCc65Defines;
    @FXML private Label            lblCc65Includes;
    @FXML private Label            lblCc65ExtraArgs;
    @FXML private Button           btnSeleccionarCc65Bin;
    @FXML private Button           btnSeleccionarAltirraBin;
    @FXML private Button           btnSeleccionarViceBin;
    @FXML private Tab              tabAppearance;
    @FXML private Tab              tabCompilador;
    @FXML private Tab              tabCompilerGbdk;
    @FXML private Tab              tabCompilerMakefile;
    @FXML private PasswordField    txtGithubToken;
    @FXML private Label            lblGithubToken;
    @FXML private Label            lblGithubTokenWarning;
    @FXML private Label            lblGithubStatus;
    @FXML private ProgressIndicator progressGithubVerify;
    @FXML private Button           btnVerifyGithub;
    @FXML private Button           btnClearGithubToken;
    @FXML private Label            lblAiIntro;
    @FXML private Label            lblAiCliPath;
    @FXML private TextField        txtAiCliPath;
    @FXML private Button           btnAiSeleccionarBin;
    @FXML private Label            lblAiPort;
    @FXML private Spinner<Integer> spAiPort;
    @FXML private Label            lblAiWorkingDir;
    @FXML private TextField        txtAiWorkingDir;
    @FXML private Button           btnAiSeleccionarDir;
    @FXML private Label            lblAiContextTitle;
    @FXML private Label            lblAiMaxContextKb;
    @FXML private Spinner<Integer> spAiMaxContextKb;
    @FXML private Label            lblAiMaxFiles;
    @FXML private Spinner<Integer> spAiMaxFiles;
    @FXML private Label            lblAiMaxLogLines;
    @FXML private Spinner<Integer> spAiMaxLogLines;
    @FXML private Label            lblAiStatus;
    @FXML private Label            lblError;
    @FXML private Label            lblIdioma;
    @FXML private Label            lblThemeMode;
    @FXML private Label            lblThemeName;
    @FXML private Label            lblThemeFont;
    @FXML private Label            lblThemeFontSize;
    @FXML private Label            lblThemePreview;
    @FXML private Label            lblReadmeLanguage;
    @FXML private Label            lblCompilador;
    @FXML private Label            lblGbdkBundled;
    @FXML private Label            lblGbdkOpts;
    @FXML private Label            lblGbdkOptLevel;
    @FXML private Label            lblGbdkDefines;
    @FXML private Label            lblGbdkIncludes;
    @FXML private Label            lblGbdkExtraArgs;
    @FXML private Label            lblProjectDetectThreshold;
    @FXML private Label            lblMakeExecutable;
    @FXML private Label            lblMakeBuildTarget;
    @FXML private Label            lblMakeRunTarget;
    @FXML private Label            lblMakeExtraArgs;
    @FXML private Label            lblTituloConfig;
    @FXML private Button           btnGuardarWorkspace;
    @FXML private ComboBox<String> comboIdioma;
    @FXML private ComboBox<EditorTheme> comboThemeMode;
    @FXML private TextField        txtThemeName;
    @FXML private ComboBox<String> comboFontFamily;
    @FXML private Spinner<Double>  spFontSize;
    @FXML private CheckBox         chkLineNumberAuto;
    @FXML private Spinner<Double>  spLineNumberSize;
    @FXML private Button           btnDuplicateTheme;
    @FXML private Button           btnDeleteTheme;
    @FXML private Button           btnResetTheme;
    @FXML private VBox             vboxThemeColors;
    @FXML private VBox             vboxThemePreview;
    @FXML private ComboBox<String> comboTerminalShell;
    @FXML private ComboBox<String> comboReadmeLanguage;
    @FXML private ComboBox<CompilerChoice> comboCompilador;


    @FXML private javafx.scene.control.ListView<String> lstPlugins;
    @FXML private javafx.scene.control.Button btnInstallPlugin;
    @FXML private javafx.scene.control.Button btnEnable;
    @FXML private javafx.scene.control.Button btnDisable;
    @FXML private javafx.scene.control.Button btnRemovePlugin;
    @FXML private javafx.scene.control.Button btnOpenFolder;
    @FXML private javafx.scene.control.Button btnRefreshPlugins;
    @FXML private javafx.scene.control.Label lblPluginInfo;
    @FXML private Label lblPluginsInstalled;
    @FXML private ProgressIndicator progressPluginsReload;
    @FXML private Label lblMarketplace;
    @FXML private Label lblMarketplaceUrl;
    @FXML private TextField txtMarketplaceUrl;
    @FXML private javafx.scene.control.ListView<String> lstMarketplacePlugins;
    @FXML private javafx.scene.control.Button btnMarketplaceRefresh;
    @FXML private javafx.scene.control.Button btnMarketplaceInstall;
    @FXML private javafx.scene.control.Label lblMarketplaceInfo;
    @FXML private ProgressIndicator progressMarketplace;

    // Marketplace Idiomas
    @FXML private ListView<String> lstMarketplaceIdiomas;
    @FXML private Label lblMarketplaceIdiomasInfo;
    @FXML private Button btnInstallIdioma;
    @FXML private Button btnRefreshIdiomas;
    @FXML private ProgressIndicator progressIdiomas;
    @FXML private Label lblMarketplaceIdiomas;
    @FXML private Label lblTerminalShell;

    @FXML private Tab              tabGeneral;
    @FXML private Tab              tabEditor;
    @FXML private Tab              tabEmulators;
    @FXML private Tab              tabIntegrations;
    @FXML private Tab              tabExtensions;
    @FXML private Button           btnAcceptConfig;
    @FXML private Button           btnCancelConfig;
    @FXML private Button           btnApplyConfig;
    @FXML private Label            lblEmulatorsIntro;
    @FXML private VBox             boxGithub;
    @FXML private VBox             boxAi;
    @FXML private Label            lblAiSection;
    @FXML private Tab              tabCompilerZ88dk;
    @FXML private Label            lblZ88dkBundled;
    @FXML private Label            lblZ88dkBin;
    @FXML private TextField        txtZ88dkBin;
    @FXML private Label            lblZ88dkBinMixed;
    @FXML private Label            lblZ88dkPlatform;
    @FXML private ComboBox<Z88dkPlatform> comboZ88dkPlatform;
    @FXML private VBox             boxZ88dkOptions;
    @FXML private Label            lblZ88dkClib;
    @FXML private ComboBox<String> comboZ88dkClib;
    @FXML private CheckBox         chkZ88dkCrtOrgCode;
    @FXML private Label            lblZ88dkTarget;
    @FXML private TextField        txtZ88dkTarget;
    @FXML private CheckBox         chkZ88dkCreateApp;
    @FXML private Label            lblZ88dkDefines;
    @FXML private TextField        txtZ88dkDefines;
    @FXML private Label            lblZ88dkIncludes;
    @FXML private TextField        txtZ88dkIncludes;
    @FXML private Label            lblZ88dkExtraArgs;
    @FXML private TextField        txtZ88dkExtraArgs;

    /** Opciones de Z88DK de cada plataforma tal como están en el formulario, y las guardadas. */
    private final Map<Z88dkPlatform, Z88dkPlatformOptions> z88dkOptions = new EnumMap<>(Z88dkPlatform.class);
    private final Map<Z88dkPlatform, Z88dkPlatformOptions> savedZ88dkOptions = new EnumMap<>(Z88dkPlatform.class);
    private final Map<Z88dkPlatform, String> z88dkBins = new EnumMap<>(Z88dkPlatform.class);
    private String loadedZ88dkBin = "";
    /** Plataforma cuyas opciones se ven ahora en el formulario. */
    private Z88dkPlatform shownZ88dkPlatform;

    private Runnable onCloseCallback;
    private Runnable onLanguageChanged;
    private Runnable onAppearanceApplied;
    private Runnable onAiSettingsChanged;
    private boolean syncingCompilerUi = false;

    /** Valores guardados de los campos, para avisar de cambios sin guardar al cerrar. */
    private final FormChangeTracker formChanges = new FormChangeTracker();

    /** Parte del formulario que se guarda junta: su pestaña, su contenido y cómo se guarda. */
    private record FormSection(Tab tab, Node root, BooleanSupplier save) {
    }

    private final Map<String, String> terminalShellCodeByLabel = new HashMap<>();

    private ThemeService themeService = new ThemeService();
    private EditorTheme editingTheme;
    private boolean syncingThemeUi = false;
    private final Map<String, ColorPicker> themeColorPickers = new HashMap<>();
    private final Map<String, TextField> themeColorFields = new HashMap<>();
    private final List<CodeArea> previewAreas = new ArrayList<>();
    private final SyntaxHighlighter previewHighlighter = new SyntaxHighlighter();

    private ConfigModel configModel = new ConfigModel();
    private ConfigRepository configRepository = new PropertiesConfigRepository();
    private WorkspaceService workspaceService = new WorkspaceService();
    private File projectRoot;
    private PluginApplicationService pluginApplicationService = new PluginApplicationService();
    private PluginMarketplaceService pluginMarketplaceService = new PluginMarketplaceService();
    private LanguageMarketplaceService languageMarketplaceService = new LanguageMarketplaceService();
    private LanguageService languageService = new LanguageService();

    private final File        configFile  = new File(System.getProperty("user.home"), ".retroeditor.properties");
    private final File        pluginsDir  = new File(System.getProperty("user.dir"), "plugins");
    private final File        i18nDir     = new File(System.getProperty("user.home"), ".samaruc-editor/i18n");
    private List<PluginInfo>  discoveredPlugins = Collections.emptyList();
    private List<PluginMarketplaceItem> marketplacePlugins = Collections.emptyList();
    private List<LanguageMarketplaceItem> marketplaceLanguages = Collections.emptyList();
    private boolean pluginsReloading = false;
    private boolean marketplaceLoading = false;

    /**
     * Obtener el gestor de plugins de la aplicación.
     * @return
     */
    private PluginManager getPluginManager() {
        PluginManager pm = null;
        try { pm = com.retroeditor.MainApp.getPluginManager(); } catch (Throwable ignored) {}
        return pm;
    }

    /**
     * Establecer el modelo de configuración a utilizar.
     * @param configModel Modelo de configuración
     */
    public void setConfigModel(ConfigModel configModel) {
        if (configModel != null) this.configModel = configModel;
    }

    public void setProjectRoot(File root) {
        this.projectRoot = root;
    }

    public void setConfigRepository(ConfigRepository configRepository) {
        if (configRepository != null) this.configRepository = configRepository;
    }

    public void setPluginApplicationService(PluginApplicationService pluginApplicationService) {
        if (pluginApplicationService != null) this.pluginApplicationService = pluginApplicationService;
    }

    public void setPluginMarketplaceService(PluginMarketplaceService pluginMarketplaceService) {
        if (pluginMarketplaceService != null) this.pluginMarketplaceService = pluginMarketplaceService;
    }

    public void setThemeService(ThemeService themeService) {
        if (themeService != null) this.themeService = themeService;
    }

    private static record ThemeToken(String colorKey, String labelKey) {}
    private static record ThemeSection(String titleKey, List<ThemeToken> tokens) {
        static ThemeSection of(String titleKey, ThemeToken... tokens) {
            return new ThemeSection(titleKey, List.of(tokens));
        }
    }

    private static final List<ThemeSection> THEME_SECTIONS = List.of(
        ThemeSection.of("config.theme.section.editor",
            new ThemeToken(EditorTheme.KEY_EDITOR_BACKGROUND,     "config.theme.token.editor_background"),
            new ThemeToken(EditorTheme.KEY_EDITOR_TEXT,           "config.theme.token.editor_text"),
            new ThemeToken(EditorTheme.KEY_HIGHLIGHT_FILL,        "config.theme.token.highlight_fill"),
            new ThemeToken(EditorTheme.KEY_HIGHLIGHT_TEXT_FILL,   "config.theme.token.highlight_text_fill"),
            new ThemeToken(EditorTheme.KEY_CARET,                 "config.theme.token.caret"),
            new ThemeToken(EditorTheme.KEY_LINENO,                "config.theme.token.lineno"),
            new ThemeToken(EditorTheme.KEY_LINENO_BACKGROUND,     "config.theme.token.lineno_background"),
            new ThemeToken(EditorTheme.KEY_SELECTION,             "config.theme.token.selection"),
            new ThemeToken(EditorTheme.KEY_CURRENT_LINE,          "config.theme.token.current_line")),
        ThemeSection.of("config.theme.section.c",
            new ThemeToken(EditorTheme.KEY_SYNTAX_KEYWORD,        "config.theme.token.keyword"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_PREPROCESSOR,   "config.theme.token.preprocessor"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_COMMENT,        "config.theme.token.comment"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_STRING,         "config.theme.token.string"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_CHARACTER,      "config.theme.token.character"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_OPERATOR,       "config.theme.token.operator"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_ZX_FUNCTION,    "config.theme.token.zx_function"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_GBDK_FUNCTION,  "config.theme.token.gbdk_function")),
        ThemeSection.of("config.theme.section.asm",
            new ThemeToken(EditorTheme.KEY_SYNTAX_ASM_LABEL,      "config.theme.token.asm_label"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_ASM_DIRECTIVE,  "config.theme.token.asm_directive"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_ASM_INSTRUCTION,"config.theme.token.asm_instruction"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_ASM_REGISTER,   "config.theme.token.asm_register"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_ASM_NUMBER,     "config.theme.token.asm_number")),
        ThemeSection.of("config.theme.section.md",
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_HEADING,     "config.theme.token.md_heading"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_BLOCKQUOTE,  "config.theme.token.md_blockquote"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_LIST,        "config.theme.token.md_list"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_CHECKLIST,   "config.theme.token.md_checklist"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_CHECKLIST_PENDING, "config.theme.token.md_checklist_pending"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_CHECKLIST_DONE, "config.theme.token.md_checklist_done"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_TABLE,       "config.theme.token.md_table"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_LINK,        "config.theme.token.md_link"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_BOLD,        "config.theme.token.md_bold"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_ITALIC,      "config.theme.token.md_italic"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_CODE,        "config.theme.token.md_code"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_MD_CODE_BLOCK,  "config.theme.token.md_code_block")),
        ThemeSection.of("config.theme.section.json",
            new ThemeToken(EditorTheme.KEY_SYNTAX_JSON_KEY,       "config.theme.token.json_key"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_JSON_NUMBER,    "config.theme.token.json_number"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_JSON_LITERAL,   "config.theme.token.json_literal")),
        ThemeSection.of("config.theme.section.basic",
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_LINE_NUMBER, "config.theme.token.basic_line_number"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_KEYWORD,     "config.theme.token.basic_keyword"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_FUNCTION,    "config.theme.token.basic_function"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_STRING,      "config.theme.token.basic_string"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_NUMBER,      "config.theme.token.basic_number"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_COMMENT,     "config.theme.token.basic_comment"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_OPERATOR,    "config.theme.token.basic_operator"),
            new ThemeToken(EditorTheme.KEY_SYNTAX_BASIC_VARIABLE,    "config.theme.token.basic_variable")),
        ThemeSection.of("config.theme.section.diagnostico",
            new ThemeToken(EditorTheme.KEY_COMPILE_ERROR_LINE,    "config.theme.token.compile_error_line"),
            new ThemeToken(EditorTheme.KEY_COMPILE_WARNING_LINE,  "config.theme.token.compile_warning_line"),
            new ThemeToken(EditorTheme.KEY_GUTTER_ERROR,          "config.theme.token.gutter_error"),
            new ThemeToken(EditorTheme.KEY_GUTTER_WARNING,        "config.theme.token.gutter_warning"))
    );

    private void loadConfigFromDisk() {
        java.util.Properties loaded = configRepository.load(configFile);
        configModel.applyProperties(loaded);
        persistNormalizedLegacyConfigIfNeeded(loaded);
    }

    private void persistNormalizedLegacyConfigIfNeeded(java.util.Properties loadedProps) {
        if (loadedProps == null || loadedProps.isEmpty()) return;

        String compilerRaw = loadedProps.getProperty("compilador_seleccionado", "").trim();
        String profileRaw = loadedProps.getProperty("z88dk_profile", "").trim();
        String emulatorRaw = loadedProps.getProperty("emulador_seleccionado", "").trim();

        boolean legacyCompiler = "Spectrum".equalsIgnoreCase(compilerRaw)
            || "Z88DK".equals(compilerRaw)
            || compilerRaw.toLowerCase(Locale.ROOT).contains("z88dk (");

        boolean invalidProfile = !profileRaw.isEmpty()
            && !Z88dkPlatform.isKnownProfile(profileRaw);

        String expectedEmulator = CompilerChoice.fromConfig(
            configModel.getConfigProperty("compilador_seleccionado", ConfigModel.COMPILER_GBDK),
            configModel.getConfigProperty("z88dk_profile", ConfigModel.Z88DK_PROFILE_SPECTRUM),
            configModel.getConfigProperty("cc65_target", ConfigModel.CC65_TARGET_ATARI)).emulator();
        boolean emulatorMismatch = !emulatorRaw.isEmpty() && !expectedEmulator.equalsIgnoreCase(emulatorRaw);

        List<String> migrationCauses = new ArrayList<>();
        if (legacyCompiler) {
            migrationCauses.add(tr("config.migration.legacy.cause.compiler", "compilador legacy detectado"));
        }
        if (invalidProfile) {
            migrationCauses.add(tr("config.migration.legacy.cause.profile", "perfil z88dk invalido"));
        }
        if (emulatorMismatch) {
            migrationCauses.add(tr("config.migration.legacy.cause.emulator", "emulador no alineado con el perfil"));
        }

        if (legacyCompiler || invalidProfile || emulatorMismatch) {
            persistConfig();
            String detail = String.join(", ", migrationCauses);
            AppLogger.logMonitor(
                "CONFIG",
                tr("config.migration.legacy.normalized.detail", "Se normalizo automaticamente una configuracion legacy de compilador. Causas:")
                    + " " + detail
            );
        }
    }

    private void persistConfig() {
        configRepository.save(configFile, configModel.toProperties());
    }

    /**
     * Recargar los campos de la interfaz de usuario desde el modelo de configuración actual.
     * Puede ser llamado después de setConfigModel(...) para refrescar el diálogo.
     */
    public void reloadFromModel() {
        loadLanguageSelectionsFromConfig();
        loadThemeUiFromConfig();
        loadTerminalShellFromConfig();

        if (chkEnableLogs != null) {
            chkEnableLogs.setSelected(configModel.isEnableLogs());
        }
        if (chkShowHomeOnStartup != null) {
            chkShowHomeOnStartup.setSelected(configModel.isShowHomeOnStartup());
        }
        if (chkCheckUpdatesOnStartup != null) {
            chkCheckUpdatesOnStartup.setSelected(UpdatePreferences.load(configModel).checkOnStartup());
        }
        if (chkSyntaxCheckOnSave != null) {
            chkSyntaxCheckOnSave.setSelected(configModel.isSyntaxCheckOnSave());
        }
        if (chkShowLineNumbers != null) {
            chkShowLineNumbers.setSelected(configModel.isShowLineNumbers());
        }
        if (chkShowMinimap != null) {
            chkShowMinimap.setSelected(configModel.isShowMinimap());
        }
        if (chkWrapLines != null) {
            chkWrapLines.setSelected(configModel.isWordWrap());
        }
        if (chkIndentGuides != null) chkIndentGuides.setSelected(configModel.isIndentGuides());
        if (chkShowWhitespace != null) chkShowWhitespace.setSelected(configModel.isShowWhitespace());
        if (chkHighlightOccurrences != null) chkHighlightOccurrences.setSelected(configModel.isHighlightOccurrences());
        if (spColumnRuler != null && spColumnRuler.getValueFactory() != null) {
            spColumnRuler.getValueFactory().setValue(configModel.getColumnRuler());
        }
        if (chkTrimTrailingWhitespace != null) chkTrimTrailingWhitespace.setSelected(configModel.isTrimTrailingWhitespaceOnSave());
        if (chkInsertFinalNewline != null) chkInsertFinalNewline.setSelected(configModel.isInsertFinalNewlineOnSave());
        if (spEditorZoom != null && spEditorZoom.getValueFactory() != null) {
            spEditorZoom.getValueFactory().setValue(configModel.getEditorZoom());
        }

        loadCompilerChoiceFromConfig();
        loadZ88dkFromConfig();
        loadGbdkOptsFromConfig();
        loadMakeOptsFromConfig();
        loadGccOptsFromConfig();
        loadCc65OptsFromConfig();
        loadProjectDetectionPrefsFromConfig();
        if (txtMarketplaceUrl != null) {
            txtMarketplaceUrl.setText(configModel.getConfigProperty("marketplace_catalog_url", PluginMarketplaceService.DEFAULT_MARKETPLACE_URL));
        }

        loadGithubFromConfig();

        loadAiFromFile();

        if (btnGuardarWorkspace != null) {
            boolean hasActiveProject = (projectRoot != null && projectRoot.isDirectory());
            btnGuardarWorkspace.setVisible(hasActiveProject);
            btnGuardarWorkspace.setManaged(hasActiveProject);
        }

        refreshTexts();
        markAllSaved();
        // Algunos controles terminan de rellenarse en el siguiente pulso.
        Platform.runLater(this::markAllSaved);
    }

    /**
     * Configura el callback que se ejecuta al cambiar el idioma.
     * @param callback
     */
    public void setOnLanguageChanged(Runnable callback) { this.onLanguageChanged = callback; }

    /**
     * Configura el callback que re-aplica el tema y la apariencia en el
     * editor principal tras guardar la pestaña Apariencia. Se invoca siempre,
     * incluso cuando el id de tema/apariencia no cambia y por tanto los
     * listeners de propiedad no se disparan.
     * @param callback
     */
    public void setOnAppearanceApplied(Runnable callback) { this.onAppearanceApplied = callback; }

    /**
     * Configura el callback que se ejecuta al cerrar la ventana de configuración.
     * @param callback
     */
    public void setOnCloseCallback(Runnable callback) { this.onCloseCallback = callback; }

    /**
     * Configura el callback que se ejecuta al guardar los ajustes del asistente IA.
     * @param callback
     */
    public void setOnAiSettingsChanged(Runnable callback) { this.onAiSettingsChanged = callback; }

    /**
     * Inicializa el controlador de configuración.
     */
    @FXML
    public void initialize() {
        loadConfigFromDisk();

        if (lblError != null) {
            lblError.setText("");
        }

        configureCompilerCombos();

        // Si no existe, crear carpeta de plugins
        try { pluginApplicationService.ensurePluginsDir(pluginsDir); } catch (Exception ignored) {}

        // Configurar lista de plugins
        if (lstPlugins != null) {
            lstPlugins.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> onPluginSelected(newV));
        }

        if (lstMarketplacePlugins != null) {
            lstMarketplacePlugins.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> onMarketplaceSelected());
        }

        updatePluginButtons(null);
        updateMarketplaceButtons(null);

        refreshPluginsList();
        refreshMarketplaceList();

        reloadFromModel();
    }

    /**
     * Refrescar la lista de plugins en la interfaz de usuario.
     */
    private void refreshPluginsList() {
        if (lstPlugins == null) return;

        String selectedJar = null;
        PluginInfo selectedInfo = getSelectedPluginInfo();
        if (selectedInfo != null) selectedJar = selectedInfo.jarName;

        PluginManager pm = getPluginManager();

        discoveredPlugins = pluginApplicationService.discoverPlugins(pm);

        List<String> display = discoveredPlugins.stream().map(i -> String.format("%s %s", i.jarName, i.enabled ? "(habilitado)" : "(deshabilitado)"))
            .collect(Collectors.toList());

        lstPlugins.getItems().setAll(display);

        lblPluginInfo.setText(display.isEmpty()
            ? tr("config.plugins.noneInstalled", "No hay plugins instalados.")
            : tr("config.plugins.selectForDetails", "Selecciona un plugin para ver detalles."));

        if (selectedJar != null) {
            selectJarInList(selectedJar);
        } else {
            updatePluginButtons(null);
        }
    }

    /**
     * Maneja la selección de un plugin en la lista.
     * @param display Texto mostrado del plugin seleccionado.
     */
    private void onPluginSelected(String display) {
        PluginInfo pi = getSelectedPluginInfo();

        if (pi == null) {
            lblPluginInfo.setText(tr("config.plugins.infoUnavailable", "Informacion no disponible"));
            updatePluginButtons(null);
            return;
        }

        String infoText = tr("config.plugins.info.jar", "Jar") + ": "
                        + pi.jarName + "\n" + tr("config.plugins.info.state", "Estado") + ": "
                        + (pi.enabled
                            ? tr("config.plugins.state.enabled", "Habilitado")
                            : tr("config.plugins.state.disabled", "Deshabilitado"))
                        + "\n" + tr("config.plugins.info.implementations", "Implementaciones") + ": "
                        + String.join(", ", pi.implNames);

        lblPluginInfo.setText(infoText);
        updatePluginButtons(pi);
    }

    /**
     * Refrescar la lista de plugins desde el disco.
     * @param event
     */
    @FXML
    public void onRefreshPlugins(ActionEvent event) {
        if (pluginsReloading) return;

        setPluginsReloading(true);
        // Ejecutar en el siguiente ciclo para que el spinner llegue a renderizarse.
        Platform.runLater(() -> {
            PluginManager pm = getPluginManager();

            try {
                pluginApplicationService.reloadPlugins(pm);
                refreshPluginsList();
            } finally {
                setPluginsReloading(false);
            }
        });
    }

    private void setPluginsReloading(boolean reloading) {
        pluginsReloading = reloading;

        if (btnRefreshPlugins != null) btnRefreshPlugins.setDisable(reloading);
        PluginInfo selected = getSelectedPluginInfo();
        if (btnEnable != null) btnEnable.setDisable(reloading || selected == null || selected.enabled);
        if (btnDisable != null) btnDisable.setDisable(reloading || selected == null || !selected.enabled);
        if (btnRemovePlugin != null) btnRemovePlugin.setDisable(reloading || selected == null);
        if (btnInstallPlugin != null) btnInstallPlugin.setDisable(reloading);
        if (progressPluginsReload != null) {
            progressPluginsReload.setVisible(reloading);
            progressPluginsReload.setManaged(reloading);
        }

        if (lblPluginInfo != null) {
            if (reloading) {
                String lang = configModel.getConfigProperty("idioma", "es");
                ResourceBundle bundle = ResourceBundle.getBundle("i18n.MessagesBundle", Locale.forLanguageTag(lang));
                lblPluginInfo.setText(bundle.containsKey("config.plugins.reloading")
                    ? bundle.getString("config.plugins.reloading")
                    : "Recargando plugins...");
            } else {
                PluginInfo info = getSelectedPluginInfo();
                if (info == null) {
                    if (lstPlugins != null && !lstPlugins.getItems().isEmpty()) {
                        lblPluginInfo.setText(tr("config.plugins.selectForDetails", "Selecciona un plugin para ver detalles."));
                    }
                } else {
                    onPluginSelected(lstPlugins != null ? lstPlugins.getSelectionModel().getSelectedItem() : null);
                }
            }
        }
    }

    private String tr(String key, String fallback) {
        String lang = configModel.getConfigProperty("idioma", "es");
        ResourceBundle bundle = ResourceBundle.getBundle("i18n.MessagesBundle", Locale.forLanguageTag(lang));
        return bundle.containsKey(key) ? bundle.getString(key) : fallback;
    }

    private String trFmt(String key, String fallback, Object... args) {
        return java.text.MessageFormat.format(tr(key, fallback), args);
    }

    /**
     * Abrir la carpeta de plugins en el explorador de archivos.
     * @param event
     */
    @FXML
    public void onOpenPluginsFolder(ActionEvent event) {

        try {
            pluginApplicationService.ensurePluginsDir(pluginsDir);

            Desktop.getDesktop().open(pluginsDir);

        } catch (Exception e) { AppLogger.error("ConfigController", "Error en onOpenPluginsFolder", e); }
    }

    /**
     * Instalar un nuevo plugin desde un archivo JAR.
     * @param event
     */
    @FXML
    public void onInstallPlugin(ActionEvent event) {

        FileChooser fc = new FileChooser();

        fc.setTitle(tr("config.plugins.install.dialogTitle", "Seleccionar JAR de plugin"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JAR files", "*.jar"));

        File selected = fc.showOpenDialog(btnInstallPlugin.getScene().getWindow());

        if (selected != null) {
            try {
                pluginApplicationService.installPluginJar(selected, pluginsDir);
                UserActionMonitor.pluginInstalled(selected.getName());

                refreshPluginsList();

            } catch (Exception e) { AppLogger.error("ConfigController", "Error en onInstallPlugin", e); }
        }
    }

    /**
     * Habilitar un plugin seleccionado.
     * @param event
     */
    @FXML
    public void onEnablePlugin(ActionEvent event) {
        PluginInfo pi = getSelectedPluginInfo();
        if (pi == null) return;

        // Evita recargas innecesarias que provocan duplicado de UI en plugins no idempotentes.
        if (pi.enabled) {
            updatePluginButtons(pi);
            return;
        }

        PluginManager pm = getPluginManager();
        String jarName = pi.jarName;

        pluginApplicationService.setPluginEnabledAndReload(pm, jarName, true);

        UserActionMonitor.pluginEnabled(jarName);

        refreshPluginsList();
        selectJarInList(jarName);
    }

    /**
     * Deshabilitar un plugin seleccionado.
     * @param event
     */
    @FXML
    public void onDisablePlugin(ActionEvent event) {
        PluginInfo pi = getSelectedPluginInfo();
        if (pi == null) return;

        if (!pi.enabled) {
            updatePluginButtons(pi);
            return;
        }

        String jarName = pi.jarName;
        PluginManager pm = getPluginManager();

        pluginApplicationService.setPluginEnabledAndReload(pm, jarName, false);

        UserActionMonitor.pluginDisabled(jarName);


        refreshPluginsList();
        selectJarInList(jarName);
    }

    @FXML
    public void onRemovePlugin(ActionEvent event) {
        PluginInfo pi = getSelectedPluginInfo();
        if (pi == null || pluginsReloading) return;

        if (!confirmPluginRemoval(pi.jarName)) {
            return;
        }

        PluginManager pm = getPluginManager();
        if (pm != null) {
            pm.setJarEnabled(pi.jarName, false);
        }

        boolean deleted = pluginApplicationService.deletePluginJar(pluginsDir, pi.jarName);
        if (!deleted) {
            if (lblPluginInfo != null) {
                lblPluginInfo.setText(tr("config.plugins.remove.error", "No se pudo eliminar el plugin seleccionado."));
            }
            return;
        }

        pluginApplicationService.reloadPlugins(pm);
        UserActionMonitor.pluginDisabled(pi.jarName);

        refreshPluginsList();
        if (lblPluginInfo != null) {
            lblPluginInfo.setText(tr("config.plugins.remove.ok", "Plugin eliminado correctamente."));
        }
    }

    private PluginInfo getSelectedPluginInfo() {
        if (lstPlugins == null) return null;

        int idx = lstPlugins.getSelectionModel().getSelectedIndex();
        if (idx < 0 || idx >= discoveredPlugins.size()) return null;

        return discoveredPlugins.get(idx);
    }

    private void updatePluginButtons(PluginInfo info) {
        if (btnEnable == null || btnDisable == null) return;

        if (pluginsReloading) {
            btnEnable.setDisable(true);
            btnDisable.setDisable(true);
            if (btnRemovePlugin != null) btnRemovePlugin.setDisable(true);
            return;
        }

        if (info == null) {
            btnEnable.setDisable(true);
            btnDisable.setDisable(true);
            if (btnRemovePlugin != null) btnRemovePlugin.setDisable(true);
            return;
        }

        btnEnable.setDisable(info.enabled);
        btnDisable.setDisable(!info.enabled);
        if (btnRemovePlugin != null) btnRemovePlugin.setDisable(false);
    }

    private boolean confirmPluginRemoval(String jarName) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(tr("config.plugins.remove.confirm.title", "Confirmar eliminacion"));
        alert.setHeaderText(tr("config.plugins.remove.confirm.header", "Vas a eliminar un plugin instalado."));
        alert.setContentText(
            tr("config.plugins.remove.confirm.body", "Plugin") + ": " + safe(jarName, "-") + "\n"
                + tr("config.plugins.remove.confirm.warning", "Esta accion no se puede deshacer.")
        );

        if (btnRemovePlugin != null && btnRemovePlugin.getScene() != null) {
            alert.initOwner(btnRemovePlugin.getScene().getWindow());
        }

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    private void selectJarInList(String jarName) {
        if (jarName == null || lstPlugins == null) return;

        for (int i = 0; i < discoveredPlugins.size(); i++) {
            PluginInfo info = discoveredPlugins.get(i);
            if (!jarName.equals(info.jarName)) continue;
            lstPlugins.getSelectionModel().select(i);
            onPluginSelected(lstPlugins.getSelectionModel().getSelectedItem());
            return;
        }
    }

    @FXML
    public void onRefreshMarketplace(ActionEvent event) {
        refreshMarketplaceList();
    }

    private boolean saveMarketplaceUrl() {
        String current = txtMarketplaceUrl != null ? txtMarketplaceUrl.getText() : "";
        String normalized = current != null && !current.isBlank()
            ? current.trim()
            : PluginMarketplaceService.DEFAULT_MARKETPLACE_URL;

        configModel.setConfigProperty("marketplace_catalog_url", normalized);
        persistConfig();

        if (txtMarketplaceUrl != null) {
            txtMarketplaceUrl.setText(normalized);
        }

        if (lblMarketplaceInfo != null) {
            lblMarketplaceInfo.setText(tr("config.plugins.marketplace.url.saved", "URL del marketplace guardada."));
        }
        return true;
    }

    private void refreshMarketplaceList() {
        if (marketplaceLoading) return;

        setMarketplaceLoading(true);

        new Thread(() -> {
            try {
                String marketplaceUrl = configModel.getConfigProperty("marketplace_catalog_url", PluginMarketplaceService.DEFAULT_MARKETPLACE_URL);
                List<PluginMarketplaceItem> items = pluginMarketplaceService.fetchCatalog(marketplaceUrl);
                Platform.runLater(() -> applyMarketplaceItems(items));
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    marketplacePlugins = Collections.emptyList();
                    if (lstMarketplacePlugins != null) lstMarketplacePlugins.getItems().clear();
                    if (lblMarketplaceInfo != null) {
                        lblMarketplaceInfo.setText(tr("config.plugins.marketplace.error", "No se pudo cargar el marketplace.") + "\n" + ex.getMessage());
                    }
                    updateMarketplaceButtons(null);
                    setMarketplaceLoading(false);
                });
            }
        }, "marketplace-refresh-thread").start();
    }

    private void applyMarketplaceItems(List<PluginMarketplaceItem> items) {
        marketplacePlugins = items != null ? new ArrayList<>(items) : Collections.emptyList();

        if (lstMarketplacePlugins != null) {
            List<String> display = marketplacePlugins.stream().map(PluginMarketplaceItem::displayLine).collect(Collectors.toList());
            lstMarketplacePlugins.getItems().setAll(display);
        }

        if (lblMarketplaceInfo != null) {
            lblMarketplaceInfo.setText(marketplacePlugins.isEmpty()
                ? tr("config.plugins.marketplace.empty", "No hay plugins publicados en el marketplace.")
                : tr("config.plugins.marketplace.select", "Selecciona un plugin del marketplace para ver detalles."));
        }

        if (lstMarketplacePlugins != null && !lstMarketplacePlugins.getItems().isEmpty()) {
            lstMarketplacePlugins.getSelectionModel().selectFirst();
            onMarketplaceSelected();
        } else {
            updateMarketplaceButtons(null);
        }

        setMarketplaceLoading(false);
    }

    private void onMarketplaceSelected() {
        PluginMarketplaceItem item = getSelectedMarketplaceItem();
        updateMarketplaceButtons(item);

        if (lblMarketplaceInfo == null) return;
        if (item == null) {
            lblMarketplaceInfo.setText(tr("config.plugins.marketplace.select", "Selecciona un plugin del marketplace para ver detalles."));
            return;
        }

        String verified = item.verified()
            ? tr("config.plugins.marketplace.verifiedYes", "Si")
            : tr("config.plugins.marketplace.verifiedNo", "No");

        lblMarketplaceInfo.setText(
            tr("config.plugins.marketplace.info.name", "Nombre") + ": " + safe(item.name(), item.id()) + "\n"
                + tr("config.plugins.marketplace.info.version", "Version") + ": " + safe(item.version(), "-") + "\n"
                + tr("config.plugins.marketplace.info.author", "Autor") + ": " + safe(item.author(), "-") + "\n"
                + tr("config.plugins.marketplace.info.category", "Categoria") + ": " + safe(item.category(), "-") + "\n"
                + tr("config.plugins.marketplace.info.size", "Tamano") + ": " + safe(item.fileSize(), "-") + "\n"
                + tr("config.plugins.marketplace.info.verified", "Verificado") + ": " + verified + "\n"
                + tr("config.plugins.marketplace.info.description", "Descripcion") + ": " + safe(item.description(), "-")
        );
    }

    @FXML
    private void onRefreshMarketplaceIdiomas(ActionEvent event) {
        if (progressIdiomas != null) {
            progressIdiomas.setVisible(true);
            progressIdiomas.setManaged(true);
        }
        btnRefreshIdiomas.setDisable(true);

        new Thread(() -> {
            try {
                marketplaceLanguages = languageMarketplaceService.fetchCatalog(null);
                Platform.runLater(() -> {
                    lstMarketplaceIdiomas.getItems().clear();
                    for (LanguageMarketplaceItem item : marketplaceLanguages) {
                        lstMarketplaceIdiomas.getItems().add(item.displayLine());
                    }
                    if (progressIdiomas != null) {
                        progressIdiomas.setVisible(false);
                        progressIdiomas.setManaged(false);
                    }
                    btnRefreshIdiomas.setDisable(false);
                });
            } catch (Exception e) {
                System.err.println("Error al obtener catálogo de idiomas: " + e.getMessage());
                AppLogger.error("ConfigController", "Error en onRefreshMarketplaceIdiomas", e);
                Platform.runLater(() -> {
                    if (progressIdiomas != null) {
                        progressIdiomas.setVisible(false);
                        progressIdiomas.setManaged(false);
                    }
                    btnRefreshIdiomas.setDisable(false);
                    Alert alert = new Alert(Alert.AlertType.ERROR);
                    alert.setTitle(tr("config.languages.downloadError.title", "Error Marketplace"));
                    alert.setHeaderText(tr("config.languages.downloadError.header", "No se pudo descargar el catálogo de idiomas"));
                    alert.setContentText(e.getMessage());
                    alert.showAndWait();
                });
            }
        }).start();
    }

    @FXML
    private void onInstallMarketplaceIdioma(ActionEvent event) {
        int idx = lstMarketplaceIdiomas.getSelectionModel().getSelectedIndex();
        if (idx < 0 || idx >= marketplaceLanguages.size()) {
            return;
        }

        LanguageMarketplaceItem item = marketplaceLanguages.get(idx);
        
        if (progressIdiomas != null) {
            progressIdiomas.setVisible(true);
            progressIdiomas.setManaged(true);
        }
        btnInstallIdioma.setDisable(true);

        new Thread(() -> {
            try {
                LanguageMarketplaceService.DownloadedLanguage downloaded = languageMarketplaceService.downloadLanguage(item);
                
                if (!i18nDir.exists()) i18nDir.mkdirs();
                File destFile = new File(i18nDir, downloaded.suggestedFileName());
                java.nio.file.Files.copy(downloaded.tempFile(), destFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                java.nio.file.Files.deleteIfExists(downloaded.tempFile());

                Platform.runLater(() -> {
                    if (progressIdiomas != null) {
                        progressIdiomas.setVisible(false);
                        progressIdiomas.setManaged(false);
                    }
                    btnInstallIdioma.setDisable(false);
                    
                    // Recargar idiomas en el service
                    languageService.setExternalI18nDir(i18nDir);
                    
                    // Actualizar combo box de idiomas en la UI
                    loadLanguageSelectionsFromConfig();

                    Alert alert = new Alert(Alert.AlertType.INFORMATION);
                    alert.setTitle(tr("config.languages.installed.title", "Idioma instalado"));
                    alert.setHeaderText(null);
                    alert.setContentText(trFmt("config.languages.installed.content", "El idioma {0} ha sido instalado correctamente. Ya puedes seleccionarlo en el menú desplegable.", item.name()));
                    alert.showAndWait();
                });
            } catch (Exception e) {
                System.err.println("Error al instalar idioma: " + e.getMessage());
                AppLogger.error("ConfigController", "Error en onInstallMarketplaceIdioma", e);
                Platform.runLater(() -> {
                    if (progressIdiomas != null) {
                        progressIdiomas.setVisible(false);
                        progressIdiomas.setManaged(false);
                    }
                    btnInstallIdioma.setDisable(false);
                    Alert alert = new Alert(Alert.AlertType.ERROR);
                    alert.setTitle(tr("config.languages.installError.title", "Error de instalación"));
                    alert.setHeaderText(tr("config.languages.installError.header", "No se pudo instalar el idioma"));
                    alert.setContentText(e.getMessage());
                    alert.showAndWait();
                });
            }
        }).start();
    }

    @FXML
    public void onInstallMarketplacePlugin(ActionEvent event) {
        PluginMarketplaceItem item = getSelectedMarketplaceItem();
        if (item == null || marketplaceLoading) return;

        if (!confirmMarketplaceInstall(item)) {
            if (lblMarketplaceInfo != null) {
                lblMarketplaceInfo.setText(tr("config.plugins.marketplace.install.cancelled", "Instalacion cancelada por el usuario."));
            }
            return;
        }

        setMarketplaceLoading(true);
        if (lblMarketplaceInfo != null) {
            lblMarketplaceInfo.setText(tr("config.plugins.marketplace.installing", "Descargando e instalando plugin...") + "\n" + safe(item.name(), item.id()));
        }

        new Thread(() -> {
            try {
                PluginMarketplaceService.DownloadedPlugin downloaded = pluginMarketplaceService.downloadPlugin(item);
                File installed = pluginApplicationService.installPluginJar(downloaded.tempFile(), pluginsDir, downloaded.suggestedFileName());
                pluginApplicationService.reloadPlugins(getPluginManager());
                UserActionMonitor.pluginInstalled(installed.getName());

                Platform.runLater(() -> {
                    refreshPluginsList();
                    if (lblMarketplaceInfo != null) {
                        lblMarketplaceInfo.setText(tr("config.plugins.marketplace.install.ok", "Plugin instalado correctamente.") + "\n" + installed.getName());
                    }
                    setMarketplaceLoading(false);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    if (lblMarketplaceInfo != null) {
                        lblMarketplaceInfo.setText(tr("config.plugins.marketplace.install.error", "No se pudo instalar el plugin.") + "\n" + ex.getMessage());
                    }
                    setMarketplaceLoading(false);
                });
            }
        }, "marketplace-install-thread").start();
    }


    private PluginMarketplaceItem getSelectedMarketplaceItem() {
        if (lstMarketplacePlugins == null) return null;

        int idx = lstMarketplacePlugins.getSelectionModel().getSelectedIndex();
        if (idx < 0 || idx >= marketplacePlugins.size()) return null;

        return marketplacePlugins.get(idx);
    }

    private void updateMarketplaceButtons(PluginMarketplaceItem item) {
        boolean disableInstall = marketplaceLoading || item == null;
        if (btnMarketplaceInstall != null) btnMarketplaceInstall.setDisable(disableInstall);
        if (btnMarketplaceRefresh != null) btnMarketplaceRefresh.setDisable(marketplaceLoading);
    }

    private void setMarketplaceLoading(boolean loading) {
        marketplaceLoading = loading;
        updateMarketplaceButtons(getSelectedMarketplaceItem());
        if (progressMarketplace != null) {
            progressMarketplace.setVisible(loading);
            progressMarketplace.setManaged(loading);
        }
    }

    private String safe(String value, String fallback) {
        return value != null && !value.isBlank() ? value : fallback;
    }

    private boolean confirmMarketplaceInstall(PluginMarketplaceItem item) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(tr("config.plugins.marketplace.confirm.title", "Confirmar instalacion"));
        alert.setHeaderText(tr("config.plugins.marketplace.confirm.header", "Vas a instalar un plugin desde el marketplace."));
        alert.setContentText(
            tr("config.plugins.marketplace.confirm.body", "Plugin") + ": " + safe(item.name(), item.id()) + "\n"
            + tr("config.plugins.marketplace.confirm.version", "Version") + ": " + safe(item.version(), "-") + "\n"
            + tr("config.plugins.marketplace.confirm.url", "URL") + ": " + safe(item.downloadUrl(), "-")
        );

        if (btnMarketplaceInstall != null && btnMarketplaceInstall.getScene() != null) {
            alert.initOwner(btnMarketplaceInstall.getScene().getWindow());
        }

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    @FXML
    public void onSaveWorkspace(ActionEvent event) {
        if (projectRoot == null || !projectRoot.isDirectory()) {
            showError(tr("config.workspace.noProject", "No hay un proyecto activo para guardar el workspace."));
            return;
        }

        WorkspaceModel workspace = configModel.getActiveWorkspace();
        if (workspace == null) {
            workspace = new WorkspaceModel();
            workspace.setProjectName(projectRoot.getName());
            configModel.setActiveWorkspace(workspace);
        }

        // Capturar estado actual de la UI de compilación
        captureCompilerSettingsToWorkspace(workspace);

        workspaceService.saveWorkspace(projectRoot, workspace);
        showError("");
        
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(tr("config.workspace.saved.title", "Workspace guardado"));
        alert.setHeaderText(null);
        alert.setContentText(tr("config.workspace.saved.content", "La configuración se ha guardado en workspace.json del proyecto."));
        alert.showAndWait();
    }

    private void captureCompilerSettingsToWorkspace(WorkspaceModel workspace) {
        CompilerChoice choice = comboCompilador != null ? comboCompilador.getValue() : null;
        if (choice == null) choice = CompilerChoice.GBDK;
        workspace.setSetting("compilador_seleccionado", choice.compiler());
        if (choice.cc65Target() != null) workspace.setSetting("cc65_target", choice.cc65Target());

        // GBDK
        if (comboGbdkOptLevel != null) workspace.setSetting("gbdk_opt_level", comboGbdkOptLevel.getSelectionModel().getSelectedItem());
        if (chkGbdkOptSpeed != null) workspace.setSetting("gbdk_opt_speed", String.valueOf(chkGbdkOptSpeed.isSelected()));
        if (chkGbdkOptSize != null) workspace.setSetting("gbdk_opt_size", String.valueOf(chkGbdkOptSize.isSelected()));
        if (chkGbdkUseLcc != null) workspace.setSetting(CompileCommandService.GBDK_DRIVER_KEY, gbdkDriverValue());
        if (txtGbdkDefines != null) workspace.setSetting("gbdk_defines", txtGbdkDefines.getText());
        if (txtGbdkIncludes != null) workspace.setSetting("gbdk_includes", txtGbdkIncludes.getText());
        if (txtGbdkExtraArgs != null) workspace.setSetting("gbdk_extra_args", txtGbdkExtraArgs.getText());

        // Z88DK
        rememberShownZ88dkOptions();
        z88dkOptions.forEach((platform, options) -> options.toSettings(platform).forEach(workspace::setSetting));
        editedZ88dkBins().forEach((platform, bin) -> workspace.setSetting(platform.binKey(), bin));

        // Makefile
        if (txtMakeExecutable != null) workspace.setSetting("make_executable", txtMakeExecutable.getText());
        if (txtMakeBuildTarget != null) workspace.setSetting("make_build_target", txtMakeBuildTarget.getText());
        if (txtMakeRunTarget != null) workspace.setSetting("make_run_target", txtMakeRunTarget.getText());
        if (txtMakeExtraArgs != null) workspace.setSetting("make_extra_args", txtMakeExtraArgs.getText());

        // GCC / C nativo
        if (txtGccBin != null) workspace.setSetting("gcc_bin", txtGccBin.getText());
        if (comboGccOptLevel != null) workspace.setSetting("gcc_opt_level", comboGccOptLevel.getSelectionModel().getSelectedItem());
        if (txtGccDefines != null) workspace.setSetting("gcc_defines", txtGccDefines.getText());
        if (txtGccIncludes != null) workspace.setSetting("gcc_includes", txtGccIncludes.getText());
        if (txtGccExtraArgs != null) workspace.setSetting("gcc_extra_args", txtGccExtraArgs.getText());

        // CC65 y emuladores
        if (txtCc65Bin != null) workspace.setSetting("cc65_bin", txtCc65Bin.getText());
        if (txtAltirraBin != null) workspace.setSetting("altirra_bin", txtAltirraBin.getText());
        if (txtViceBin != null) workspace.setSetting("vice_bin", txtViceBin.getText());
        if (comboCc65OptLevel != null) workspace.setSetting("cc65_opt_level", comboCc65OptLevel.getSelectionModel().getSelectedItem());
        if (txtCc65Defines != null) workspace.setSetting("cc65_defines", txtCc65Defines.getText());
        if (txtCc65Includes != null) workspace.setSetting("cc65_includes", txtCc65Includes.getText());
        if (txtCc65ExtraArgs != null) workspace.setSetting("cc65_extra_args", txtCc65ExtraArgs.getText());
    }

    /**
     * Cuando hay un proyecto activo, guarda la configuración de compilación capturada
     * en el workspace del proyecto (workspace.json) para que sea específica del proyecto
     * en lugar de quedar solo en la configuración global.
     */
    private void persistCompilerSettingsToActiveWorkspace() {
        if (projectRoot == null || !projectRoot.isDirectory()) return;

        WorkspaceModel workspace = configModel.getActiveWorkspace();
        if (workspace == null) {
            workspace = new WorkspaceModel();
            workspace.setProjectName(projectRoot.getName());
            configModel.setActiveWorkspace(workspace);
        }

        captureCompilerSettingsToWorkspace(workspace);
        workspaceService.saveWorkspace(projectRoot, workspace);
    }

    private boolean saveCompiler() {
        CompilerChoice choice = comboCompilador != null ? comboCompilador.getValue() : null;
        if (choice == null) {
            showError(tr("config.compiler.required", "Debe seleccionar un compilador."));
            return false;
        }

        String z88dkBin = textOf(txtZ88dkBin);
        if (choice.isZ88dk() && !z88dkBin.isEmpty() && !new File(z88dkBin).exists()) {
            selectOptionsTab(tabCompilerZ88dk);
            showError(tr("config.compiler.z88dk.invalidPath", "Debe especificar una ruta válida para el bin de Z88DK, o dejarla vacía para usar la copia integrada en libs/devkits/z88dk."));
            return false;
        }

        rememberShownZ88dkOptions();
        for (Map.Entry<Z88dkPlatform, Z88dkPlatformOptions> entry : z88dkOptions.entrySet()) {
            if (!entry.getValue().hasValidTarget()) {
                selectOptionsTab(tabCompilerZ88dk);
                selectZ88dkPlatform(entry.getKey());
                showError(tr("config.compiler.z88dk.target.invalid", "El target de Z88DK debe empezar por '+' (ejemplo: +zx)."));
                return false;
            }
        }

        if (!storeMakeOpts()) {
            selectOptionsTab(tabCompilerMakefile);
            return false;
        }
        storeGbdkOpts();
        storeZ88dkOpts();
        storeGccOpts();
        storeCc65Opts();
        storeProjectDetectionPrefs();

        configModel.setConfigProperty("compilador_seleccionado", choice.compiler());
        if (choice.isZ88dk()) configModel.setConfigProperty("z88dk_profile", choice.z88dkPlatform().profile());
        if (choice.cc65Target() != null) configModel.setConfigProperty("cc65_target", choice.cc65Target());
        configModel.setConfigProperty("emulador_seleccionado", choice.emulator());

        persistConfig();
        persistCompilerSettingsToActiveWorkspace();
        UserActionMonitor.compilerChanged(choice.compiler());
        return true;
    }

    private void selectOptionsTab(Tab tab) {
        if (tabPaneCompilerOptions != null && tab != null) tabPaneCompilerOptions.getSelectionModel().select(tab);
    }

    private static String textOf(TextField field) {
        return field == null || field.getText() == null ? "" : field.getText().trim();
    }

    private boolean saveEmulators() {
        configModel.setConfigProperty("altirra_bin", textOf(txtAltirraBin));
        configModel.setConfigProperty("vice_bin", textOf(txtViceBin));
        persistConfig();
        persistCompilerSettingsToActiveWorkspace();
        return true;
    }

    /** Prepara los selectores de compilador y de plataforma de Z88DK (una sola vez). */
    private void configureCompilerCombos() {
        if (comboCompilador != null) {
            comboCompilador.setConverter(labels(choice -> choice.labelKey() == null
                ? choice.defaultLabel()
                : tr(choice.labelKey(), choice.defaultLabel())));
            comboCompilador.valueProperty().addListener((obs, oldChoice, choice) -> {
                if (!syncingCompilerUi) showOptionsFor(choice);
            });
        }
        if (comboZ88dkPlatform != null) {
            comboZ88dkPlatform.setConverter(labels(Z88dkPlatform::displayName));
            comboZ88dkPlatform.getItems().setAll(Z88dkPlatform.values());
            comboZ88dkPlatform.valueProperty().addListener((obs, oldPlatform, platform) -> showZ88dkPlatform(platform));
        }
        if (comboZ88dkClib != null) comboZ88dkClib.getItems().setAll(ConfigModel.getSupportedZ88dkClibOptions());
        // Sus valores cambian al elegir otra plataforma: los cambios sin guardar se
        // miran en z88dkOptions, no en los campos.
        FormChangeTracker.ignore(comboZ88dkPlatform);
        FormChangeTracker.ignore(boxZ88dkOptions);
    }

    private static <T> StringConverter<T> labels(Function<T, String> label) {
        return new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : label.apply(value);
            }

            @Override
            public T fromString(String text) {
                throw new UnsupportedOperationException("selector no editable");
            }
        };
    }

    private void loadCompilerChoiceFromConfig() {
        CompilerChoice choice = CompilerChoice.fromConfig(
            configModel.getConfigProperty("compilador_seleccionado", ConfigModel.COMPILER_GBDK),
            configModel.getConfigProperty("z88dk_profile", ConfigModel.Z88DK_PROFILE_SPECTRUM),
            configModel.getConfigProperty("cc65_target", ConfigModel.CC65_TARGET_ATARI));
        selectCompiler(choice);
        showOptionsFor(choice);
    }

    /** Rellena el selector (sus textos dependen del idioma) y deja {@code choice} elegido. */
    private void selectCompiler(CompilerChoice choice) {
        if (comboCompilador == null) return;
        syncingCompilerUi = true;
        try {
            comboCompilador.getItems().setAll(CompilerChoice.values());
            comboCompilador.setValue(null);
            comboCompilador.setValue(choice);
        } finally {
            syncingCompilerUi = false;
        }
    }

    /** Abre la subpestaña con las opciones del compilador elegido. */
    private void showOptionsFor(CompilerChoice choice) {
        if (choice == null) return;
        if (tabPaneCompilerOptions != null) {
            tabPaneCompilerOptions.getSelectionModel().select(switch (choice) {
                case GBDK -> tabCompilerGbdk;
                case Z88DK_SPECTRUM, Z88DK_CPC, Z88DK_SMS, Z88DK_GAME_GEAR, Z88DK_MSX -> tabCompilerZ88dk;
                case CC65_ATARI, CC65_C64, CC65_NES -> tabCompilerCc65;
                case GCC -> tabCompilerGcc;
                case MAKEFILE -> tabCompilerMakefile;
            });
        }
        if (choice.isZ88dk()) selectZ88dkPlatform(choice.z88dkPlatform());
        showError("");
    }

    /**
     * Mostrar mensaje de error en el diálogo de configuración.
     * @param message Mensaje de error
     */
    private void showError(String message) {
        if (lblError != null) {
            lblError.setText(message);
        }
    }

    @FXML
    public void onProjectDetectionAutoApplyChanged(ActionEvent event) {
        updateProjectDetectionControlsState();
        showError("");
    }

    private void loadGbdkOptsFromConfig() {
        if (comboGbdkOptLevel != null) {
            comboGbdkOptLevel.getItems().setAll(ConfigModel.GBDK_OPT_LEVELS);
            String selected = configModel.getConfigProperty("gbdk_opt_level", ConfigModel.GBDK_OPT_NONE);
            comboGbdkOptLevel.getSelectionModel().select(selected);
        }
        if (chkGbdkOptSpeed != null) {
            chkGbdkOptSpeed.setSelected(Boolean.parseBoolean(configModel.getConfigProperty("gbdk_opt_speed", "false")));
        }
        if (chkGbdkOptSize != null) {
            chkGbdkOptSize.setSelected(Boolean.parseBoolean(configModel.getConfigProperty("gbdk_opt_size", "false")));
        }
        if (chkGbdkUseLcc != null) {
            chkGbdkUseLcc.setSelected(CompileCommandService.GBDK_DRIVER_LCC.equalsIgnoreCase(configModel.getConfigProperty(
                CompileCommandService.GBDK_DRIVER_KEY, CompileCommandService.GBDK_DRIVER_SAMARUC)));
        }
        if (txtGbdkDefines != null) {
            txtGbdkDefines.setText(configModel.getConfigProperty("gbdk_defines", ""));
        }
        if (txtGbdkIncludes != null) {
            txtGbdkIncludes.setText(configModel.getConfigProperty("gbdk_includes", ""));
        }
        if (txtGbdkExtraArgs != null) {
            txtGbdkExtraArgs.setText(configModel.getConfigProperty("gbdk_extra_args", ""));
        }
    }

    private String gbdkDriverValue() {
        return chkGbdkUseLcc != null && chkGbdkUseLcc.isSelected()
            ? CompileCommandService.GBDK_DRIVER_LCC
            : CompileCommandService.GBDK_DRIVER_SAMARUC;
    }

    private void storeGbdkOpts() {
        String optLevel  = comboGbdkOptLevel != null && comboGbdkOptLevel.getValue() != null
                           ? comboGbdkOptLevel.getValue() : ConfigModel.GBDK_OPT_NONE;
        boolean optSpeed = chkGbdkOptSpeed != null && chkGbdkOptSpeed.isSelected();
        boolean optSize  = chkGbdkOptSize  != null && chkGbdkOptSize.isSelected();

        configModel.setConfigProperty("gbdk_opt_level", optLevel);
        configModel.setConfigProperty("gbdk_opt_speed", Boolean.toString(optSpeed));
        configModel.setConfigProperty("gbdk_opt_size",  Boolean.toString(optSize));
        configModel.setConfigProperty(CompileCommandService.GBDK_DRIVER_KEY, gbdkDriverValue());
        configModel.setConfigProperty("gbdk_defines", txtGbdkDefines != null ? txtGbdkDefines.getText().trim() : "");
        configModel.setConfigProperty("gbdk_includes", txtGbdkIncludes != null ? txtGbdkIncludes.getText().trim() : "");
        configModel.setConfigProperty("gbdk_extra_args", txtGbdkExtraArgs != null ? txtGbdkExtraArgs.getText().trim() : "");
    }

    private void loadGccOptsFromConfig() {
        if (txtGccBin != null) {
            txtGccBin.setText(configModel.getConfigProperty("gcc_bin", ""));
        }
        if (comboGccOptLevel != null) {
            comboGccOptLevel.getItems().setAll(ConfigModel.GCC_OPT_LEVELS);
            String selected = configModel.getConfigProperty("gcc_opt_level", ConfigModel.GCC_OPT_NONE);
            comboGccOptLevel.getSelectionModel().select(selected);
        }
        if (txtGccDefines != null) {
            txtGccDefines.setText(configModel.getConfigProperty("gcc_defines", ""));
        }
        if (txtGccIncludes != null) {
            txtGccIncludes.setText(configModel.getConfigProperty("gcc_includes", ""));
        }
        if (txtGccExtraArgs != null) {
            txtGccExtraArgs.setText(configModel.getConfigProperty("gcc_extra_args", ""));
        }
    }

    private void storeGccOpts() {
        String gccBin = txtGccBin != null ? txtGccBin.getText().trim() : "";
        String optLevel = comboGccOptLevel != null && comboGccOptLevel.getValue() != null
            ? comboGccOptLevel.getValue() : ConfigModel.GCC_OPT_NONE;

        configModel.setConfigProperty("gcc_bin", gccBin);
        configModel.setConfigProperty("gcc_opt_level", optLevel);
        configModel.setConfigProperty("gcc_defines", txtGccDefines != null ? txtGccDefines.getText().trim() : "");
        configModel.setConfigProperty("gcc_includes", txtGccIncludes != null ? txtGccIncludes.getText().trim() : "");
        configModel.setConfigProperty("gcc_extra_args", txtGccExtraArgs != null ? txtGccExtraArgs.getText().trim() : "");
    }

    @FXML
    public void onSeleccionarGccBin(ActionEvent event) {
        javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();

        chooser.setTitle(trFmt("config.chooser.binFolder", "Seleccionar carpeta bin de {0}", "GCC"));

        File selectedDir = chooser.showDialog(txtGccBin.getScene().getWindow());

        if (selectedDir != null) {
            txtGccBin.setText(selectedDir.getAbsolutePath());
            UserActionMonitor.compilerPathUpdated("GCC", selectedDir.getAbsolutePath());
        }
    }

    private void loadCc65OptsFromConfig() {
        if (txtCc65Bin != null) {
            txtCc65Bin.setText(configModel.getConfigProperty("cc65_bin", ""));
        }
        if (txtAltirraBin != null) {
            txtAltirraBin.setText(configModel.getConfigProperty("altirra_bin", ""));
        }
        if (txtViceBin != null) {
            txtViceBin.setText(configModel.getConfigProperty("vice_bin", ""));
        }
        if (comboCc65OptLevel != null) {
            comboCc65OptLevel.getItems().setAll(ConfigModel.CC65_OPT_LEVELS);
            String selected = configModel.getConfigProperty("cc65_opt_level", ConfigModel.CC65_OPT_NONE);
            comboCc65OptLevel.getSelectionModel().select(selected);
        }
        if (txtCc65Defines != null) {
            txtCc65Defines.setText(configModel.getConfigProperty("cc65_defines", ""));
        }
        if (txtCc65Includes != null) {
            txtCc65Includes.setText(configModel.getConfigProperty("cc65_includes", ""));
        }
        if (txtCc65ExtraArgs != null) {
            txtCc65ExtraArgs.setText(configModel.getConfigProperty("cc65_extra_args", ""));
        }
    }

    private void storeCc65Opts() {
        String cc65Bin = txtCc65Bin != null ? txtCc65Bin.getText().trim() : "";
        String optLevel = comboCc65OptLevel != null && comboCc65OptLevel.getValue() != null
            ? comboCc65OptLevel.getValue() : ConfigModel.CC65_OPT_NONE;

        configModel.setConfigProperty("cc65_bin", cc65Bin);
        configModel.setConfigProperty("cc65_opt_level", optLevel);
        configModel.setConfigProperty("cc65_defines", txtCc65Defines != null ? txtCc65Defines.getText().trim() : "");
        configModel.setConfigProperty("cc65_includes", txtCc65Includes != null ? txtCc65Includes.getText().trim() : "");
        configModel.setConfigProperty("cc65_extra_args", txtCc65ExtraArgs != null ? txtCc65ExtraArgs.getText().trim() : "");
    }

    @FXML
    public void onSeleccionarCc65Bin(ActionEvent event) {
        javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();
        chooser.setTitle(trFmt("config.chooser.binFolder", "Seleccionar carpeta bin de {0}", "CC65"));
        File selectedDir = chooser.showDialog(txtCc65Bin.getScene().getWindow());
        if (selectedDir != null) {
            txtCc65Bin.setText(selectedDir.getAbsolutePath());
            UserActionMonitor.compilerPathUpdated("CC65", selectedDir.getAbsolutePath());
        }
    }

    @FXML
    public void onSeleccionarAltirraBin(ActionEvent event) {
        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle(trFmt("config.chooser.executable", "Seleccionar ejecutable de {0}", "Altirra"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Altirra Executable", "altirra64.exe", "altirra.exe", "*.exe"));
        File selectedFile = chooser.showOpenDialog(txtAltirraBin.getScene().getWindow());
        if (selectedFile != null) {
            txtAltirraBin.setText(selectedFile.getAbsolutePath());
            UserActionMonitor.emulatorPathUpdated("Altirra", selectedFile.getAbsolutePath());
        }
    }

    @FXML
    public void onSeleccionarViceBin(ActionEvent event) {
        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle(trFmt("config.chooser.executable", "Seleccionar ejecutable de {0}", "VICE"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("VICE Executable", "x64sc.exe", "x64.exe", "x64sc", "x64", "*.exe"));
        File selectedFile = chooser.showOpenDialog(txtViceBin.getScene().getWindow());
        if (selectedFile != null) {
            txtViceBin.setText(selectedFile.getAbsolutePath());
            UserActionMonitor.emulatorPathUpdated("VICE", selectedFile.getAbsolutePath());
        }
    }

    private void loadZ88dkFromConfig() {
        for (Z88dkPlatform platform : Z88dkPlatform.values()) {
            z88dkOptions.put(platform, Z88dkPlatformOptions.load(platform, configModel::getConfigProperty));
            String bin = configModel.getConfigProperty(platform.binKey(), "");
            z88dkBins.put(platform, bin == null ? "" : bin.trim());
        }
        savedZ88dkOptions.clear();
        savedZ88dkOptions.putAll(z88dkOptions);

        boolean mixed = z88dkBins.values().stream().distinct().count() > 1;
        loadedZ88dkBin = z88dkBins.values().stream().filter(bin -> !bin.isEmpty()).findFirst().orElse("");
        if (txtZ88dkBin != null) txtZ88dkBin.setText(loadedZ88dkBin);
        if (lblZ88dkBinMixed != null) {
            lblZ88dkBinMixed.setVisible(mixed);
            lblZ88dkBinMixed.setManaged(mixed);
        }

        shownZ88dkPlatform = null;
        selectZ88dkPlatform(Z88dkPlatform.fromProfile(
            configModel.getConfigProperty("z88dk_profile", ConfigModel.Z88DK_PROFILE_SPECTRUM)));
    }

    private void selectZ88dkPlatform(Z88dkPlatform platform) {
        if (comboZ88dkPlatform != null && comboZ88dkPlatform.getValue() != platform) {
            comboZ88dkPlatform.setValue(platform);
        }
        showZ88dkPlatform(platform);
    }

    /** Pasa el formulario de Z88DK a {@code platform}, sin perder lo escrito en la anterior. */
    private void showZ88dkPlatform(Z88dkPlatform platform) {
        if (platform == null || platform == shownZ88dkPlatform) return;
        rememberShownZ88dkOptions();
        Z88dkPlatformOptions options = z88dkOptions.get(platform);
        if (options == null || boxZ88dkOptions == null) return;
        shownZ88dkPlatform = platform;
        comboZ88dkClib.setValue(options.clib());
        chkZ88dkCrtOrgCode.setSelected(options.crtOrgCode());
        chkZ88dkCrtOrgCode.setVisible(platform.crtOrgCodeSupported());
        chkZ88dkCrtOrgCode.setManaged(platform.crtOrgCodeSupported());
        txtZ88dkTarget.setText(options.target());
        txtZ88dkTarget.setPromptText(platform.defaultTarget());
        chkZ88dkCreateApp.setSelected(options.createApp());
        txtZ88dkDefines.setText(options.defines());
        txtZ88dkIncludes.setText(options.includes());
        txtZ88dkExtraArgs.setText(options.extraArgs());
    }

    private void rememberShownZ88dkOptions() {
        if (shownZ88dkPlatform == null) return;
        z88dkOptions.put(shownZ88dkPlatform, new Z88dkPlatformOptions(
            comboZ88dkClib.getValue(), chkZ88dkCrtOrgCode.isSelected(), txtZ88dkTarget.getText(),
            chkZ88dkCreateApp.isSelected(), txtZ88dkDefines.getText(), txtZ88dkIncludes.getText(),
            txtZ88dkExtraArgs.getText()));
    }

    /**
     * Rutas del bin de Z88DK por plataforma. El diálogo solo pide una: si no se ha
     * tocado, cada plataforma conserva la que tuviera; si se ha cambiado, vale para todas.
     */
    private Map<Z88dkPlatform, String> editedZ88dkBins() {
        Map<Z88dkPlatform, String> bins = new EnumMap<>(z88dkBins);
        String typed = textOf(txtZ88dkBin);
        if (txtZ88dkBin != null && !typed.equals(loadedZ88dkBin)) bins.replaceAll((platform, bin) -> typed);
        return bins;
    }

    private void loadMakeOptsFromConfig() {
        if (txtMakeExecutable != null) {
            txtMakeExecutable.setText(configModel.getConfigProperty("make_executable", ""));
        }
        if (txtMakeBuildTarget != null) {
            txtMakeBuildTarget.setText(configModel.getConfigProperty("make_build_target", ""));
        }
        if (txtMakeRunTarget != null) {
            txtMakeRunTarget.setText(configModel.getConfigProperty("make_run_target", "run"));
        }
        if (txtMakeExtraArgs != null) {
            txtMakeExtraArgs.setText(configModel.getConfigProperty("make_extra_args", ""));
        }
    }

    private boolean storeMakeOpts() {
        String makeExecutable = sanitizeMakeField(txtMakeExecutable != null ? txtMakeExecutable.getText() : "", true);
        String makeBuildTarget = sanitizeMakeField(txtMakeBuildTarget != null ? txtMakeBuildTarget.getText() : "", true);
        String makeRunTarget = sanitizeMakeField(txtMakeRunTarget != null ? txtMakeRunTarget.getText() : "run", false);
        String makeExtraArgs = sanitizeMakeField(txtMakeExtraArgs != null ? txtMakeExtraArgs.getText() : "", true);

        if (makeExecutable == null || makeBuildTarget == null || makeRunTarget == null || makeExtraArgs == null) {
            showError(tr("config.compiler.make.invalid", "Las opciones de Makefile no pueden contener saltos de linea."));
            return false;
        }

        configModel.setConfigProperty("make_executable", makeExecutable);
        configModel.setConfigProperty("make_build_target", makeBuildTarget);
        configModel.setConfigProperty("make_run_target", makeRunTarget);
        configModel.setConfigProperty("make_extra_args", makeExtraArgs);

        if (txtMakeExecutable != null) txtMakeExecutable.setText(makeExecutable);
        if (txtMakeBuildTarget != null) txtMakeBuildTarget.setText(makeBuildTarget);
        if (txtMakeRunTarget != null) txtMakeRunTarget.setText(makeRunTarget);
        if (txtMakeExtraArgs != null) txtMakeExtraArgs.setText(makeExtraArgs);

        return true;
    }

    private String sanitizeMakeField(String value, boolean allowEmpty) {
        String normalized = value != null ? value.trim() : "";

        if (normalized.contains("\n") || normalized.contains("\r")) {
            return null;
        }

        if (!allowEmpty && normalized.isEmpty()) {
            return "run";
        }

        return normalized;
    }

    private void loadProjectDetectionPrefsFromConfig() {
        if (chkProjectDetectAutoApply != null) {
            chkProjectDetectAutoApply.setSelected(Boolean.parseBoolean(configModel.getConfigProperty("project_detect_auto_apply", "true")));
        }
        if (spProjectDetectThreshold != null && spProjectDetectThreshold.getValueFactory() != null) {
            spProjectDetectThreshold.getValueFactory().setValue(parseDetectionThreshold(
                configModel.getConfigProperty("project_detect_auto_apply_threshold", "75")));
        }
        updateProjectDetectionControlsState();
    }

    private void storeProjectDetectionPrefs() {
        boolean autoApply = chkProjectDetectAutoApply != null && chkProjectDetectAutoApply.isSelected();
        commitSpinnerText(spProjectDetectThreshold);
        int threshold = spProjectDetectThreshold != null && spProjectDetectThreshold.getValue() != null
            ? spProjectDetectThreshold.getValue()
            : 75;

        configModel.setConfigProperty("project_detect_auto_apply", Boolean.toString(autoApply));
        configModel.setConfigProperty("project_detect_auto_apply_threshold", Integer.toString(threshold));

        updateProjectDetectionControlsState();
    }

    private void updateProjectDetectionControlsState() {
        boolean enabled = chkProjectDetectAutoApply == null || chkProjectDetectAutoApply.isSelected();
        if (spProjectDetectThreshold != null) {
            spProjectDetectThreshold.setDisable(!enabled);
        }
        if (lblProjectDetectThreshold != null) {
            lblProjectDetectThreshold.setDisable(!enabled);
        }
    }

    private void storeZ88dkOpts() {
        rememberShownZ88dkOptions();
        z88dkOptions.forEach((platform, options) -> options.toSettings(platform).forEach(configModel::setConfigProperty));
        editedZ88dkBins().forEach((platform, bin) -> configModel.setConfigProperty(platform.binKey(), bin));
    }

    /**
     * seleccionar carpeta para bin de spectrum
     * @param event
     */
    @FXML
    public void onSeleccionarZ88dkBin(ActionEvent event) {
        javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();

        chooser.setTitle(trFmt("config.chooser.binFolder", "Seleccionar carpeta bin de {0}", "Z88DK"));

        File selectedDir = chooser.showDialog(txtZ88dkBin.getScene().getWindow());

        if (selectedDir != null) {
            txtZ88dkBin.setText(selectedDir.getAbsolutePath());
            UserActionMonitor.compilerPathUpdated("Z88DK", selectedDir.getAbsolutePath());
        }
    }

    /** Guarda los cambios y cierra; si algo no es válido, se queda abierto. */
    @FXML
    private void onAcceptConfig(ActionEvent event) {
        if (saveUnsavedChanges()) closeDialog();
    }

    /** Guarda los cambios sin cerrar. */
    @FXML
    private void onApplyConfig(ActionEvent event) {
        saveUnsavedChanges();
    }

    /** Cierra sin guardar, preguntando antes si hay cambios. También es la tecla Escape. */
    @FXML
    private void onCancelConfig(ActionEvent event) {
        if (confirmClose()) closeDialog();
    }

    private void closeDialog() {
        if (tabPaneConfig != null && tabPaneConfig.getScene() != null
            && tabPaneConfig.getScene().getWindow() instanceof Stage stage) {
            stage.close();
        }
        if (onCloseCallback != null) onCloseCallback.run();
    }

    /**
     * Guarda cada sección con cambios. Si una no es válida, muestra su pestaña con
     * el error y no sigue con las demás.
     *
     * @return si se ha guardado todo
     */
    boolean saveUnsavedChanges() {
        showError("");
        boolean reapplyEditor = false;
        boolean saved = true;
        for (FormSection section : dirtySections()) {
            if (!section.save().getAsBoolean()) {
                if (tabPaneConfig != null) tabPaneConfig.getSelectionModel().select(section.tab());
                saved = false;
                break;
            }
            reapplyEditor |= section.tab() == tabAppearance || section.tab() == tabEditor;
            markSaved(section);
        }
        if (reapplyEditor && onAppearanceApplied != null) onAppearanceApplied.run();
        return saved;
    }

    /**
     * Pregunta qué hacer si hay cambios sin guardar: guardarlos, descartarlos o
     * seguir en el diálogo.
     *
     * @return si el diálogo puede cerrarse
     */
    public boolean confirmClose() {
        List<Tab> dirty = tabsWithUnsavedChanges();
        if (dirty.isEmpty()) return true;

        ButtonType save = new ButtonType(tr("config.unsaved.save", "Guardar"), ButtonBar.ButtonData.YES);
        ButtonType discard = new ButtonType(tr("config.unsaved.discard", "Descartar"), ButtonBar.ButtonData.NO);
        ButtonType cancel = new ButtonType(tr("config.unsaved.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, "", save, discard, cancel);
        alert.setTitle(tr("config.unsaved.title", "Cambios sin guardar"));
        alert.setHeaderText(tr("config.unsaved.header", "Hay cambios sin guardar en la configuración"));
        String tabs = dirty.stream().map(Tab::getText).collect(Collectors.joining(", "));
        alert.setContentText(trFmt("config.unsaved.content",
            "Pestañas con cambios: {0}.\n¿Quieres guardarlos antes de cerrar?", tabs));
        if (tabPaneConfig != null && tabPaneConfig.getScene() != null) {
            alert.initOwner(tabPaneConfig.getScene().getWindow());
        }
        Optional<ButtonType> answer = alert.showAndWait();
        if (answer.isEmpty() || answer.get() == cancel) return false;
        return answer.get() == discard || saveUnsavedChanges();
    }

    /** Pestañas con cambios sin guardar, en el orden en que se ven. */
    List<Tab> tabsWithUnsavedChanges() {
        Set<Tab> dirty = dirtySections().stream().map(FormSection::tab).collect(Collectors.toSet());
        return tabPaneConfig == null ? List.of() : tabPaneConfig.getTabs().stream().filter(dirty::contains).toList();
    }

    private List<FormSection> dirtySections() {
        for (Spinner<Integer> spinner : List.of(spProjectDetectThreshold, spColumnRuler, spEditorZoom,
                spAiPort, spAiMaxContextKb, spAiMaxFiles, spAiMaxLogLines)) {
            commitSpinnerText(spinner);
        }
        rememberShownZ88dkOptions();
        return formSections().stream()
            .filter(section -> formChanges.isDirty(section.root())
                || section.tab() == tabCompilador && !z88dkOptions.equals(savedZ88dkOptions))
            .toList();
    }

    /**
     * Secciones en el orden en que se guardan. General va la última porque cambiar
     * el idioma recarga los textos y selectores del resto.
     */
    private List<FormSection> formSections() {
        return List.of(
            new FormSection(tabCompilador, tabCompilador.getContent(), this::saveCompiler),
            new FormSection(tabEmulators, tabEmulators.getContent(), this::saveEmulators),
            new FormSection(tabAppearance, tabAppearance.getContent(), this::saveAppearance),
            new FormSection(tabEditor, tabEditor.getContent(), this::saveEditor),
            new FormSection(tabIntegrations, boxGithub, this::saveGithub),
            new FormSection(tabIntegrations, boxAi, this::saveAi),
            new FormSection(tabExtensions, tabExtensions.getContent(), this::saveMarketplaceUrl),
            new FormSection(tabGeneral, tabGeneral.getContent(), this::saveGeneral));
    }

    private void markSaved(FormSection section) {
        formChanges.snapshot(section.root());
        if (section.tab() == tabCompilador) markZ88dkSaved();
    }

    private void markZ88dkSaved() {
        rememberShownZ88dkOptions();
        savedZ88dkOptions.clear();
        savedZ88dkOptions.putAll(z88dkOptions);
        z88dkBins.putAll(editedZ88dkBins());
        loadedZ88dkBin = textOf(txtZ88dkBin);
        boolean mixed = z88dkBins.values().stream().distinct().count() > 1;
        lblZ88dkBinMixed.setVisible(mixed);
        lblZ88dkBinMixed.setManaged(mixed);
    }

    private void markAllSaved() {
        if (tabPaneConfig != null) {
            formChanges.snapshot(tabPaneConfig);
            markZ88dkSaved();
        }
    }

    private static int parseDetectionThreshold(String raw) {
        try {
            return Math.max(0, Math.min(100, Integer.parseInt(raw == null ? "" : raw.trim())));
        } catch (NumberFormatException ex) {
            return 75;
        }
    }

    /** Aplica lo escrito en un spinner editable aunque no se haya pulsado Intro. */
    private static void commitSpinnerText(Spinner<Integer> spinner) {
        if (spinner == null || !spinner.isEditable() || spinner.getValueFactory() == null) return;
        String text = spinner.getEditor().getText();
        Integer typed = null;
        try {
            typed = spinner.getValueFactory().getConverter().fromString(text);
        } catch (RuntimeException ignored) {
            // Texto no numerico: se queda el valor anterior.
        }
        if (typed != null) spinner.getValueFactory().setValue(typed);
        spinner.getEditor().setText(spinner.getValueFactory().getConverter().toString(spinner.getValue()));
    }

    private boolean saveGeneral() {
        String language = languageService.getLanguageCodeByName(comboIdioma.getValue());
        String readmeLanguage = toReadmeLanguageCode(comboReadmeLanguage.getValue());
        boolean languageChanged = !language.equals(configModel.getConfigProperty("idioma", "es"));

        configModel.setConfigProperty("idioma", language);
        configModel.setConfigProperty("project_readme_language", readmeLanguage);
        configModel.setConfigProperty("terminal_shell", toTerminalShellCode(comboTerminalShell.getValue()));
        configModel.setEnableLogs(chkEnableLogs.isSelected());
        configModel.setShowHomeOnStartup(chkShowHomeOnStartup.isSelected());
        UpdatePreferences.load(configModel)
            .withCheckOnStartup(chkCheckUpdatesOnStartup.isSelected())
            .store(configModel);
        persistConfig();

        if (languageChanged) {
            languageService.setLanguage(language);
            UserActionMonitor.languageChanged(language);
            refreshTexts();
            loadTerminalShellFromConfig();
            // Los selectores se han rellenado de nuevo con los textos del otro idioma.
            formChanges.snapshot(tabAppearance.getContent());
            if (onLanguageChanged != null) onLanguageChanged.run();
        }
        return true;
    }

    private boolean saveAppearance() {
        String appearance = ConfigModel.EDITOR_APPEARANCE_MODERN_DARK;
        if (editingTheme != null) {
            syncThemeControlsToModel();
            if (editingTheme.isBuiltIn()) {
                configModel.setEditorTheme(editingTheme.getId());
            } else {
                String name = txtThemeName != null ? txtThemeName.getText() : null;
                if (name != null && !name.isBlank()) {
                    editingTheme.setName(name.trim());
                }
                themeService.saveCustom(editingTheme);
                configModel.setEditorTheme(editingTheme.getId());
            }
            appearance = editingTheme.isDarkBase()
                ? ConfigModel.EDITOR_APPEARANCE_MODERN_DARK
                : ConfigModel.EDITOR_APPEARANCE_CLASSIC;
            refreshThemeComboItems();
            selectThemeInUi(editingTheme.getId());
        }
        configModel.setConfigProperty("editor_appearance", appearance);
        if (spEditorZoom != null && spEditorZoom.getValue() != null) {
            configModel.setEditorZoom(spEditorZoom.getValue());
        }
        persistConfig();
        applyApplicationAppearanceToCurrentScene(appearance);
        return true;
    }

    private boolean saveEditor() {
        configModel.setShowLineNumbers(chkShowLineNumbers.isSelected());
        configModel.setShowMinimap(chkShowMinimap.isSelected());
        configModel.setWordWrap(chkWrapLines.isSelected());
        configModel.setIndentGuides(chkIndentGuides.isSelected());
        configModel.setShowWhitespace(chkShowWhitespace.isSelected());
        configModel.setHighlightOccurrences(chkHighlightOccurrences.isSelected());
        configModel.setColumnRuler(spColumnRuler.getValue());
        configModel.setSyntaxCheckOnSave(chkSyntaxCheckOnSave.isSelected());
        configModel.setTrimTrailingWhitespaceOnSave(chkTrimTrailingWhitespace.isSelected());
        configModel.setInsertFinalNewlineOnSave(chkInsertFinalNewline.isSelected());
        persistConfig();
        return true;
    }

    /**
     * Cargar los campos de la sección GitHub desde la configuración.
     */
    private void loadGithubFromConfig() {
        if (txtGithubToken != null) {
            txtGithubToken.setText(configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
        }
        if (lblGithubStatus != null) {
            lblGithubStatus.setText("");
        }
    }

    /** Guarda el token de GitHub ({@code github.token}); vacío, lo borra. */
    private boolean saveGithub() {
        String token = textOf(txtGithubToken);
        if (token.isEmpty()) {
            configModel.removeConfigProperty(GitHubAuthService.CONFIG_KEY);
        } else {
            configModel.setConfigProperty(GitHubAuthService.CONFIG_KEY, token);
        }
        persistConfig();
        lblGithubStatus.setText(token.isEmpty()
            ? tr("config.github.cleared", "Token eliminado.")
            : tr("config.github.saved", "Token guardado."));
        return true;
    }

    /**
     * Borrar el token de GitHub de la configuración.
     */
    @FXML
    public void onClearGithubToken(ActionEvent event) {
        configModel.removeConfigProperty(GitHubAuthService.CONFIG_KEY);
        persistConfig();
        if (txtGithubToken != null) {
            txtGithubToken.clear();
        }
        if (lblGithubStatus != null) {
            lblGithubStatus.setText(tr("config.github.cleared", "Token eliminado."));
        }
        formChanges.snapshot(boxGithub);
        if (lblError != null) {
            lblError.setText("");
        }
    }

    /**
     * Carga los ajustes del asistente IA desde su repositorio propio
     * ({@code ~/.samaruc-editor/ai.properties}) y los pinta en la pestana.
     */
    private void loadAiFromFile() {
        AiSettings settings = new AiSettingsRepository().load();
        if (txtAiCliPath != null) {
            txtAiCliPath.setText(settings.cliPath() != null ? settings.cliPath() : "");
        }
        if (spAiPort != null) {
            spAiPort.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 65535, settings.port(), 1));
        }
        if (txtAiWorkingDir != null) {
            txtAiWorkingDir.setText(settings.workingDirectory() != null ? settings.workingDirectory().toString() : "");
        }
        if (spAiMaxContextKb != null) {
            spAiMaxContextKb.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 4096, settings.maxContextKb(), 1));
        }
        if (spAiMaxFiles != null) {
            spAiMaxFiles.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 100, settings.maxFilesPerPrompt(), 1));
        }
        if (spAiMaxLogLines != null) {
            spAiMaxLogLines.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 2000, settings.maxLogLines(), 1));
        }
    }

    /**
     * Guarda los ajustes del asistente IA en su fichero propio y refresca el
     * servicio activo en el editor principal a traves de onAiSettingsChanged.
     */
    private boolean saveAi() {
        String workingDir = textOf(txtAiWorkingDir);
        Path directory;
        try {
            directory = workingDir.isEmpty() ? null : Path.of(workingDir);
        } catch (InvalidPathException ex) {
            showError(tr("config.ai.workingDir.invalid", "El directorio de trabajo del asistente IA no es una ruta válida."));
            return false;
        }
        new AiSettingsRepository().save(new AiSettings(
            txtAiCliPath.getText(), spAiPort.getValue(), directory,
            spAiMaxContextKb.getValue(), spAiMaxFiles.getValue(), spAiMaxLogLines.getValue()));
        lblAiStatus.setText(tr("config.ai.saved", "Ajustes guardados. Se aplican en tu siguiente consulta."));
        if (onAiSettingsChanged != null) onAiSettingsChanged.run();
        return true;
    }

    @FXML
    public void onSeleccionarAiBin(ActionEvent event) {
        if (txtAiCliPath == null) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle(tr("config.ai.cliPath.browse", "Seleccionar ejecutable de opencode"));
        String current = txtAiCliPath.getText();
        if (current != null && !current.isBlank()) {
            File f = new File(current);
            if (f.getParentFile() != null && f.getParentFile().isDirectory()) {
                chooser.setInitialDirectory(f.getParentFile());
                chooser.setInitialFileName(f.getName());
            }
        }
        File selected = chooser.showOpenDialog(txtAiCliPath.getScene().getWindow());
        if (selected != null) {
            txtAiCliPath.setText(selected.getAbsolutePath());
        }
    }

    @FXML
    public void onSeleccionarAiDir(ActionEvent event) {
        if (txtAiWorkingDir == null) return;
        javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();
        chooser.setTitle(tr("config.ai.workingDir.browse", "Seleccionar directorio de trabajo"));
        String current = txtAiWorkingDir.getText();
        if (current != null && !current.isBlank()) {
            File f = new File(current);
            File parent = f.getParentFile();
            if (f.isDirectory()) {
                chooser.setInitialDirectory(f);
            } else if (parent != null && parent.isDirectory()) {
                chooser.setInitialDirectory(parent);
            }
        }
        File selected = chooser.showDialog(txtAiWorkingDir.getScene().getWindow());
        if (selected != null) {
            txtAiWorkingDir.setText(selected.getAbsolutePath());
        }
    }

    /**
     * Verificar la autenticación de GitHub (cascada gh → env → Ajustes) contra
     * {@code GET /user}. La operación de red se ejecuta en hilo de fondo.
     */
    @FXML
    public void onVerifyGithub(ActionEvent event) {
        if (btnVerifyGithub == null || lblGithubStatus == null) return;

        String typed = txtGithubToken != null ? txtGithubToken.getText() : null;
        if (typed != null && !typed.isBlank()) {
            configModel.setConfigProperty(GitHubAuthService.CONFIG_KEY, typed.trim());
            persistConfig();
            formChanges.snapshot(boxGithub);
        }

        btnVerifyGithub.setDisable(true);
        progressGithubVerify.setVisible(true);
        progressGithubVerify.setManaged(true);
        lblGithubStatus.setText(tr("config.github.verifying", "Comprobando autenticación con GitHub..."));

        CompletableFuture.runAsync(() -> {
            try {
                GitHubAuthService auth = new GitHubAuthService(
                    () -> configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
                GitHubAuthService.ResolvedToken resolved = auth.resolveToken();
                if (!resolved.isPresent()) {
                    Platform.runLater(() -> renderGithubStatus(
                        tr("config.github.status.noToken", "No hay token configurado (gh, SAMARUC_GITHUB_TOKEN o Ajustes).")));
                    return;
                }
                GitHubAuthService.AuthResult result = auth.validate(resolved.token());
                String sourceLabel = switch (resolved.source()) {
                    case GitHubAuthService.SOURCE_GH -> tr("config.github.status.source.gh", "GitHub CLI (gh)");
                    case GitHubAuthService.SOURCE_ENV -> tr("config.github.status.source.env", "variable de entorno SAMARUC_GITHUB_TOKEN");
                    default -> tr("config.github.status.source.settings", "Ajustes");
                };
                String scopes = result.scopes().isEmpty() ? "-" : String.join(", ", result.scopes());
                String text = tr("config.github.status.ok", "Conectado como {0} (via {1}). Scopes: {2}")
                    .replace("{0}", result.login() != null ? result.login() : "?")
                    .replace("{1}", sourceLabel)
                    .replace("{2}", scopes);
                Platform.runLater(() -> renderGithubStatus(text));
            } catch (GitHubApiService.RateLimitException e) {
                Platform.runLater(() -> renderGithubStatus(e.getMessage()));
            } catch (Exception e) {
                Platform.runLater(() -> renderGithubStatus(
                    tr("config.github.status.error", "Error de autenticación") + ": " + e.getMessage()));
            }
        });
    }

    private void renderGithubStatus(String text) {
        if (btnVerifyGithub != null) btnVerifyGithub.setDisable(false);
        if (progressGithubVerify != null) {
            progressGithubVerify.setVisible(false);
            progressGithubVerify.setManaged(false);
        }
        lblGithubStatus.setText(text);
    }

    /** Refresca los textos del diálogo en el idioma configurado. */
    private void refreshTexts() {
        String lang           = configModel.getConfigProperty("idioma", "es");
        Locale locale         = Locale.forLanguageTag(lang);
        ResourceBundle bundle = ResourceBundle.getBundle("i18n.MessagesBundle", locale);

        tabGeneral.setText(tr("config.tab.general", "General"));
        tabEditor.setText(tr("config.tab.editor", "Editor"));
        tabEmulators.setText(tr("config.tab.emulators", "Emuladores"));
        tabIntegrations.setText(tr("config.tab.integrations", "Integraciones"));
        tabExtensions.setText(tr("config.tab.extensions", "Extensiones"));
        btnAcceptConfig.setText(tr("config.button.accept", "Aceptar"));
        btnCancelConfig.setText(tr("config.button.cancel", "Cancelar"));
        btnApplyConfig.setText(tr("config.button.apply", "Aplicar"));
        lblEmulatorsIntro.setText(tr("config.emulators.intro", "Los emuladores vienen incluidos y se eligen según el compilador. Rellena una ruta solo para usar tu propia copia."));
        lblAiSection.setText(tr("config.ai.tab", "Asistente IA"));
        tabCompilerZ88dk.setText(tr("label.compiler.z88dkTab", "Z88DK"));
        lblZ88dkBundled.setText(tr("label.compiler.z88dk.bundled", "Z88DK se incluye con Samaruc (libs/devkits/z88dk/bin)"));
        lblZ88dkBin.setText(tr("label.compiler.z88dk.bin", "Ruta del bin de Z88DK:"));
        lblZ88dkBinMixed.setText(tr("label.compiler.z88dk.binMixed", "Hay rutas distintas según la plataforma. Si cambias esta, se usará en todas."));
        lblZ88dkPlatform.setText(tr("label.compiler.z88dk.platform", "Opciones de la plataforma:"));
        lblZ88dkClib.setText(tr("label.compiler.z88dk.clib", "Opción -clib:"));
        chkZ88dkCrtOrgCode.setText(tr("label.compiler.z88dk.crtOrgCode", "Usar -pragma-define:CRT_ORG_CODE=32768"));
        lblZ88dkTarget.setText(tr("label.compiler.z88dk.target", "Target Z88DK:"));
        chkZ88dkCreateApp.setText(tr("label.compiler.z88dk.createApp", "Usar -create-app"));
        lblZ88dkDefines.setText(tr("label.compiler.z88dk.defines", "Defines (-D), separados por coma o espacio:"));
        lblZ88dkIncludes.setText(tr("label.compiler.z88dk.includes", "Includes (-I), separados por ; o coma:"));
        lblZ88dkExtraArgs.setText(tr("label.compiler.z88dk.extra", "Argumentos extra Z88DK:"));
        txtZ88dkBin.setPromptText(tr("config.prompt.z88dkBin", "/ruta/a/Z88DK/bin"));
        if (tabAppearance        != null) tabAppearance        .setText(bundle.getString("label.appearanceTab"));
        if (lblIdioma            != null) lblIdioma            .setText(bundle.getString("label.language"));
        if (lblThemeMode != null) lblThemeMode.setText(bundle.containsKey("config.theme.mode") ? bundle.getString("config.theme.mode") : "Modo:");
        if (lblThemeName != null) lblThemeName.setText(bundle.containsKey("config.theme.name") ? bundle.getString("config.theme.name") : "Nombre del modo:");
        if (lblThemeFont != null) lblThemeFont.setText(bundle.containsKey("config.theme.font.family") ? bundle.getString("config.theme.font.family") : "Fuente del editor:");
        if (lblThemeFontSize != null) lblThemeFontSize.setText(bundle.containsKey("config.theme.font.size") ? bundle.getString("config.theme.font.size") : "Tamaño:");
        if (lblThemePreview != null) lblThemePreview.setText(bundle.containsKey("config.theme.preview") ? bundle.getString("config.theme.preview") : "Vista previa:");
        if (btnDuplicateTheme != null) btnDuplicateTheme.setText(bundle.containsKey("config.theme.duplicate.button") ? bundle.getString("config.theme.duplicate.button") : "Duplicar");
        if (btnDeleteTheme   != null) btnDeleteTheme  .setText(bundle.containsKey("config.theme.delete.button") ? bundle.getString("config.theme.delete.button") : "Eliminar");
        if (btnResetTheme    != null) btnResetTheme   .setText(bundle.containsKey("config.theme.reset.button") ? bundle.getString("config.theme.reset.button") : "Restablecer");
        if (chkLineNumberAuto != null) chkLineNumberAuto.setText(bundle.containsKey("config.theme.lineno.auto") ? bundle.getString("config.theme.lineno.auto") : "Automatico (tamaño - 1)");
        if (lblReadmeLanguage    != null) lblReadmeLanguage    .setText(bundle.getString("config.readmeLanguage"));
        if (lblMarketplaceIdiomasInfo != null && (lstMarketplaceIdiomas == null || lstMarketplaceIdiomas.getSelectionModel().isEmpty())) {
            lblMarketplaceIdiomasInfo.setText(tr("marketplace.idiomas.select.info", "Selecciona un idioma para ver detalles."));
        }
        if (lblMarketplaceInfo != null && (lstMarketplacePlugins == null || lstMarketplacePlugins.getSelectionModel().isEmpty())) {
            lblMarketplaceInfo.setText(tr("config.plugins.marketplace.select", "Selecciona un plugin del marketplace para ver detalles."));
        }
        if (tabCompilador        != null) tabCompilador        .setText(bundle.getString("label.compilerTab"));
        if (tabCompilerGbdk      != null) tabCompilerGbdk      .setText(bundle.getString("label.compiler.gbdkTab"));
        if (tabCompilerMakefile  != null) tabCompilerMakefile  .setText(bundle.getString("label.compiler.make.tab"));
        if (lblGithubToken != null) lblGithubToken.setText(bundle.containsKey("config.github.token.label") ? bundle.getString("config.github.token.label") : "Token de GitHub (PAT):");
        if (lblGithubTokenWarning != null) lblGithubTokenWarning.setText(bundle.containsKey("config.github.token.warning") ? bundle.getString("config.github.token.warning") : "El token se guarda en el fichero de configuración local de Samaruc. Solo se envía a api.github.com; nunca se incluye en URLs remotas de git.");
        if (btnVerifyGithub != null) btnVerifyGithub.setText(bundle.containsKey("config.github.verify") ? bundle.getString("config.github.verify") : "Verificar");
        if (btnClearGithubToken != null) btnClearGithubToken.setText(bundle.containsKey("config.github.clear") ? bundle.getString("config.github.clear") : "Borrar token");
        if (lblAiIntro != null) lblAiIntro.setText(bundle.containsKey("config.ai.tab.intro") ? bundle.getString("config.ai.tab.intro") : "Asistente de codigo basado en opencode. Las credenciales se gestionan con opencode auth, nunca con Samaruc.");
        if (lblAiCliPath != null) lblAiCliPath.setText(bundle.containsKey("config.ai.cliPath") ? bundle.getString("config.ai.cliPath") : "Ejecutable de opencode:");
        if (btnAiSeleccionarBin != null) btnAiSeleccionarBin.setText(bundle.containsKey("config.ai.browse") ? bundle.getString("config.ai.browse") : "...");
        if (lblAiPort != null) lblAiPort.setText(bundle.containsKey("config.ai.port") ? bundle.getString("config.ai.port") : "Puerto del servidor opencode:");
        if (lblAiWorkingDir != null) lblAiWorkingDir.setText(bundle.containsKey("config.ai.workingDir") ? bundle.getString("config.ai.workingDir") : "Directorio de trabajo (vacio = proyecto abierto):");
        if (btnAiSeleccionarDir != null) btnAiSeleccionarDir.setText(bundle.containsKey("config.ai.browse") ? bundle.getString("config.ai.browse") : "...");
        if (lblAiContextTitle != null) lblAiContextTitle.setText(bundle.containsKey("config.ai.context.title") ? bundle.getString("config.ai.context.title") : "Limites del contexto enviado al asistente:");
        if (lblAiMaxContextKb != null) lblAiMaxContextKb.setText(bundle.containsKey("config.ai.maxContextKb") ? bundle.getString("config.ai.maxContextKb") : "Contexto maximo por fichero (KB):");
        if (lblAiMaxFiles != null) lblAiMaxFiles.setText(bundle.containsKey("config.ai.maxFiles") ? bundle.getString("config.ai.maxFiles") : "Ficheros maximos por prompt:");
        if (lblAiMaxLogLines != null) lblAiMaxLogLines.setText(bundle.containsKey("config.ai.maxLogLines") ? bundle.getString("config.ai.maxLogLines") : "Lineas de log de compilacion por prompt:");
        if (lblPluginsInstalled  != null) lblPluginsInstalled  .setText(bundle.getString("config.plugins.installed"));
        if (lblCompilador        != null) lblCompilador        .setText(bundle.getString("label.compiler"));
        if (lblGbdkBundled       != null) lblGbdkBundled       .setText(bundle.getString("label.compiler.gbdk.bundled"));
        if (lblGbdkOpts          != null) lblGbdkOpts          .setText(bundle.getString("label.compiler.gbdk.opts"));
        if (lblGbdkOptLevel      != null) lblGbdkOptLevel      .setText(bundle.getString("label.compiler.gbdk.opt.level"));
        if (lblGbdkDefines       != null) lblGbdkDefines       .setText(bundle.getString("label.compiler.gbdk.defines"));
        if (lblGbdkIncludes      != null) lblGbdkIncludes      .setText(bundle.getString("label.compiler.gbdk.includes"));
        if (lblGbdkExtraArgs     != null) lblGbdkExtraArgs     .setText(bundle.getString("label.compiler.gbdk.extra"));
        if (chkGbdkOptSpeed != null) chkGbdkOptSpeed.setText(tr("label.compiler.gbdk.optSpeed", "-Wf--opt-code-speed  (optimizar para velocidad)"));
        if (chkGbdkOptSize != null) chkGbdkOptSize.setText(tr("label.compiler.gbdk.optSize", "-Wf--opt-code-size   (optimizar para tamaño)"));
        if (chkGbdkUseLcc != null) {
            chkGbdkUseLcc.setText(tr("label.compiler.gbdk.useLcc", "Compilar con lcc de GBDK en lugar del driver de Samaruc"));
            chkGbdkUseLcc.setTooltip(new Tooltip(tr("label.compiler.gbdk.useLcc.tooltip",
                "El driver de Samaruc ejecuta sdcc, el enlazador y makebin directamente y genera la misma ROM que lcc. Usa lcc solo si ves alguna diferencia.")));
        }
        if (lblMarketplaceIdiomas != null) lblMarketplaceIdiomas.setText(tr("config.languages.marketplace", "Marketplace de idiomas:"));
        if (btnRefreshIdiomas != null) btnRefreshIdiomas.setText(tr("config.languages.refresh", "Actualizar lista"));
        if (btnInstallIdioma != null) btnInstallIdioma.setText(tr("config.languages.install", "Instalar idioma"));
        if (lblTerminalShell != null) lblTerminalShell.setText(tr("config.terminal.shell", "Shell del terminal:"));
        if (btnGuardarWorkspace != null) btnGuardarWorkspace.setText(tr("config.workspace.saveButton", "Guardar en workspace (proyecto)"));
        if (txtGccBin != null) txtGccBin.setPromptText(tr("config.prompt.gccBin", "/ruta/a/gcc/bin (vacío = usar el PATH)"));
        if (txtCc65Bin != null) txtCc65Bin.setPromptText(tr("config.prompt.cc65Bin", "/ruta/a/cc65/bin"));
        if (txtAltirraBin != null) txtAltirraBin.setPromptText(tr("config.prompt.altirraExe", "/ruta/a/altirra64.exe"));
        if (txtViceBin != null) txtViceBin.setPromptText(tr("config.prompt.viceExe", "/ruta/a/x64sc.exe"));
        if (txtAiCliPath != null) txtAiCliPath.setPromptText(tr("config.prompt.aiCliPath", "(vacío = autodetección en el PATH)"));
        if (txtAiWorkingDir != null) txtAiWorkingDir.setPromptText(tr("config.prompt.aiWorkingDir", "(vacío = proyecto abierto)"));
        if (lblMakeExecutable    != null) lblMakeExecutable    .setText(bundle.getString("label.compiler.make.executable"));
        if (lblMakeBuildTarget   != null) lblMakeBuildTarget   .setText(bundle.getString("label.compiler.make.buildTarget"));
        if (lblMakeRunTarget     != null) lblMakeRunTarget     .setText(bundle.getString("label.compiler.make.runTarget"));
        if (lblMakeExtraArgs     != null) lblMakeExtraArgs     .setText(bundle.getString("label.compiler.make.extra"));
        if (tabCompilerGcc       != null) tabCompilerGcc       .setText(bundle.getString("label.compiler.gccTab"));
        if (lblGccBin            != null) lblGccBin            .setText(bundle.getString("label.compiler.gcc.bin"));
        if (lblGccOpts           != null) lblGccOpts           .setText(bundle.getString("label.compiler.gcc.opts"));
        if (lblGccOptLevel       != null) lblGccOptLevel       .setText(bundle.getString("label.compiler.gcc.opt.level"));
        if (lblGccDefines        != null) lblGccDefines        .setText(bundle.getString("label.compiler.gcc.defines"));
        if (lblGccIncludes       != null) lblGccIncludes       .setText(bundle.getString("label.compiler.gcc.includes"));
        if (lblGccExtraArgs      != null) lblGccExtraArgs      .setText(bundle.getString("label.compiler.gcc.extra"));
        if (tabCompilerCc65      != null) tabCompilerCc65      .setText(bundle.getString("label.compiler.cc65Tab"));
        if (lblCc65Bin           != null) lblCc65Bin           .setText(bundle.getString("label.compiler.cc65.bin"));
        if (lblAltirraBin        != null) lblAltirraBin        .setText(bundle.getString("label.compiler.altirra.bin"));
        if (lblViceBin           != null) lblViceBin           .setText(bundle.getString("label.compiler.vice.bin"));
        if (lblCc65Opts          != null) lblCc65Opts          .setText(bundle.getString("label.compiler.cc65.opts"));
        if (lblCc65OptLevel      != null) lblCc65OptLevel      .setText(bundle.getString("label.compiler.cc65.opt.level"));
        if (lblCc65Defines       != null) lblCc65Defines       .setText(bundle.getString("label.compiler.cc65.defines"));
        if (lblCc65Includes      != null) lblCc65Includes      .setText(bundle.getString("label.compiler.cc65.includes"));
        if (lblCc65ExtraArgs     != null) lblCc65ExtraArgs     .setText(bundle.getString("label.compiler.cc65.extra"));
        if (chkProjectDetectAutoApply != null) chkProjectDetectAutoApply.setText(bundle.getString("config.projectDetection.autoApply"));
        if (lblProjectDetectThreshold != null) lblProjectDetectThreshold.setText(bundle.getString("config.projectDetection.threshold"));
        if (lblTituloConfig      != null) lblTituloConfig      .setText(bundle.getString("label.configTitle"));
        if (chkEnableLogs != null) chkEnableLogs.setText(bundle.containsKey("config.appearance.enable_logs") ? bundle.getString("config.appearance.enable_logs") : "Habilitar guardado de logs en archivo (samaruc.log)");
        if (chkShowHomeOnStartup != null) chkShowHomeOnStartup.setText(bundle.containsKey("config.appearance.show_home_on_startup") ? bundle.getString("config.appearance.show_home_on_startup") : "Mostrar página de inicio al arrancar");
        if (chkCheckUpdatesOnStartup != null) chkCheckUpdatesOnStartup.setText(bundle.containsKey("config.appearance.check_updates_on_startup") ? bundle.getString("config.appearance.check_updates_on_startup") : "Buscar actualizaciones al iniciar");
        if (chkSyntaxCheckOnSave != null) chkSyntaxCheckOnSave.setText(bundle.containsKey("config.appearance.syntax_check_on_save") ? bundle.getString("config.appearance.syntax_check_on_save") : "Comprobar errores de sintaxis al guardar (GCC)");
        if (chkShowLineNumbers != null) chkShowLineNumbers.setText(bundle.containsKey("config.appearance.show_line_numbers") ? bundle.getString("config.appearance.show_line_numbers") : "Mostrar numeros de linea");
        if (chkShowMinimap != null) chkShowMinimap.setText(bundle.containsKey("config.appearance.show_minimap") ? bundle.getString("config.appearance.show_minimap") : "Mostrar minimapa");
        if (chkWrapLines != null) chkWrapLines.setText(bundle.containsKey("config.appearance.word_wrap") ? bundle.getString("config.appearance.word_wrap") : "Ajustar líneas al ancho del editor");
        if (chkIndentGuides != null) chkIndentGuides.setText(bundle.containsKey("config.appearance.indent_guides") ? bundle.getString("config.appearance.indent_guides") : "Mostrar gu\u00edas de sangr\u00eda");
        if (chkShowWhitespace != null) chkShowWhitespace.setText(bundle.containsKey("config.appearance.show_whitespace") ? bundle.getString("config.appearance.show_whitespace") : "Mostrar espacios en blanco");
        if (chkHighlightOccurrences != null) chkHighlightOccurrences.setText(bundle.containsKey("config.appearance.highlight_occurrences") ? bundle.getString("config.appearance.highlight_occurrences") : "Resaltar las apariciones de la palabra del cursor");
        if (lblColumnRuler != null) lblColumnRuler.setText(bundle.containsKey("config.appearance.column_ruler") ? bundle.getString("config.appearance.column_ruler") : "Regla en la columna (0 = sin regla):");
        if (chkTrimTrailingWhitespace != null) chkTrimTrailingWhitespace.setText(bundle.containsKey("config.appearance.trim_trailing_whitespace") ? bundle.getString("config.appearance.trim_trailing_whitespace") : "Al guardar, quitar los espacios del final de las l\u00edneas");
        if (chkInsertFinalNewline != null) chkInsertFinalNewline.setText(bundle.containsKey("config.appearance.insert_final_newline") ? bundle.getString("config.appearance.insert_final_newline") : "Al guardar, terminar el archivo con un salto de l\u00ednea");
        if (lblEditorZoom != null) lblEditorZoom.setText(bundle.containsKey("config.appearance.editor_zoom") ? bundle.getString("config.appearance.editor_zoom") : "Zoom del editor:");
        if (btnInstallPlugin     != null) btnInstallPlugin     .setText(bundle.getString("config.plugins.install"));
        if (btnEnable            != null) btnEnable            .setText(bundle.getString("config.plugins.enable"));
        if (btnDisable           != null) btnDisable           .setText(bundle.getString("config.plugins.disable"));
        if (btnRemovePlugin      != null) btnRemovePlugin      .setText(bundle.getString("config.plugins.remove"));
        if (btnOpenFolder        != null) btnOpenFolder        .setText(bundle.getString("config.plugins.openFolder"));
        if (btnRefreshPlugins    != null) btnRefreshPlugins    .setText(bundle.getString("config.plugins.refresh"));
        if (lblMarketplace       != null) lblMarketplace       .setText(bundle.getString("config.plugins.marketplace.title"));
        if (lblMarketplaceUrl    != null) lblMarketplaceUrl    .setText(bundle.getString("config.plugins.marketplace.url"));
        if (btnMarketplaceRefresh!= null) btnMarketplaceRefresh.setText(bundle.getString("config.plugins.marketplace.refresh"));
        if (btnMarketplaceInstall!= null) btnMarketplaceInstall.setText(bundle.getString("config.plugins.marketplace.install"));

        if (lblMarketplaceInfo != null && !marketplaceLoading) {
            if (getSelectedMarketplaceItem() != null) {
                onMarketplaceSelected();
            } else {
                lblMarketplaceInfo.setText(bundle.getString("config.plugins.marketplace.select"));
            }
        }

        // Setup Marketplace Idiomas selection
        if (lstMarketplaceIdiomas != null) {
            lstMarketplaceIdiomas.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
                int idx = lstMarketplaceIdiomas.getSelectionModel().getSelectedIndex();
                if (idx >= 0 && idx < marketplaceLanguages.size()) {
                    LanguageMarketplaceItem item = marketplaceLanguages.get(idx);
                    lblMarketplaceIdiomasInfo.setText(
                        trFmt("config.languages.details", "{0} ({1}) v{2}\nAutor: {3}\nDescripción: {4}",
                            item.name(), item.languageCode(), item.version(), item.author(), item.description())
                    );
                } else {
                    lblMarketplaceIdiomasInfo.setText(bundle.containsKey("marketplace.idiomas.select.info") 
                        ? bundle.getString("marketplace.idiomas.select.info") 
                        : "Selecciona un idioma para ver detalles.");
                }
            });
        }

        // Asegurar que i18nDir existe
        if (!i18nDir.exists()) {
            i18nDir.mkdirs();
        }
        languageService.setExternalI18nDir(i18nDir);

        loadLanguageSelectionsFromConfig();
        loadThemeUiFromConfig();
        if (comboCompilador != null) selectCompiler(comboCompilador.getValue());
    }

    private void loadLanguageSelectionsFromConfig() {
        if (comboIdioma != null) {
            comboIdioma.getItems().clear();
            comboIdioma.getItems().addAll(languageService.getAvailableLanguageNames());
            
            String lang = configModel.getConfigProperty("idioma", "es");
            String displayName = languageService.getLanguageNameByCode(lang);
            comboIdioma.getSelectionModel().select(displayName);
        }

        if (comboReadmeLanguage != null) {
            ResourceBundle bundle = languageService.getCurrentBundle();
            Map<String, String> readmeLanguageCodeByLabel = new HashMap<>();
            
            for (LanguageService.LanguageInfo langInfo : languageService.getAvailableLanguages()) {
                String code = langInfo.code();
                String key = "config.readmeLanguage.option." + code;
                String label = bundle.containsKey(key) 
                    ? bundle.getString(key)
                    : langInfo.displayName();
                readmeLanguageCodeByLabel.put(label, code);
            }
            
            comboReadmeLanguage.getItems().clear();
            comboReadmeLanguage.getItems().addAll(readmeLanguageCodeByLabel.keySet());
            
            String readmeLang = configModel.getConfigProperty("project_readme_language", "en");
            String selectedLabel = readmeLanguageCodeByLabel.entrySet().stream()
                .filter(e -> e.getValue().equalsIgnoreCase(readmeLang))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(readmeLanguageCodeByLabel.entrySet().stream()
                    .filter(e -> e.getValue().equalsIgnoreCase("en"))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse(null));
            
            if (selectedLabel != null) {
                comboReadmeLanguage.getSelectionModel().select(selectedLabel);
            }
            
            // Almacenar el mapeo en el atributo del combo para acceso posterior
            comboReadmeLanguage.setUserData(readmeLanguageCodeByLabel);
        }
    }

    private String toReadmeLanguageCode(String displayValue) {
        if (displayValue == null || displayValue.isBlank()) return "en";
        
        // Intentar obtener el mapeo del combo
        if (comboReadmeLanguage != null && comboReadmeLanguage.getUserData() instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, String> mapping = (Map<String, String>) comboReadmeLanguage.getUserData();
            String code = mapping.get(displayValue);
            if (code != null) return code;
        }
        
        // Fallback: buscar por código directo
        if (languageService.isLanguageAvailable(displayValue)) return displayValue;
        
        // Fallback final: mapear por nombre legible
        return languageService.getLanguageCodeByName(displayValue);
    }


    private void loadThemeUiFromConfig() {
        if (comboThemeMode == null) return;
        buildThemeControls();
        buildThemePreview();
        wireThemeControls();
        refreshThemeComboItems();
        selectThemeInUi(themeService.resolveActiveThemeId(configModel));
    }

    private void refreshThemeComboItems() {
        if (comboThemeMode == null) return;
        String selectedId = currentThemeId();
        comboThemeMode.getItems().clear();
        comboThemeMode.getItems().addAll(themeService.getAllThemes());
        if (selectedId != null && themeService.getTheme(selectedId) != null) {
            comboThemeMode.getSelectionModel().select(themeService.getTheme(selectedId));
        }
    }

    private String currentThemeId() {
        return editingTheme != null && editingTheme.getId() != null
            ? editingTheme.getId()
            : BuiltInThemes.MODERN_DARK_ID;
    }

    private String themeItemLabel(EditorTheme theme) {
        if (theme == null) return "";
        return theme.getName() != null ? theme.getName() : theme.getId();
    }

    /**
     * Construye una vez las secciones de colores y los selectores asociados.
     */
    private void buildThemeControls() {
        if (vboxThemeColors == null || !vboxThemeColors.getChildren().isEmpty()) return;

        if (comboThemeMode != null) {
            comboThemeMode.setCellFactory(list -> new javafx.scene.control.ListCell<EditorTheme>() {
                @Override
                protected void updateItem(EditorTheme item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : themeItemLabel(item));
                }
            });
            comboThemeMode.setButtonCell(new javafx.scene.control.ListCell<EditorTheme>() {
                @Override
                protected void updateItem(EditorTheme item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : themeItemLabel(item));
                }
            });
        }

        if (comboFontFamily != null) {
            comboFontFamily.setEditable(true);
            List<String> families = new ArrayList<>();
            families.add("JetBrains Mono");
            families.add("Cascadia Mono");
            families.add("Source Code Pro");
            families.add("Consolas");
            families.add("Fira Code");
            families.add("DejaVu Sans Mono");
            for (String family : javafx.scene.text.Font.getFamilies()) {
                if (!families.contains(family)) {
                    families.add(family);
                }
            }
            comboFontFamily.getItems().setAll(families);
        }

        if (spFontSize != null && spFontSize.getValueFactory() == null) {
            spFontSize.setValueFactory(new SpinnerValueFactory.DoubleSpinnerValueFactory(8, 32, 13, 0.5));
        }
        if (spLineNumberSize != null && spLineNumberSize.getValueFactory() == null) {
            spLineNumberSize.setValueFactory(new SpinnerValueFactory.DoubleSpinnerValueFactory(6, 40, 12, 0.5));
        }
        if (spProjectDetectThreshold != null && spProjectDetectThreshold.getValueFactory() == null) {
            spProjectDetectThreshold.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 100, 75, 5));
        }
        if (spColumnRuler != null && spColumnRuler.getValueFactory() == null) {
            spColumnRuler.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                0, ConfigModel.COLUMN_RULER_MAX, 0, 1));
        }
        if (spEditorZoom != null && spEditorZoom.getValueFactory() == null) {
            spEditorZoom.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                ConfigModel.EDITOR_ZOOM_MIN, ConfigModel.EDITOR_ZOOM_MAX,
                ConfigModel.EDITOR_ZOOM_DEFAULT, 10));
        }

        ResourceBundle bundle = getCurrentBundle();
        for (ThemeSection section : THEME_SECTIONS) {
            String title = tr(section.titleKey(), "Colores");
            GridPane grid = new GridPane();
            grid.setHgap(10);
            grid.setVgap(6);
            int row = 0;
            for (ThemeToken token : section.tokens()) {
                String labelText = tr(token.labelKey(), token.colorKey());
                Label label = new Label(labelText);
                ColorPicker picker = new ColorPicker();
                picker.setPrefWidth(90);
                picker.setOnAction(e -> {
                    if (syncingThemeUi || editingTheme == null) return;
                    String formatted = colorToString(picker.getValue());
                    editingTheme.setColor(token.colorKey(), formatted);
                    TextField field = themeColorFields.get(token.colorKey());
                    if (field != null) {
                        field.setText(formatted);
                    }
                    refreshThemePreviews();
                });
                TextField hexField = new TextField();
                hexField.setPrefWidth(100);
                hexField.setPromptText("#RRGGBB");
                java.util.function.Consumer<String> commitHex = text -> {
                    if (syncingThemeUi || editingTheme == null) return;
                    Color color = parseColor(text);
                    if (color == null) {
                        // Entrada invalida: restaurar el ultimo color valido
                        String current = editingTheme.getColor(token.colorKey());
                        hexField.setText(current != null && !current.isBlank() ? current : "");
                        return;
                    }
                    String formatted = colorToString(color);
                    editingTheme.setColor(token.colorKey(), formatted);
                    picker.setValue(color);
                    hexField.setText(formatted);
                    refreshThemePreviews();
                };
                hexField.setOnAction(e -> commitHex.accept(hexField.getText()));
                hexField.focusedProperty().addListener((obs, wasFocused, focused) -> {
                    if (!focused) {
                        commitHex.accept(hexField.getText());
                    }
                });
                themeColorPickers.put(token.colorKey(), picker);
                themeColorFields.put(token.colorKey(), hexField);
                HBox pickerRow = new HBox(6, picker, hexField);
                pickerRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                grid.add(label, 0, row);
                grid.add(pickerRow, 1, row);
                row++;
            }
            TitledPane pane = new TitledPane(title, grid);
            pane.setAnimated(false);
            pane.setCollapsible(true);
            vboxThemeColors.getChildren().add(pane);
        }
    }

    /**
     * Construye una vez la vista previa en vivo (uno ventral por lenguaje).
     */
    private void buildThemePreview() {
        if (vboxThemePreview == null || !vboxThemePreview.getChildren().isEmpty()) return;

        for (Map.Entry<String, String> entry : ThemePreviewBuilder.buildSampleTexts().entrySet()) {
            String extension = entry.getKey();
            String sample = entry.getValue();

            CodeArea area = new CodeArea();
            area.setEditable(false);
            LineNumberGutter.apply(area, configModel == null || configModel.isShowLineNumbers());
            area.replaceText(sample);
            area.getStyleClass().add("code-area");
            area.setPrefHeight(110);
            area.setMaxHeight(130);

            try {
                area.setStyleSpans(0, previewHighlighter.computeHighlighting(sample, "preview." + extension));
            } catch (Exception ex) {
                AppLogger.error("ConfigController", "Error en buildThemePreview", ex);
            }

            Label caption = new Label(extension.toUpperCase(Locale.ROOT));
            caption.setStyle("-fx-font-weight: bold;");
            VBox box = new VBox(4, caption, area);
            previewAreas.add(area);
            vboxThemePreview.getChildren().add(box);
        }
    }

    private void wireThemeControls() {
        if (tabAppearance != null && Boolean.TRUE.equals(tabAppearance.getProperties().get("themeControlsWired"))) {
            return;
        }
        if (tabAppearance != null) {
            tabAppearance.getProperties().put("themeControlsWired", Boolean.TRUE);
        }

        if (chkShowLineNumbers != null) {
            chkShowLineNumbers.selectedProperty().addListener((obs, oldV, newV) -> {
                for (CodeArea area : previewAreas) {
                    LineNumberGutter.apply(area, Boolean.TRUE.equals(newV));
                }
            });
        }

        if (comboThemeMode != null) {
            comboThemeMode.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
                if (syncingThemeUi) return;
                syncThemeControlsToModel();
                if (newV != null) {
                    selectThemeInUi(newV.getId());
                }
            });
        }

        if (txtThemeName != null) {
            txtThemeName.textProperty().addListener((obs, oldV, newV) -> {
                if (syncingThemeUi || editingTheme == null || editingTheme.isBuiltIn()) return;
                editingTheme.setName(newV);
            });
        }

        if (comboFontFamily != null) {
            comboFontFamily.getEditor().textProperty().addListener((obs, oldV, newV) -> {
                if (syncingThemeUi || editingTheme == null) return;
                editingTheme.setFontFamily(trimFontFamily(newV));
                refreshThemePreviews();
            });
        }

        if (spFontSize != null) {
            spFontSize.valueProperty().addListener((obs, oldV, newV) -> {
                if (syncingThemeUi || editingTheme == null || newV == null) return;
                editingTheme.setFontSize(newV);
                if (chkLineNumberAuto != null && chkLineNumberAuto.isSelected() && spLineNumberSize != null) {
                    spLineNumberSize.getValueFactory().setValue(Math.max(1, newV - 1));
                }
                refreshThemePreviews();
            });
        }

        if (chkLineNumberAuto != null) {
            chkLineNumberAuto.selectedProperty().addListener((obs, oldV, newV) -> {
                if (syncingThemeUi || editingTheme == null) return;
                if (Boolean.TRUE.equals(newV)) {
                    editingTheme.setLineNumberSize(-1);
                    if (spLineNumberSize != null) {
                        spLineNumberSize.setDisable(true);
                    }
                } else {
                    if (spLineNumberSize != null) {
                        spLineNumberSize.setDisable(false);
                        editingTheme.setLineNumberSize(spLineNumberSize.getValue());
                    }
                }
                refreshThemePreviews();
            });
        }

        if (spLineNumberSize != null) {
            spLineNumberSize.valueProperty().addListener((obs, oldV, newV) -> {
                if (syncingThemeUi || editingTheme == null || newV == null) return;
                if (chkLineNumberAuto == null || !chkLineNumberAuto.isSelected()) {
                    editingTheme.setLineNumberSize(newV);
                    refreshThemePreviews();
                }
            });
        }
    }

    private void selectThemeInUi(String themeId) {
        EditorTheme theme = themeService.getTheme(themeId);
        if (theme == null) {
            theme = BuiltInThemes.modernDark();
        }
        editingTheme = theme.copy();

        syncingThemeUi = true;
        try {
            final EditorTheme target = theme;
            if (comboThemeMode != null && comboThemeMode.getSelectionModel().getSelectedItem() == null
                || comboThemeMode != null && comboThemeMode.getSelectionModel().getSelectedItem() != null
                    && !target.getId().equals(comboThemeMode.getSelectionModel().getSelectedItem().getId())) {
                comboThemeMode.getItems().stream()
                    .filter(t -> target.getId().equals(t.getId()))
                    .findFirst()
                    .ifPresent(t -> comboThemeMode.getSelectionModel().select(t));
            }
            if (txtThemeName != null) {
                txtThemeName.setText(theme.getName() != null ? theme.getName() : "");
            }
            if (comboFontFamily != null) {
                comboFontFamily.setValue(displayFont(theme.getFontFamily()));
            }
            boolean autoLineNumbers = theme.getLineNumberSize() <= 0;
            if (chkLineNumberAuto != null) {
                chkLineNumberAuto.setSelected(autoLineNumbers);
            }
            if (spFontSize != null) {
                spFontSize.getValueFactory().setValue(theme.getFontSize());
            }
            if (spLineNumberSize != null) {
                double ln = autoLineNumbers ? Math.max(1, theme.getFontSize() - 1) : theme.getLineNumberSize();
                spLineNumberSize.getValueFactory().setValue(ln);
                spLineNumberSize.setDisable(autoLineNumbers);
            }
            for (Map.Entry<String, ColorPicker> entry : themeColorPickers.entrySet()) {
                String raw = theme.getColor(entry.getKey());
                Color color = parseColor(raw);
                if (color != null) {
                    entry.getValue().setValue(color);
                }
                TextField field = themeColorFields.get(entry.getKey());
                if (field != null) {
                    field.setText(color != null ? colorToString(color) : (raw != null ? raw : ""));
                }
            }
            setThemeEditEnabled(!theme.isBuiltIn());
        } finally {
            syncingThemeUi = false;
        }
        refreshThemePreviews();
    }

    private void setThemeEditEnabled(boolean enabled) {
        if (txtThemeName != null) txtThemeName.setEditable(enabled);
        if (comboFontFamily != null) comboFontFamily.setDisable(!enabled);
        if (spFontSize != null) spFontSize.setDisable(!enabled);
        if (chkLineNumberAuto != null) chkLineNumberAuto.setDisable(!enabled);
        if (spLineNumberSize != null) {
            boolean auto = editingTheme != null && editingTheme.getLineNumberSize() <= 0;
            spLineNumberSize.setDisable(!enabled || auto);
        }
        for (ColorPicker picker : themeColorPickers.values()) {
            picker.setDisable(!enabled);
        }
        for (TextField field : themeColorFields.values()) {
            field.setDisable(!enabled);
        }
    }

    private void refreshThemePreviews() {
        if (editingTheme == null || previewAreas.isEmpty()) return;
        String css = ThemeCssGenerator.generateCss(editingTheme, configModel.getEditorZoom());
        String url = com.retroeditor.util.FXUtils.dataCssUrl(css);
        for (CodeArea area : previewAreas) {
            area.getStylesheets().clear();
            if (url != null) {
                area.getStylesheets().add(url);
            }
        }
    }

    private void syncThemeControlsToModel() {
        if (editingTheme == null || syncingThemeUi) return;

        if (txtThemeName != null && !editingTheme.isBuiltIn()) {
            String name = txtThemeName.getText();
            if (name != null && !name.isBlank()) {
                editingTheme.setName(name.trim());
            }
        }
        if (comboFontFamily != null) {
            editingTheme.setFontFamily(trimFontFamily(comboFontFamily.getEditor().getText()));
        }
        if (spFontSize != null && spFontSize.getValue() != null) {
            editingTheme.setFontSize(spFontSize.getValue());
        }
        boolean autoLineNumbers = chkLineNumberAuto != null && chkLineNumberAuto.isSelected();
        if (autoLineNumbers) {
            editingTheme.setLineNumberSize(-1);
        } else if (spLineNumberSize != null && spLineNumberSize.getValue() != null) {
            editingTheme.setLineNumberSize(spLineNumberSize.getValue());
        }
    }

    @FXML
    public void onDuplicateTheme(ActionEvent event) {
        if (event != null) event.consume();
        try {
            syncThemeControlsToModel();

            TextInputDialog dialog = new TextInputDialog(tr("config.theme.duplicate.defaultName", "Modo personalizado"));
            dialog.setTitle(tr("config.theme.duplicate.title", "Duplicar modo"));
            dialog.setHeaderText(tr("config.theme.duplicate.header", "Nombre del nuevo modo personalizado:"));
            initDialogOwner(dialog, event);
            Optional<String> result = dialog.showAndWait();
            if (result.isEmpty() || result.get().isBlank()) return;

            EditorTheme created = duplicateCurrentTheme(result.get());
            AppLogger.logMonitor("CONFIG", trFmt("config.theme.duplicate.done", "Modo duplicado: {0}", created.getId()));
        } catch (Exception ex) {
            AppLogger.logMonitor("CONFIG", trFmt("config.theme.duplicate.error", "Error al duplicar modo: {0}", String.valueOf(ex.getMessage())));
            AppLogger.error("ConfigController", "Error en onDuplicateTheme", ex);
            showError(trFmt("config.theme.duplicate.error", "Error al duplicar modo: {0}", String.valueOf(ex.getMessage())));
        }
    }

    /**
     * Asigna la ventana de la configuracion como propietaria de un dialogo para
     * que no quede detras del editor en Windows.
     */
    private void initDialogOwner(javafx.scene.control.Dialog<?> dialog, ActionEvent event) {
        try {
            javafx.scene.Node source = event != null ? (javafx.scene.Node) event.getSource() : null;
            javafx.stage.Window owner = source != null ? source.getScene().getWindow() : null;
            if (owner != null) {
                dialog.initOwner(owner);
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Crea un modo personalizado a partir del modo actualmente seleccionado y
     * lo selecciona en la interfaz. Separado de {@link #onDuplicateTheme(ActionEvent)}
     * para poder probar el flujo sin abrir el dialogo.
     *
     * @param themeName nombre visible del nuevo modo
     * @return el modo personalizado creado
     */
    EditorTheme duplicateCurrentTheme(String themeName) {
        EditorTheme created = themeService.duplicate(currentThemeId(), themeName);
        selectThemeInUi(created.getId());
        refreshThemeComboItems();
        showError("");
        return created;
    }

    @FXML
    public void onDeleteTheme(ActionEvent event) {
        if (event != null) event.consume();
        if (editingTheme == null || editingTheme.isBuiltIn()) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(tr("config.theme.delete.title", "Eliminar modo"));
        confirm.setHeaderText(tr("config.theme.delete.header", "Eliminar el modo personalizado")
            + ": " + editingTheme.getName());
        confirm.setContentText(tr("config.theme.delete.body", "Esta accion no se puede deshacer."));
        initDialogOwner(confirm, event);
        try {
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

            themeService.deleteCustom(editingTheme.getId());
            if (BuiltInThemes.MODERN_DARK_ID.equals(currentThemeId())) {
                configModel.setEditorTheme(BuiltInThemes.MODERN_DARK_ID);
            } else if (themeService.getTheme(currentThemeId()) == null) {
                configModel.setEditorTheme(BuiltInThemes.MODERN_DARK_ID);
            }
            selectThemeInUi(BuiltInThemes.MODERN_DARK_ID);
            refreshThemeComboItems();
            showError("");
        } catch (Exception ex) {
            AppLogger.logMonitor("CONFIG", trFmt("config.theme.delete.error", "Error al eliminar modo: {0}", String.valueOf(ex.getMessage())));
            AppLogger.error("ConfigController", "Error en onDeleteTheme", ex);
            showError(trFmt("config.theme.delete.error", "Error al eliminar modo: {0}", String.valueOf(ex.getMessage())));
        }
    }

    @FXML
    public void onResetTheme(ActionEvent event) {
        if (event != null) event.consume();
        if (editingTheme == null || editingTheme.isBuiltIn()) return;

        EditorTheme base = editingTheme.isDarkBase() ? BuiltInThemes.modernDark() : BuiltInThemes.classic();
        for (Map.Entry<String, String> colors : base.getColors().entrySet()) {
            editingTheme.setColor(colors.getKey(), colors.getValue());
        }
        editingTheme.setFontFamily(base.getFontFamily());
        editingTheme.setFontSize(base.getFontSize());
        editingTheme.setLineNumberSize(base.getLineNumberSize());
        selectThemeInUi(editingTheme.getId());
        showError("");
    }

    private static String displayFont(String fullFamily) {
        if (fullFamily == null || fullFamily.isBlank()) return "";
        return fullFamily.split(",")[0].trim();
    }

    private static String trimFontFamily(String value) {
        return value != null ? value.trim() : "";
    }

    private static String colorToString(Color color) {
        if (color == null) return "";
        if (color.getOpacity() >= 0.999) {
            return String.format("#%02x%02x%02x",
                Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255),
                Math.round(color.getBlue() * 255));
        }
        return String.format("rgba(%d, %d, %d, %s)",
            Math.round(color.getRed() * 255),
            Math.round(color.getGreen() * 255),
            Math.round(color.getBlue() * 255),
            String.format(Locale.ROOT, "%.2f", color.getOpacity()));
    }

    private static Color parseColor(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Color.web(value.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private void loadTerminalShellFromConfig() {
        if (comboTerminalShell == null) return;

        comboTerminalShell.getItems().clear();
        terminalShellCodeByLabel.clear();
        for (String code : ConfigModel.getSupportedTerminalShells()) {
            String label = terminalShellLabel(code);
            comboTerminalShell.getItems().add(label);
            terminalShellCodeByLabel.put(label, code);
        }

        String shell = configModel.getConfigProperty("terminal_shell", ConfigModel.TERMINAL_SHELL_AUTO);
        comboTerminalShell.getSelectionModel().select(terminalShellLabel(shell));
    }

    private String terminalShellLabel(String code) {
        if (ConfigModel.TERMINAL_SHELL_CMD.equals(code)) {
            return tr("config.terminal.shell.option.cmd", "cmd.exe (Windows)");
        }
        if (ConfigModel.TERMINAL_SHELL_POWERSHELL.equals(code)) {
            return tr("config.terminal.shell.option.powershell", "PowerShell (Windows)");
        }
        if (ConfigModel.TERMINAL_SHELL_PWSH.equals(code)) {
            return tr("config.terminal.shell.option.pwsh", "PowerShell 7 (pwsh)");
        }
        if (ConfigModel.TERMINAL_SHELL_BASH.equals(code)) {
            return tr("config.terminal.shell.option.bash", "Bash (Linux/macOS)");
        }
        return tr("config.terminal.shell.option.auto", "Automatico (recomendado)");
    }

    private String toTerminalShellCode(String displayLabel) {
        if (displayLabel == null || displayLabel.isBlank()) {
            return ConfigModel.TERMINAL_SHELL_AUTO;
        }
        String mapped = terminalShellCodeByLabel.get(displayLabel);
        return mapped != null ? mapped : ConfigModel.TERMINAL_SHELL_AUTO;
    }

    private void applyApplicationAppearanceToCurrentScene(String appearance) {
        if (tabPaneConfig == null) return;
        AppTheme.apply(tabPaneConfig.getScene(), appearance);
    }



    private ResourceBundle getCurrentBundle() {
        String lang = configModel.getConfigProperty("idioma", "es");
        languageService.setLanguage(lang);
        return languageService.getCurrentBundle();
    }
}
