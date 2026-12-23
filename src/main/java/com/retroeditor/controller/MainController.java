package com.retroeditor.controller;

import com.retroeditor.util.AppTheme;
import java.util.ResourceBundle;
import java.util.ArrayList;
import java.util.Optional;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Collections;
import java.util.function.Consumer;

import java.awt.Desktop;
import java.net.URI;

import java.io.InputStream;
import java.io.IOException;
import java.io.File;
import java.text.MessageFormat;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.kordamp.ikonli.javafx.FontIcon;
import javafx.event.ActionEvent;

import com.retroeditor.controller.projectExplorer.ProjectExplorerController;
import com.retroeditor.controller.config.ConfigDialogCoordinator;
import com.retroeditor.controller.editor.EditOptionsController;
import com.retroeditor.controller.editor.FileOptionsController;
import com.retroeditor.controller.editor.SnippetEditorDialog;
import com.retroeditor.controller.tools.TileEditorController;
import com.retroeditor.controller.tools.TilemapEditorController;
import com.retroeditor.controller.tools.ZxScreenEditorController;
import com.retroeditor.controller.tools.StructureViewController;
import com.retroeditor.controller.tools.TodoViewController;
import com.retroeditor.controller.ai.AiChatController;
import com.retroeditor.service.ai.AiPromptBuilder;
import com.retroeditor.service.ai.AiService;
import com.retroeditor.service.ai.AiSettings;
import com.retroeditor.service.ai.AiSettingsRepository;
import com.retroeditor.service.ai.AiStreamEvent;
import com.retroeditor.service.ai.OpenCodeProvider;
import com.retroeditor.service.ai.OpenCodeRuntime;
import com.retroeditor.service.ai.OpenCodeServerBridge;
import com.retroeditor.controller.tools.UnifiedPngToCController;
import com.retroeditor.controller.tools.GameBoyAudioEditorController;
import com.retroeditor.controller.tools.GitHubRepoBrowserController;
import com.retroeditor.controller.terminal.TerminalController;
import com.retroeditor.controller.search.ProjectContextPort;
import com.retroeditor.controller.search.SearchController;
import com.retroeditor.controller.build.BuildController;
import com.retroeditor.controller.problems.ProblemsPanel;
import com.retroeditor.controller.debug.DebugController;
import com.retroeditor.service.debug.BreakpointService;
import com.retroeditor.controller.build.CompilationListener;
import com.retroeditor.controller.help.HelpController;
import com.retroeditor.controller.update.UpdateController;
import com.retroeditor.controller.search.FileOpenPort;

import com.retroeditor.service.problems.Problem;
import com.retroeditor.service.problems.ProblemsService;
import com.retroeditor.service.CompilationDiagnosticParserService;
import com.retroeditor.service.GccSyntaxCheckService;
import com.retroeditor.service.SnippetService;
import com.retroeditor.service.SnippetRepository;
import com.retroeditor.service.ExternalFileChangeMonitor;
import com.retroeditor.service.ExternalFileChangeService;
import com.retroeditor.service.BookmarkStore;
import com.retroeditor.service.BracketMatchService;
import com.retroeditor.service.FileFormat;
import com.retroeditor.service.LineEndings;
import com.retroeditor.service.NavigationHistory;
import com.retroeditor.service.StructureViewService;
import com.retroeditor.service.IndentationService;
import com.retroeditor.service.LocalHistoryService;
import com.retroeditor.service.AutoSaveService;
import com.retroeditor.service.TodoScanService;
import com.retroeditor.service.ProjectPlatformDetectionService;
import com.retroeditor.service.ProjectProfileService;
import com.retroeditor.service.basic.BasicDialect;
import com.retroeditor.service.basic.BasicDialectResolver;
import com.retroeditor.service.basic.BasicDialectStore;
import com.retroeditor.service.PropertiesConfigRepository;
import com.retroeditor.service.syntax.SyntaxHighlighter;
import com.retroeditor.service.HomeReleaseNotesService;
import com.retroeditor.service.PluginApplicationService;
import com.retroeditor.service.ProjectSearchService;
import com.retroeditor.service.TextSearchService;
import com.retroeditor.service.FileTemplateService;
import com.retroeditor.service.ProjectStatisticsService;
import com.retroeditor.service.UserActionMonitor;
import com.retroeditor.service.ConfigRepository;
import com.retroeditor.service.WorkspaceService;
import com.retroeditor.service.tilemap.TilemapPersistenceService;
import com.retroeditor.service.zxspectrum.ZxScreenPersistenceService;
import com.retroeditor.service.CodeFormatterService;
import com.retroeditor.service.RenameRefactoringService;
import com.retroeditor.service.ExtractConstantService;
import com.retroeditor.service.ExtractFunctionService;
import com.retroeditor.model.WorkspaceModel;
import com.retroeditor.service.LanguageService;
import com.retroeditor.service.AppLogger;
import com.retroeditor.service.ThemeService;
import com.retroeditor.service.ThemeCssGenerator;
import com.retroeditor.model.EditorTheme;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.model.EditorModel;

import com.retroeditor.service.CodeFoldingService;
import com.retroeditor.service.atari.AtariBasicExportService;
import com.retroeditor.service.atari.basic.AtariBasicSyntaxException;
import com.retroeditor.service.atari.basic.AtariBasicVariant;
import com.retroeditor.service.atari.xex.AtariBasicXexExportService;
import com.retroeditor.service.atari.xex.XexException;
import com.retroeditor.service.git.GitService;
import com.retroeditor.service.git.GitModels;
import com.retroeditor.service.git.GitOperationsException;
import com.retroeditor.service.github.GitHubAuthService;
import com.retroeditor.service.github.GitHubReleaseService;
import com.retroeditor.service.github.GitHubIssueService;
import com.retroeditor.service.github.GitHubShareService;

import com.retroeditor.util.CompilationDiagnosticsUiHelper;
import com.retroeditor.util.EditorBookmarks;
import com.retroeditor.util.EditorTextActions;
import com.retroeditor.util.WordOccurrenceJump;
import com.retroeditor.util.MultiSelection;
import com.retroeditor.util.FXUtils;
import com.retroeditor.emulator.EmulatorLauncher;
import com.retroeditor.util.FoldingCodeArea;
import com.retroeditor.util.TabPaneDragSupport;
import com.retroeditor.util.SnippetTabStopNavigator;
import com.retroeditor.util.AppInfo;
import com.retroeditor.util.CommandPalette;

import com.retroeditor.view.UIElements;

import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;

import javafx.scene.Scene;
import javafx.scene.Parent;
import javafx.scene.Node;

import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;

import javafx.scene.control.Tab;
import javafx.scene.control.Menu;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.control.TabPane;
import javafx.scene.control.MenuBar;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.control.MenuItem;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.SplitPane;

import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;

import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;

import org.fxmisc.richtext.StyleClassedTextArea;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.flowless.VirtualizedScrollPane;
import com.retroeditor.util.GitDiffViewer;
import com.retroeditor.util.SystemBrowser;
import com.retroeditor.controller.home.HomeView;

public class MainController implements ProjectContextPort, FileOpenPort {
    private static final Set<String> NON_TEXT_EXTENSIONS = Set.of(
        "tap", "tzx", "z80", "sna", "gb", "gbc", "rom", "bin", "cdt", "wav", "dsk", "edsk", "class", "jar", "png", "jpg", "jpeg", "gif", "ico", "exe", "dll"
    );
    private static final String RECENT_FILES_PROPERTY = "recent_files";
    private static final String RECENT_PROJECTS_PROPERTY = "recent_projects";
    private static final String LAST_OPEN_FILE_DIR_PROPERTY = "last_open_file_directory";
    private static final String LAST_OPEN_PROJECT_DIR_PROPERTY = "last_open_project_directory";
    private static final String LAST_SESSION_PROJECT_PROPERTY = "last_session_project";
    private static final String LAST_SESSION_OPEN_FILES_PROPERTY = "last_session_open_files";
    private static final String LAST_SESSION_ACTIVE_FILE_PROPERTY = "last_session_active_file";
    private static final String EDITOR_APPEARANCE_PROPERTY = "editor_appearance";
    private static final int MAX_RECENT_ITEMS = 8;

    private final File        userConfigFile = new File(System.getProperty("user.home"), ".retroeditor.properties");

    private       FXUtils     fxUtils        = new FXUtils();
    private final ConfigModel configModel    = new ConfigModel();
    private final ThemeService themeService  = new ThemeService();

    private final EditOptionsController   editOptionsController   = new EditOptionsController();
    private final FileOptionsController   fileOptionsController   = new FileOptionsController();
    private final UnifiedPngToCController pngToCConverterController   = new UnifiedPngToCController();
    private final GameBoyAudioEditorController    gameBoyAudioEditorController    = new GameBoyAudioEditorController();
    private final GitHubRepoBrowserController     gitHubRepoBrowserController     = new GitHubRepoBrowserController();
    private final GitPanelController              gitPanelController              = new GitPanelController();
    private final GitHubShareService              gitHubShareService              = new GitHubShareService();
    private final GitHubReleaseService            gitHubReleaseService            = new GitHubReleaseService();
    private final GitService                      gitService                       = new GitService();
    private final GitHubIssueService              gitHubIssueService                = new GitHubIssueService();
    private final TerminalController      terminalController      = new TerminalController();
    private final BuildController         buildController         = new BuildController();
    private final HelpController          helpController          = new HelpController();
    private UpdateController              updateController;
    private final ConfigDialogCoordinator configDialogCoordinator = new ConfigDialogCoordinator();
    private final CompilationDiagnosticParserService compilationDiagnosticParserService = new CompilationDiagnosticParserService();
    private final ProblemsService problemsService = new ProblemsService(compilationDiagnosticParserService);
    private ProblemsPanel problemsPanel;
    private final BreakpointService breakpointService = new BreakpointService();
    private DebugController debugController;
    private boolean debugTabShown;
    private MenuItem menuItemDebugStart;
    private MenuItem menuItemDebugStop;
    private MenuItem menuItemToggleBreakpoint;
    private final CompilationDiagnosticsUiHelper compilationDiagnosticsUiHelper = new CompilationDiagnosticsUiHelper();
    private final GccSyntaxCheckService gccSyntaxCheckService = new GccSyntaxCheckService();
    private final ConfigRepository configRepository = new PropertiesConfigRepository();
    private final WorkspaceService workspaceService = new WorkspaceService();
    private final PluginApplicationService pluginApplicationService = new PluginApplicationService();
    private final ProjectPlatformDetectionService projectPlatformDetectionService = new ProjectPlatformDetectionService();
    private final BasicDialectResolver basicDialectResolver = new BasicDialectResolver();
    private final ProjectProfileService projectProfileService = new ProjectProfileService();
    private final ProjectSearchService projectSearchService = new ProjectSearchService();
    private final TextSearchService textSearchService = new TextSearchService();
    private final RenameRefactoringService renameRefactoringService = new RenameRefactoringService();
    private final ExtractConstantService extractConstantService = new ExtractConstantService();
    private final ExtractFunctionService extractFunctionService = new ExtractFunctionService();
    private final FileTemplateService fileTemplateService = new FileTemplateService();
    private final HomeReleaseNotesService homeReleaseNotesService = new HomeReleaseNotesService();
    private final SnippetService snippetService = new SnippetService();
    private final SnippetRepository snippetRepository = new SnippetRepository(configRepository, SnippetRepository.defaultFile());
    private final List<SnippetService.NamedSnippet> snippets = new java.util.ArrayList<>();

    private final ScheduledExecutorService autosaveScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "samaruc-autosave");
        t.setDaemon(true);
        return t;
    });
    private static final long AUTOSAVE_INTERVAL_SECONDS = 30;

    private int newFileCounter = 1;

    private ResourceBundle bundle;
    private EditorModel editorModel;
    private File currentProjectDir;

    private SyntaxHighlighter syntaxHighlighter;
    private ProjectExplorerController projectExplorerController;
    private SearchController searchController;
    private boolean isRefreshingLanguage = false;

    private ExternalFileChangeMonitor externalFileChangeMonitor;
    private javafx.animation.Timeline externalFileWatcherTimer;
    private File pendingExternalChangeFile;

    @FXML private MenuBar menuBar;
    @FXML private Label lblFooter;
    @FXML private Label lblCompileStatus;
    @FXML private Label lblCursorPos;
    @FXML private Label lblFileFormat;
    @FXML private Label lblGitBranch;
    @FXML private Label lblOpStatus;
    @FXML private Label lblExternalChange;
    @FXML private javafx.scene.control.ProgressIndicator progressCompile;
    @FXML private Menu menuArchivo;
    @FXML private Menu menuEdicion;
    @FXML private Menu menuVer;
    @FXML private Menu menuRefactor;
    @FXML private Menu menuHerramientas;
    @FXML private Menu menuCompilacion;
    @FXML private Menu menuGit;
    @FXML private Menu menuAyuda;
    @FXML private ToolBar toolBar;
    @FXML private TabPane tabPane;
    @FXML private AnchorPane searchDock;
    @FXML private Button btnCut;
    @FXML private Button btnOpen;
    @FXML private Button btnSave;
    @FXML private Button btnUndo;
    @FXML private Button btnRedo;
    @FXML private Button btnCopy;
    @FXML private Button btnNuevo;
    @FXML private Button btnClose;
    @FXML private Button btnPaste;
    @FXML private Button btnConfig;
    @FXML private Button btnFind;
    @FXML private Button btnFindProject;
    @FXML private Button btnCompilar;
    @FXML private Button btnCancelarCompilacion;
    @FXML private Button btnEjecutar;
    @FXML private Button btnNuevoProyecto;
    @FXML private Button btnAbrirProyecto;
    @FXML private Button btnManual;
    @FXML private Button btnGit;
    @FXML private MenuItem menuItemPegar;
    @FXML private MenuItem menuItemRename;
    @FXML private MenuItem menuItemRenameSymbol;
    @FXML private MenuItem menuItemExtractConstant;
    @FXML private MenuItem menuItemExtractFunction;
    @FXML private MenuItem menuItemTileEditor;
    @FXML private MenuItem menuItemGoToDefinition;
    @FXML private MenuItem menuItemGoToSymbol;
    @FXML private MenuItem menuItemGoToBracket;
    @FXML private MenuItem menuItemNavigateBack;
    @FXML private MenuItem menuItemNavigateForward;
    @FXML private Menu menuMultiSelection;
    @FXML private MenuItem menuItemJumpNextWord;
    @FXML private MenuItem menuItemJumpPreviousWord;
    @FXML private MenuItem menuItemSelectNextOccurrence;
    @FXML private MenuItem menuItemSelectAllOccurrences;
    @FXML private MenuItem menuItemColumnSelectionHint;
    @FXML private Menu menuBookmarks;
    @FXML private MenuItem menuItemToggleComment;
    @FXML private MenuItem menuItemExpandSelection;
    @FXML private MenuItem menuItemShrinkSelection;
    @FXML private Menu menuTransform;
    @FXML private MenuItem menuItemUpperCase;
    @FXML private MenuItem menuItemLowerCase;
    @FXML private MenuItem menuItemSortLines;
    @FXML private MenuItem menuItemSortLinesDesc;
    @FXML private MenuItem menuItemJoinLines;
    @FXML private MenuItem menuItemTrimWhitespace;
    @FXML private MenuItem menuItemToggleBookmark;
    @FXML private MenuItem menuItemNextBookmark;
    @FXML private MenuItem menuItemPreviousBookmark;
    @FXML private MenuItem menuItemSplitEditor;
    @FXML private Menu     menuFolding;
    @FXML private MenuItem menuItemFoldBlock;
    @FXML private MenuItem menuItemUnfoldBlock;
    @FXML private MenuItem menuItemGameBoyAudioEditor;
    @FXML private MenuItem menuItemProjectStats;
    @FXML private MenuItem menuItemBasicDialect;
    @FXML private Tab      sidebarProjectTab;
    @FXML private Tab      sidebarStructureTab;
    @FXML private Tab      sidebarTodoTab;
    @FXML private MenuItem menuItemTilemapEditor;
    @FXML private MenuItem menuItemZxScreenEditor;
    @FXML private MenuItem menuItemGitHubRepos;
    @FXML private MenuItem menuItemGitPanel;
    @FXML private MenuItem menuItemViewDiff;
    @FXML private MenuItem menuItemShareToGithub;
    @FXML private MenuItem menuItemPublishRelease;
    @FXML private MenuItem menuItemIssues;
    @FXML private MenuItem menuItemPngToC;
    @FXML private MenuItem menuItemGoToLine;
    @FXML private MenuItem menuItemFind;
    @FXML private MenuItem menuItemFindProject;
    @FXML private Menu menuSnippets;
    @FXML private Menu menuAi;
    @FXML private MenuItem menuItemAiExplainError;
    @FXML private MenuItem menuItemAiExplainSelection;
    @FXML private MenuItem menuItemAiOpenTerminal;
    @FXML private MenuItem menuItemInsertSnippet;
    @FXML private MenuItem menuItemManageSnippets;
    @FXML private MenuItem menuItemManual;
    @FXML private MenuItem menuItemKeyboardShortcuts;
    @FXML private MenuItem menuItemBasicManual;
    @FXML private MenuItem menuItemGbdkDocs;
    @FXML private MenuItem menuItemZ88dkDocs;
    @FXML private MenuItem menuItemCc65Docs;
    @FXML private MenuItem menuItemOpenMsxDocs;
    @FXML private MenuItem menuItemMesenDocs;
    @FXML private MenuItem menuItemPluginManual;
    @FXML private MenuItem menuItemLicenses;
    @FXML private MenuItem menuItemCheckUpdates;
    @FXML private MenuItem menuItemOpenLogs;
    @FXML private MenuItem menuItemCreditos;
    @FXML private MenuItem menuItemNuevoProyecto;
    @FXML private MenuItem menuItemAbrirProyecto;
    @FXML private MenuItem menuItemNuevo;
    @FXML private MenuItem menuItemNuevoPlantilla;
    @FXML private MenuItem menuItemAbrir;
    @FXML private MenuItem menuItemSalir;
    @FXML private MenuItem menuItemCerrar;
    @FXML private MenuItem menuItemConfig;
    @FXML private MenuItem menuItemCortar;
    @FXML private MenuItem menuItemCopiar;
    @FXML private MenuItem menuItemGuardar;
    @FXML private MenuItem menuItemGuardarTodo;
    @FXML private MenuItem menuItemRehacer;
    @FXML private MenuItem menuItemCompilar;
    @FXML private MenuItem menuItemCompilarYEjecutar;
    @FXML private MenuItem menuItemEjecutar;
    @FXML private MenuItem menuItemExportAtr;
    @FXML private MenuItem menuItemExportXex;
    @FXML private MenuItem menuItemDeshacer;
    @FXML private MenuItem menuItemGuardarComo;

    private Menu menuRecentes;
    private Menu menuRecentFiles;
    private Menu menuRecentProjects;
    private MenuItem menuClearRecentFiles;
    private MenuItem menuClearRecentProjects;
    @FXML private AnchorPane projectExplorerAnchor;
    @FXML private AnchorPane structureViewAnchor;
    private StructureViewController structureViewController;
    @FXML private AnchorPane todoViewAnchor;
    private TodoViewController todoViewController;
    @FXML private TabPane sidebarTabPane;
    @FXML private Tab gitSidebarTab;
    @FXML private AnchorPane gitSidebarAnchor;
    @FXML private AnchorPane aiChatAnchor;
    @FXML private Tab aiTab;
    private AiChatController aiChatController;
    private AiService aiService;
    private AiSettings aiSettings = AiSettings.defaults();
    private AiPromptBuilder aiPromptBuilder = new AiPromptBuilder();
    private String lastDetectedPlatform;
    private final TodoScanService todoScanService = new TodoScanService();
    @FXML private TabPane outputTabPane;
    @FXML private Tab tabTerminal;
    @FXML private Tab tabConsola;
    @FXML private Tab tabMonitor;
    @FXML private VBox outputContainer;
    @FXML private SplitPane editorOutputSplitPane;
    @FXML private StyleClassedTextArea consoleOutputArea;
    @FXML private StyleClassedTextArea debuggerOutputArea;
    @FXML private StackPane terminalContainer;
    @FXML private Button btnConsoleTop;
    @FXML private Button btnConsoleBottom;
    @FXML private Button btnClearConsole;
    @FXML private Button btnCopyConsole;
    @FXML private Button btnClearMonitor;
    @FXML private Button btnTerminalRestart;
    @FXML private Button btnTerminalClear;
    @FXML private Label lblConsoleDotError;
    @FXML private Label lblConsoleDotWarning;
    @FXML private Label lblMonitorDotError;
    @FXML private Label lblMonitorDotWarning;
    @FXML private Label lblConsoleLegendError;
    @FXML private Label lblConsoleLegendWarning;
    @FXML private Label lblMonitorLegendError;
    @FXML private Label lblMonitorLegendWarning;

    private UIElements getUIElements() {
        UIElements elements = new UIElements();

        elements.btnCompilar = btnCompilar;
        elements.btnCancelarCompilacion = btnCancelarCompilacion;
        elements.btnEjecutar = btnEjecutar;
        elements.btnNuevo = btnNuevo;
        elements.btnOpen = btnOpen;
        elements.btnSave = btnSave;
        elements.btnClose = btnClose;
        elements.btnConfig = btnConfig;
        elements.btnNuevoProyecto = btnNuevoProyecto;
        elements.btnAbrirProyecto = btnAbrirProyecto;
        elements.btnUndo = btnUndo;
        elements.btnRedo = btnRedo;
        elements.btnCut = btnCut;
        elements.btnCopy = btnCopy;
        elements.btnPaste = btnPaste;
        elements.menuArchivo = menuArchivo;
        elements.menuCompilacion = menuCompilacion;
        elements.menuEdicion = menuEdicion;
        elements.menuItemNuevo = menuItemNuevo;
        elements.menuItemAbrir = menuItemAbrir;
        elements.menuItemNuevoProyecto = menuItemNuevoProyecto;
        elements.menuItemAbrirProyecto = menuItemAbrirProyecto;
        elements.menuItemGuardar = menuItemGuardar;
        elements.menuItemGuardarTodo = menuItemGuardarTodo;
        elements.menuItemGuardarComo = menuItemGuardarComo;
        elements.menuItemCerrar = menuItemCerrar;
        elements.menuItemConfig = menuItemConfig;
        elements.menuItemSalir = menuItemSalir;
        elements.menuItemCompilar = menuItemCompilar;
        elements.menuItemCompilarYEjecutar = menuItemCompilarYEjecutar;
        elements.menuItemEjecutar = menuItemEjecutar;
        elements.menuItemFind = menuItemFind;
        elements.menuItemFindProject = menuItemFindProject;

        return elements;
    }

    // --- Menú Ver: visibilidad persistente de menús, botones y panel inferior ---
    private static final String VIEW_PANEL_BOTTOM_KEY = "view.panel.bottom";
    private Menu menuVerMenus;
    private Menu menuVerToolbar;
    private Menu menuVerBottom;
    private CheckMenuItem viewWordWrapItem;
    private CheckMenuItem viewIndentGuidesItem;
    private CheckMenuItem viewWhitespaceItem;
    private CheckMenuItem viewOccurrencesItem;
    private MenuItem viewZoomInItem;
    private MenuItem viewZoomOutItem;
    private MenuItem viewZoomResetItem;
    private CheckMenuItem viewPanelBottomItem;
    private CheckMenuItem viewTabConsoleItem;
    private CheckMenuItem viewTabMonitorItem;
    private CheckMenuItem viewTabProblemsItem;
    private CheckMenuItem viewTabTerminalItem;
    private final List<ViewMenuEntry>    viewMenuEntries    = new ArrayList<>();
    private final List<ViewButtonEntry>  viewButtonEntries  = new ArrayList<>();

    private record ViewMenuEntry(String configKey, Menu menu, CheckMenuItem item) {
    }

    private record ViewButtonEntry(String configKey, Button button, String bundleKey, CheckMenuItem item) {
    }

    private final Map<Tab, File> tabFileMap = new HashMap<>(); // Solo para mapear tabs a archivos

    private static final String HOME_TAB_ID             = "home-tab";
    private static final String TAB_PROP_GIT_DIRTY       = "git.dirtyDot";
    private static final String TAB_PROP_TILE_CONTROLLER = "tileEditor.controller";
    private static final String TAB_PROP_TILEMAP_CONTROLLER = "tilemapEditor.controller";
    private static final String TAB_PROP_ZX_SCREEN_CONTROLLER = "zxScreenEditor.controller";
    private volatile boolean lastCompilationHasErrors   = false;
    private volatile boolean lastCompilationHasWarnings = false;

    private final Map<File, CompileLineDiagnostics> compileDiagnosticsByFile = new HashMap<>();

    private static final KeyCombination ACCEL_NEW          = new KeyCodeCombination(KeyCode.N, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_OPEN         = new KeyCodeCombination(KeyCode.O, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_NEW_PROJECT  = new KeyCodeCombination(KeyCode.N, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_OPEN_PROJECT = new KeyCodeCombination(KeyCode.O, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_SAVE         = new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_SAVE_ALL     = new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_CLOSE        = new KeyCodeCombination(KeyCode.W, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_UNDO         = new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_REDO         = new KeyCodeCombination(KeyCode.Y, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_CUT          = new KeyCodeCombination(KeyCode.X, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_COPY         = new KeyCodeCombination(KeyCode.C, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_PASTE        = new KeyCodeCombination(KeyCode.V, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_SELECT_ALL   = new KeyCodeCombination(KeyCode.A, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_GOTO_LINE    = new KeyCodeCombination(KeyCode.L, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_FIND_FILE    = new KeyCodeCombination(KeyCode.F, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_FIND_PROJECT = new KeyCodeCombination(KeyCode.H, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_FIND_PROJECT_ALT = new KeyCodeCombination(KeyCode.F, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_MOVE_UP      = new KeyCodeCombination(KeyCode.UP, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_MOVE_DOWN    = new KeyCodeCombination(KeyCode.DOWN, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_TOGGLE_COMMENT = new KeyCodeCombination(KeyCode.SLASH, KeyCombination.CONTROL_DOWN);
    // En el teclado espanol la "/" es Shift+7: Ctrl+/ llega como Ctrl+Shift+7.
    private static final KeyCombination ACCEL_TOGGLE_COMMENT_ES = new KeyCodeCombination(KeyCode.DIGIT7, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_TOGGLE_COMMENT_NUMPAD = new KeyCodeCombination(KeyCode.DIVIDE, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_AUTO_COMPLETE = new KeyCodeCombination(KeyCode.SPACE, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_FORMAT_CODE   = new KeyCodeCombination(KeyCode.L, KeyCombination.CONTROL_DOWN, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_WORD_WRAP     = new KeyCodeCombination(KeyCode.Z, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_ZOOM_IN       = new KeyCodeCombination(KeyCode.EQUALS, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_ZOOM_OUT      = new KeyCodeCombination(KeyCode.MINUS, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_ZOOM_RESET    = new KeyCodeCombination(KeyCode.DIGIT0, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_RENAME_SYMBOL = new KeyCodeCombination(KeyCode.F2);
    private static final KeyCombination ACCEL_GOTO_SYMBOL   = new KeyCodeCombination(KeyCode.F12, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_GOTO_BRACKET  = new KeyCodeCombination(KeyCode.M, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_NAV_BACK      = new KeyCodeCombination(KeyCode.LEFT, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_NAV_FORWARD   = new KeyCodeCombination(KeyCode.RIGHT, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_JUMP_NEXT_WORD = new KeyCodeCombination(KeyCode.F3, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_JUMP_PREV_WORD = new KeyCodeCombination(KeyCode.F3, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_NEXT_OCCURRENCE = new KeyCodeCombination(KeyCode.J, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_ALL_OCCURRENCES = new KeyCodeCombination(KeyCode.L, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_TOGGLE_BOOKMARK = new KeyCodeCombination(KeyCode.F2, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_NEXT_BOOKMARK   = new KeyCodeCombination(KeyCode.F2, KeyCombination.ALT_DOWN);
    private static final KeyCombination ACCEL_PREV_BOOKMARK   = new KeyCodeCombination(KeyCode.F2, KeyCombination.ALT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_EXPAND_SELECTION = new KeyCodeCombination(KeyCode.RIGHT, KeyCombination.ALT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_SHRINK_SELECTION = new KeyCodeCombination(KeyCode.LEFT, KeyCombination.ALT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_UPPER_CASE      = new KeyCodeCombination(KeyCode.U, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_LOWER_CASE      = new KeyCodeCombination(KeyCode.U, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_JOIN_LINES      = new KeyCodeCombination(KeyCode.J, KeyCombination.CONTROL_DOWN);
    private static final KeyCombination ACCEL_FOLD          = new KeyCodeCombination(KeyCode.OPEN_BRACKET, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_UNFOLD        = new KeyCodeCombination(KeyCode.CLOSE_BRACKET, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_BUILD        = new KeyCodeCombination(KeyCode.F5);
    private static final KeyCombination ACCEL_RUN          = new KeyCodeCombination(KeyCode.F6);
    private static final KeyCombination ACCEL_DEBUG        = new KeyCodeCombination(KeyCode.F7);
    private static final KeyCombination ACCEL_DEBUG_STOP   = new KeyCodeCombination(KeyCode.F7, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_DEBUG_CONTINUE = new KeyCodeCombination(KeyCode.F8);
    private static final KeyCombination ACCEL_BREAKPOINT   = new KeyCodeCombination(KeyCode.F9);
    private static final KeyCombination ACCEL_STEP_OVER    = new KeyCodeCombination(KeyCode.F10);
    private static final KeyCombination ACCEL_STEP_IN      = new KeyCodeCombination(KeyCode.F11);
    private static final KeyCombination ACCEL_STEP_OUT     = new KeyCodeCombination(KeyCode.F11, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_COMMAND_PALETTE = new KeyCodeCombination(KeyCode.P, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination ACCEL_QUICK_OPEN   = new KeyCodeCombination(KeyCode.P, KeyCombination.CONTROL_DOWN);

    @FXML
    public void initialize() {
        // Cargar configuración del usuario (incluye toolchains de usuario)
        configModel.applyProperties(configRepository.load(userConfigFile));
        editOptionsController.setConfigModel(configModel);

        buildController.setEmbeddedTerminalController(terminalController);

        // Leer idioma desde configModel (ya cargado por getDefaultLanguage)
        String lang     = configModel.getConfigProperty("idioma", "es");
        File i18nDir    = new File(System.getProperty("user.home"), ".samaruc-editor/i18n");
        LanguageService langService = new LanguageService(i18nDir);
        bundle          = langService.getBundleForCode(lang);
        buildController.setBundle(bundle);
        helpController.setBundle(bundle);
        updateController = new UpdateController(
            configModel,
            () -> configRepository.save(userConfigFile, configModel.toProperties()),
            () -> tabPane.getScene() != null ? tabPane.getScene().getWindow() : null,
            this::openInSystemBrowser,
            new UpdateController.AppExit() {
                @Override public boolean hasUnsavedChanges() { return hasUnsavedEditorTabs(); }
                @Override public void saveAll()              { onSaveAllFiles(null); }
                @Override public boolean confirmExit()       { return confirmAllEditorTabsBeforeApplicationExit(); }
                @Override public void exit() {
                    shutdown();
                    UserActionMonitor.tabClosed("Aplicación cerrada para instalar una actualización");
                    Platform.exit();
                }
            });
        updateController.setBundle(bundle);

        AppLogger.setBundle(bundle);

        // Inicializar modelo, resaltador y vista
        editorModel         = new EditorModel();
        syntaxHighlighter   = new SyntaxHighlighter();
        fxUtils             = new FXUtils();
        fxUtils.setConfigModel(configModel);
        fileOptionsController.setConfigModel(configModel);
        fxUtils.setEditorAppearance(configModel.getConfigProperty(EDITOR_APPEARANCE_PROPERTY, ConfigModel.EDITOR_APPEARANCE_MODERN_DARK));
        fxUtils.setEditorThemeApplier(codeArea -> {
            String activeId = themeService.resolveActiveThemeId(configModel);
            String css = ThemeCssGenerator.generateCss(
                themeService.getThemeOrDefault(activeId), configModel.getEditorZoom());
            fxUtils.applyGeneratedEditorTheme(codeArea, css);
        });
        fxUtils.setEditorThemeSupplier(() ->
            themeService.getThemeOrDefault(themeService.resolveActiveThemeId(configModel)));
        fxUtils.setDoubleClickHandler((symbol, area) -> navigateToDefinition(symbol));
        restoreDialogDirectories();
        setupRecentMenus();
        refreshRecentMenus();

        // Configurar listener para cambios de idioma en la configuración
        configModel.idiomaProperty().addListener((obs, oldV, newV) -> {
            try {
                Locale newLocale = java.util.Locale.forLanguageTag(newV != null ? newV : "es");
                bundle           = ResourceBundle.getBundle("i18n.MessagesBundle", newLocale);
                AppLogger.setBundle(bundle);
                buildController.setBundle(bundle);
                helpController.setBundle(bundle);
                updateController.setBundle(bundle);
                if (projectExplorerController != null) projectExplorerController.setBundle(bundle);
                Platform.runLater(() -> {
                    fxUtils.refreshLanguage(getUIElements(), bundle);
                    applyBundleToUI();
                    updateCompileStatusUI();
                    refreshHomeTabLanguage();
                    gitPanelController.setBundle(bundle);
                    gitPanelController.refreshLanguage();
                });
            } catch (Exception ex) {
                AppLogger.error("MainController", "Error en initialize", ex);
            }
        });
        configModel.editorAppearanceProperty().addListener((obs, oldV, newV) -> {
            fxUtils.setEditorAppearance(newV);
            Platform.runLater(() -> {
                applyEditorAppearanceToOpenTabs();
                fxUtils.refreshMinimapThemes(tabPane, secondaryTabPane);
                if (tabPane != null && tabPane.getScene() != null) {
                    applyApplicationAppearance(tabPane.getScene(), newV);
                }
            });
        });
        configModel.editorThemeProperty().addListener((obs, oldV, newV) -> {
            Platform.runLater(() -> {
                applyEditorThemeToOpenTabs(newV);
                fxUtils.refreshMinimapThemes(tabPane, secondaryTabPane);
                if (tabPane != null && tabPane.getScene() != null) {
                    applyApplicationAppearance(tabPane.getScene(), themeToShellAppearance(newV));
                }
            });
        });
        configModel.editorZoomProperty().addListener((obs, oldV, newV) ->
            Platform.runLater(this::applyEditorZoom));

        configModel.enableLogsProperty().addListener((obs, oldV, newV) -> {
            if (terminalController != null) {
                terminalController.setEnableLogging(newV);
            }
        });

        configModel.showLineNumbersProperty().addListener((obs, oldV, newV) ->
            Platform.runLater(this::reapplyLineNumberGutters));

        configModel.showMinimapProperty().addListener((obs, oldV, newV) ->
            Platform.runLater(this::applyMinimapVisibility));

        configModel.columnRulerProperty().addListener((obs, oldV, newV) ->
            Platform.runLater(this::applyEditorGuides));
        configModel.indentGuidesProperty().addListener((obs, oldV, newV) ->
            Platform.runLater(this::applyEditorGuides));
        configModel.showWhitespaceProperty().addListener((obs, oldV, newV) ->
            Platform.runLater(this::applyEditorGuides));
        configModel.highlightOccurrencesProperty().addListener((obs, oldV, newV) ->
            Platform.runLater(this::applyEditorGuides));

        buildController.compilationRunningProperty().addListener((obs, wasRunning, isRunning) -> updateCompileStatusUI());

        if (tabPane != null) {
            TabPaneDragSupport.install(tabPane);
            installTabContextMenus();
            tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
                if (!navigating) recordNavigation(locationOf(oldTab));
                applyDiagnosticsForTab(newTab);
                persistSessionState();
                if (structureViewController != null) {
                    structureViewController.setActiveCodeArea(fxUtils.getCurrentCodeArea(tabPane));
                }
                fxUtils.updateCursorStatus(tabPane);
                // El fichero se asocia a la pestaña justo después de seleccionarla al abrir.
                Platform.runLater(this::updateFileFormatStatus);
            });
            editorModel.addFormatListener(file -> {
                if (Platform.isFxApplicationThread()) updateFileFormatStatus();
                else Platform.runLater(this::updateFileFormatStatus);
            });

            // Listener para cuando se cierran pestañas
            tabPane.getTabs().addListener((javafx.collections.ListChangeListener<Tab>) c -> {
                while (c.next()) {
                    if (c.wasRemoved() || c.wasAdded()) {
                        persistSessionState();
                    }
                    if (c.wasAdded()) {
                        List<Tab> added = new ArrayList<>(c.getAddedSubList());
                        // El fichero se asocia a la pestaña justo después de añadirla.
                        Platform.runLater(() -> added.forEach(this::attachDebugger));
                        Platform.runLater(() -> added.forEach(this::attachNavigationTracking));
                        Platform.runLater(() -> added.forEach(this::attachBookmarkPersistence));
                    }
                }
            });
        }

        // Cargar ProjectExplorer solo una vez
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ProjectExplorer.fxml"));
            Parent explorer = loader.load();
            projectExplorerController = loader.getController();
            projectExplorerController.setMainController(this);
            projectExplorerController.setBundle(bundle);
            mountInAnchor(projectExplorerAnchor, explorer);
        } catch (Exception e) {
            AppLogger.error("MainController", "Error en initialize", e);
        }

        // Cargar StructureView
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/StructureView.fxml"));
            Parent structure = loader.load();
            structureViewController = loader.getController();
            if (structureViewAnchor != null) {
                mountInAnchor(structureViewAnchor, structure);
            }
        } catch (Exception e) {
            AppLogger.error("MainController", "Error en initialize", e);
        }

        // Cargar TodoView (TODO/FIXME del proyecto)
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/TodoView.fxml"));
            Parent todoView = loader.load();
            todoViewController = loader.getController();
            if (todoViewAnchor != null) {
                mountInAnchor(todoViewAnchor, todoView);
            }
            if (todoViewController != null) {
                todoViewController.setOnTodoSelectedCallback(this::openTodoItem);
            }
        } catch (Exception e) {
            AppLogger.error("MainController", "Error en initialize", e);
        }

        // Cargar el panel del asistente IA. El servicio vive aqui y no dentro del panel
        // para poder cerrarlo al salir; el panel solo recibe los eventos ya normalizados.
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/AiChatPane.fxml"));
            Parent aiChat = loader.load();
            aiChatController = loader.getController();
            if (aiChatAnchor != null) {
                mountInAnchor(aiChatAnchor, aiChat);
            }
            aiService = new AiService(Platform::runLater, aiEvent -> {
                if (aiChatController != null) {
                    aiChatController.onStreamEvent(aiEvent);
                }
            });
            // El proveedor se construye ya pero no arranca nada: `opencode serve` se levanta
            // en el primer envio, en un hilo de trabajo.
            initAiFromSettings();
            if (aiChatController != null) {
                aiChatController.setService(aiService);
                aiChatController.setLanguageService(new LanguageService(i18nDir));
            }
        } catch (Exception e) {
            AppLogger.error("MainController", "Error en initialize", e);
        }

        // Construir el menú Ver (visibilidad de menús, botones y panel inferior)
        // y aplicar el estado persistido entre sesiones.
        buildViewMenu();

        // Restaurar el último proyecto/archivos al arrancar (la Home se abre
        // solo si no hay nada que restaurar y la preferencia está activada).
        Platform.runLater(this::restoreSessionState);

    // Deferir la inicialización del SearchController y el registro de atajos hasta que la Scene esté lista
    Platform.runLater(() -> {
            Scene scene = (tabPane != null) ? tabPane.getScene() : null;
            if (scene != null) {
        // Initialize app logger now that FXML TextAreas are available
        try { AppLogger.init(consoleOutputArea, debuggerOutputArea); } catch (Throwable ignored) {}
                registerGlobalShortcuts(scene);

                // Crear el SearchController con el Stage ya disponible como owner
                try {
                    Stage owner = (Stage) scene.getWindow();
                    searchController = new SearchController(owner, tabPane, tabFileMap, editorModel, this, this, projectSearchService, textSearchService, fxUtils);
                } catch (Exception ex) {
                    AppLogger.error("MainController", "Error en initialize", ex);
                }
            }
        });

        if (consoleOutputArea != null) {
            consoleOutputArea.setOnMouseClicked(event -> {
                if (event.getClickCount() >= 2) {
                    navigateToFileLineFromConsole();
                }
            });
        }

        if (terminalContainer != null) {
            terminalController.setEnableLogging(configModel.isEnableLogs());
            terminalController.setTerminalShell(configModel.getConfigProperty("terminal_shell", "auto"));
            terminalController.startTerminal(terminalContainer);
            if (tabTerminal != null) {
                tabTerminal.selectedProperty().addListener((obs, wasSelected, selected) -> {
                    if (selected) {
                        terminalController.requestTerminalFocus();
                    }
                });
            }
        }

        // Panel Git: acoplado en la pestaña Git de la barra lateral
        gitPanelController.setBundle(bundle);
        gitPanelController.setOnDirtyPathsChanged(this::updateGitDirtyTabMarkers);
        gitPanelController.setOnStatusChanged(this::updateGitStatusLabel);
        gitPanelController.setOperationListener(this::showOperationStatus);
        gitPanelController.setGithubTokenSupplier(
            () -> configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
        if (gitSidebarAnchor != null) {
            mountInAnchor(gitSidebarAnchor, gitPanelController.createView());
        }

        if (lblCompileStatus != null) {
            lblCompileStatus.setOnMouseClicked(event -> onCompileStatusLabelClicked());
        }
        if (lblGitBranch != null) {
            lblGitBranch.setCursor(javafx.scene.Cursor.HAND);
            lblGitBranch.setOnMouseClicked(event -> openGitPanel());
            lblGitBranch.setTooltip(new Tooltip(msg("tooltip.git.openPanel", "Abrir panel Git")));
        }

        // Inicializar iconos y tooltips
        if (btnCompilar != null) {
            btnCompilar.setGraphic(new FontIcon("fas-hammer"));
            btnCompilar.setTooltip(new Tooltip(bundle.getString("button.compile")));
            btnCompilar.disableProperty().bind(buildController.compilationRunningProperty());
        }
        if (btnCancelarCompilacion != null) {
            btnCancelarCompilacion.setGraphic(new FontIcon("fas-stop-circle"));
            btnCancelarCompilacion.setTooltip(new Tooltip(bundle.getString("button.cancelCompile")));
            btnCancelarCompilacion.disableProperty().bind(buildController.compilationRunningProperty().not());
        }
        if (btnEjecutar != null) {
            btnEjecutar.setGraphic(new FontIcon("fas-play"));
            btnEjecutar.setTooltip(new Tooltip(bundle.getString("button.run")));
            btnEjecutar.disableProperty().bind(buildController.compilationRunningProperty());
        }
        if (btnNuevo != null) {
            btnNuevo.setGraphic(new FontIcon("fas-file-alt"));
            btnNuevo.setTooltip(new Tooltip(bundle.getString("button.new")));
        }
        if (btnOpen != null) {
            btnOpen.setGraphic(new FontIcon("fas-folder-open"));
            btnOpen.setTooltip(new Tooltip(bundle.getString("button.open")));
        }
        if (btnSave != null) {
            btnSave.setGraphic(new FontIcon("fas-save"));
            btnSave.setTooltip(new Tooltip(bundle.getString("button.save")));
        }
        if (btnClose != null) {
            btnClose.setGraphic(new FontIcon("fas-times"));
            btnClose.setTooltip(new Tooltip(bundle.getString("button.close")));
        }
        if (btnConfig != null) {
            btnConfig.setGraphic(new FontIcon("fas-cog"));
            btnConfig.setTooltip(new Tooltip(bundle.getString("button.config")));
        }
        if (btnNuevoProyecto != null) {
            btnNuevoProyecto.setGraphic(new FontIcon("fas-folder-plus"));
            btnNuevoProyecto.setTooltip(new Tooltip(bundle.getString("button.newProject")));
        }
        if (btnAbrirProyecto != null) {
            btnAbrirProyecto.setGraphic(new FontIcon("fas-folder-open"));
            btnAbrirProyecto.setTooltip(new Tooltip(bundle.getString("button.openProject")));
        }
        if (btnManual != null) {
            btnManual.setGraphic(new FontIcon("fas-question-circle"));
            btnManual.setTooltip(new Tooltip(bundle.getString("tooltip.manual.open")));
        }
        if (btnGit != null) {
            btnGit.setGraphic(new FontIcon("fas-code-branch"));
            btnGit.setTooltip(new Tooltip(msg("tooltip.git.openPanel", "Abrir panel Git")));
        }
        if (btnUndo != null) {
            btnUndo.setGraphic(new FontIcon("fas-undo"));
            btnUndo.setTooltip(new Tooltip(bundle.getString("button.undo")));
        }
        if (btnRedo != null) {
            btnRedo.setGraphic(new FontIcon("fas-redo"));
            btnRedo.setTooltip(new Tooltip(bundle.getString("button.redo")));
        }
        if (btnCut != null) {
            btnCut.setGraphic(new FontIcon("fas-cut"));
            btnCut.setTooltip(new Tooltip(bundle.getString("button.cut")));
        }
        if (btnCopy != null) {
            btnCopy.setGraphic(new FontIcon("fas-copy"));
            btnCopy.setTooltip(new Tooltip(bundle.getString("button.copy")));
        }
        if (btnFind != null) {
            btnFind.setGraphic(new FontIcon("fas-search"));
            btnFind.setTooltip(new Tooltip(bundle.getString("tooltip.find.file")));
        }
        if (btnFindProject != null) {
            btnFindProject.setGraphic(new FontIcon("fas-search-plus"));
            btnFindProject.setTooltip(new Tooltip(bundle.getString("tooltip.find.project")));
        }
        if (btnPaste != null) {
            btnPaste.setGraphic(new FontIcon("fas-paste"));
            btnPaste.setTooltip(new Tooltip(bundle.getString("button.paste")));
        }
        if (btnConsoleTop != null) {
            btnConsoleTop.setTooltip(new Tooltip(bundle.getString("tooltip.console.top")));
        }
        if (btnConsoleBottom != null) {
            btnConsoleBottom.setTooltip(new Tooltip(bundle.getString("tooltip.console.bottom")));
        }
        if (btnTerminalRestart != null) {
            btnTerminalRestart.setTooltip(new Tooltip(msg("tooltip.terminal.restart", "Reiniciar terminal")));
        }
        if (btnTerminalClear != null) {
            btnTerminalClear.setTooltip(new Tooltip(msg("tooltip.terminal.clear", "Limpiar terminal")));
        }

        // Improve toolbar visual: larger toolbar, bigger icons and nicer background
        try {
            if (toolBar != null) {
                toolBar.getStyleClass().add("tool-bar");
            }

            Button[] tbButtons = new Button[] { btnNuevoProyecto, btnAbrirProyecto, btnNuevo, btnOpen, btnSave, btnClose, btnUndo, btnRedo, btnFind, btnFindProject, btnCut, btnCopy, btnPaste, btnCompilar, btnCancelarCompilacion, btnEjecutar, btnConfig, btnManual, btnGit };
            for (Button b : tbButtons) {
                if (b == null) continue;
                b.getStyleClass().add("tb-button");
                if (b.getGraphic() instanceof FontIcon) {
                    FontIcon fi = (FontIcon) b.getGraphic();
                    try { fi.setIconSize(16); } catch (Exception ignore) {}
                }
            }
        } catch (Exception ignored) {}

        // Menús y textos
        if (menuArchivo           != null) menuArchivo.setText(bundle.getString("menu.file"));
        if (menuCompilacion       != null) menuCompilacion.setText(bundle.getString("menu.project"));
        if (menuEdicion           != null) menuEdicion.setText(bundle.getString("menu.edit"));
        if (menuRefactor          != null) menuRefactor.setText(bundle.getString("menu.refactor"));
        if (menuHerramientas      != null) menuHerramientas.setText(bundle.getString("menu.tools"));
        if (menuGit               != null) menuGit.setText(bundle.getString("menu.git"));
        if (menuAi                != null) menuAi.setText(bundle.getString("menu.ai"));
        if (menuAyuda             != null) menuAyuda.setText(bundle.getString("menu.help"));
        if (menuItemNuevoProyecto != null) menuItemNuevoProyecto.setText(bundle.getString("button.newProject"));
        if (menuItemAbrirProyecto != null) menuItemAbrirProyecto.setText(bundle.getString("button.openProject"));
        if (menuItemNuevo         != null) menuItemNuevo.setText(bundle.getString("button.new"));
        if (menuItemNuevoPlantilla != null) menuItemNuevoPlantilla.setText(bundle.getString("menu.file.newFromTemplate"));
        if (menuItemAbrir         != null) menuItemAbrir.setText(bundle.getString("button.open"));
        if (menuItemGuardar       != null) menuItemGuardar.setText(bundle.getString("button.save"));
        if (menuItemGuardarComo   != null) menuItemGuardarComo.setText(bundle.getString("button.saveAs"));
        if (menuItemCerrar        != null) menuItemCerrar.setText(bundle.getString("button.close"));
        if (menuItemConfig        != null) menuItemConfig.setText(bundle.getString("button.config"));
        if (menuItemSalir         != null) menuItemSalir.setText(bundle.getString("menu.exit"));
        if (menuItemCompilar      != null) menuItemCompilar.setText(bundle.getString("button.compile"));
        if (menuItemEjecutar      != null) menuItemEjecutar.setText(bundle.getString("button.run"));
        if (menuItemExportAtr     != null) menuItemExportAtr.setText(bundle.getString("menu.export.atr"));
        if (menuItemExportXex     != null) menuItemExportXex.setText(bundle.getString("menu.export.xex"));
        if (menuItemDeshacer      != null) menuItemDeshacer.setText(bundle.getString("button.undo"));
        if (menuItemRehacer       != null) menuItemRehacer.setText(bundle.getString("button.redo"));
        if (menuItemCortar        != null) menuItemCortar.setText(bundle.getString("button.cut"));
        if (menuItemCopiar        != null) menuItemCopiar.setText(bundle.getString("button.copy"));
        if (menuItemPegar         != null) menuItemPegar.setText(bundle.getString("button.paste"));
        if (menuItemRename        != null) menuItemRename.setText(bundle.getString("menu.rename"));
        if (menuItemRenameSymbol != null) menuItemRenameSymbol.setText(bundle.getString("menu.rename.symbol"));
        if (menuItemExtractConstant != null) menuItemExtractConstant.setText(bundle.getString("menu.refactor.extractConstant"));
        if (menuItemExtractFunction != null) menuItemExtractFunction.setText(bundle.getString("menu.refactor.extractFunction"));
        if (menuItemTileEditor    != null) menuItemTileEditor.setText(bundle.getString("menu.tools.tileEditor"));
        applyMenuAndPanelTexts();
        if (menuItemTilemapEditor != null) menuItemTilemapEditor.setText(bundle.getString("menu.tools.tilemapEditor"));
        if (menuItemZxScreenEditor != null) menuItemZxScreenEditor.setText(bundle.getString("menu.tools.zxScreenEditor"));
        if (menuItemPngToC != null) menuItemPngToC.setText(bundle.getString("menu.tools.pngToC"));
        if (menuItemGoToLine      != null) menuItemGoToLine.setText(bundle.getString("menu.goto.line"));
        if (menuItemFind          != null) menuItemFind.setText(bundle.getString("menu.find.file"));
        if (menuItemFindProject   != null) menuItemFindProject.setText(bundle.getString("menu.find.project"));
        if (menuSnippets          != null) menuSnippets.setText(bundle.getString("menu.edit.snippets"));
        if (menuItemInsertSnippet != null) menuItemInsertSnippet.setText(bundle.getString("menu.edit.snippets.insert"));
        if (menuItemManageSnippets != null) menuItemManageSnippets.setText(bundle.getString("menu.edit.snippets.manage"));
        if (menuItemManual        != null) menuItemManual.setText(bundle.getString("menu.help.manual"));
        if (menuItemKeyboardShortcuts != null) menuItemKeyboardShortcuts.setText(bundle.getString("menu.help.keyboardShortcuts"));
        if (menuItemBasicManual   != null) menuItemBasicManual.setText(bundle.getString("menu.help.basicManual"));
        if (menuItemGbdkDocs      != null) menuItemGbdkDocs.setText(bundle.getString("menu.help.gbdkDocs"));
        if (menuItemZ88dkDocs     != null) menuItemZ88dkDocs.setText(bundle.getString("menu.help.z88dkDocs"));
        if (menuItemCc65Docs      != null) menuItemCc65Docs.setText(bundle.getString("menu.help.cc65Docs"));
        if (menuItemOpenMsxDocs   != null) menuItemOpenMsxDocs.setText(bundle.getString("menu.help.openMsxDocs"));
        if (menuItemMesenDocs     != null) menuItemMesenDocs.setText(bundle.getString("menu.help.mesenDocs"));
        if (menuItemPluginManual  != null) menuItemPluginManual.setText(bundle.getString("menu.help.pluginsManual"));
        if (menuItemLicenses      != null) menuItemLicenses.setText(bundle.getString("menu.help.licenses"));
        if (menuItemOpenLogs      != null) menuItemOpenLogs.setText(bundle.getString("menu.help.openLogs"));
        if (menuItemCheckUpdates  != null) menuItemCheckUpdates.setText(bundle.getString("menu.help.checkUpdates"));
        if (menuItemCreditos      != null) menuItemCreditos.setText(bundle.getString("menu.help.credits"));
        
        if (lblFooter != null) {
            lblFooter.setText(msg("footer.copyright", "Desarrollado por Andres Gimenez © 2025") + " - v" + AppInfo.getVersion());
        }
        if (lblCursorPos != null) {
            fxUtils.setCursorStatusLabel(lblCursorPos);
        }
        updateFileFormatStatus();

        installDebugMenu();
        updateOutputTabsI18n();
        applyDiagnosticLegendI18n();

        applyMenuAccelerators();
        applyShortcutTooltips();

        // Attach stylesheet to the Scene according to the configured appearance
        Platform.runLater(() -> {
            try {
                if (tabPane != null && tabPane.getScene() != null) {
                    applyApplicationAppearance(tabPane.getScene(), themeToShellAppearance(null));
                }
            } catch (Exception ignored) {}
        });
        Platform.runLater(() -> {
            applyEditorThemeToOpenTabs();
            applyMinimapVisibility();
            fxUtils.refreshMinimapThemes(tabPane, secondaryTabPane);
        });

        if (menuItemCompilar != null) {
            menuItemCompilar.disableProperty().bind(buildController.compilationRunningProperty());
        }
        if (menuItemCompilarYEjecutar != null) {
            menuItemCompilarYEjecutar.disableProperty().bind(buildController.compilationRunningProperty());
        }
        if (menuItemEjecutar != null) {
            menuItemEjecutar.disableProperty().bind(buildController.compilationRunningProperty());
        }
        updateCompileStatusUI();

        startExternalFileWatcher();
        scheduleAutosave();
    }

    /**
     * Monta el contenido de una pestana del sidebar dentro de su AnchorPane, anclado a los
     * cuatro lados. Sin anchors el AnchorPane dimensiona el hijo a su tamano preferido y el
     * panel no se estira al redimensionar el divisor principal.
     */
    private void mountInAnchor(AnchorPane anchor, Parent content) {
        AnchorPane.setTopAnchor(content, 0.0);
        AnchorPane.setRightAnchor(content, 0.0);
        AnchorPane.setBottomAnchor(content, 0.0);
        AnchorPane.setLeftAnchor(content, 0.0);
        anchor.getChildren().setAll(content);
    }

    @FXML
    private void onFindInFile(ActionEvent event) {
        if (searchController != null) searchController.showFindInFileDialog();
    }

    @FXML
    private void onGoToLine(ActionEvent event) {
        editOptionsController.onGoToLine(event, tabPane, bundle);
    }

    @FXML
    private void onGoToDefinition(ActionEvent event) {
        CodeArea codeArea = fxUtils.getCurrentCodeArea(tabPane);
        if (codeArea == null) return;
        FoldingCodeArea.expandAllFolds(codeArea);
        String text = codeArea.getText();
        int caret = codeArea.getCaretPosition();
        String symbol = editOptionsController.extractWordAtCaret(text, caret);
        if (symbol == null || symbol.isBlank()) return;
        navigateToDefinition(symbol);
    }

    private void navigateToDefinition(String symbol) {
        Tab selectedTab = fxUtils.getSelectedTab(tabPane);
        File currentFile = selectedTab != null ? tabFileMap.get(selectedTab) : null;

        EditOptionsController.DefinitionResult result = editOptionsController.findDefinition(
            symbol, currentFile, currentProjectDir, tabFileMap, editorModel
        );

        if (result != null) {
            openFileFromExplorer(result.getFile());
            Platform.runLater(() -> {
                editOptionsController.goToLine(tabPane, result.getLine());
                UserActionMonitor.goToLineExecuted(result.getLine());
            });
        } else {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("dialog.definition.notfound.title", "Ir a definición"));
            alert.setHeaderText(null);
            alert.setContentText(msgFmt("dialog.definition.notfound.symbol", "No se encontró la definición de ''{0}''.", symbol));
            alert.showAndWait();
        }
    }

    private String msgFmt(String key, String fallback, Object... args) {
        return MessageFormat.format(msg(key, fallback), args);
    }

    private TabPane secondaryTabPane = null;
    private javafx.scene.control.SplitPane editorSplitPane = null;

    @FXML
    private void onSplitEditor(ActionEvent event) {
        if (editorSplitPane == null) {
            secondaryTabPane = new TabPane();
            secondaryTabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.ALL_TABS);
            TabPaneDragSupport.install(secondaryTabPane);
            installTabContextMenus();
            trackEditorTabs(secondaryTabPane);
            fxUtils.applyMinimapVisibility(secondaryTabPane);
            fxUtils.refreshMinimapThemes(secondaryTabPane);

            javafx.scene.Parent parent = tabPane.getParent();
            if (parent instanceof javafx.scene.layout.Pane pane) {
                int idx = pane.getChildren().indexOf(tabPane);
                if (idx >= 0) {
                    editorSplitPane = new javafx.scene.control.SplitPane();
                    editorSplitPane.setOrientation(javafx.geometry.Orientation.HORIZONTAL);
                    pane.getChildren().remove(tabPane);
                    editorSplitPane.getItems().addAll(tabPane, secondaryTabPane);
                    editorSplitPane.setDividerPositions(0.5);
                    pane.getChildren().add(idx, editorSplitPane);
                }
            }
        } else {
            // Devolver todas las pestañas del panel secundario al principal
            // antes de descartarlo (evita que queden huérfanas).
            if (secondaryTabPane != null && tabPane != null) {
                for (Tab tab : new ArrayList<>(secondaryTabPane.getTabs())) {
                    secondaryTabPane.getTabs().remove(tab);
                    tabPane.getTabs().add(tab);
                }
            }
            javafx.scene.Parent parent = editorSplitPane.getParent();
            if (parent instanceof javafx.scene.layout.Pane pane) {
                int idx = pane.getChildren().indexOf(editorSplitPane);
                if (idx >= 0) {
                    editorSplitPane.getItems().remove(tabPane);
                    pane.getChildren().remove(editorSplitPane);
                    pane.getChildren().add(idx, tabPane);
                    editorSplitPane = null;
                    secondaryTabPane = null;
                }
            }
        }
    }


    @FXML
    private void onFindInProject(ActionEvent event) {
        if (searchController != null) searchController.showFindInProjectDialog();
    }

    /**
     * Decisión de sincronización antes de compilar/ejecutar.
     */
    private enum BuildSync { PROCEED_UNCHANGED, PROCEED_SYNCED, ABORT }

    /**
     * Acción elegida por el usuario ante un cambio externo detectado.
     */
    private enum ExternalChangeAction { RELOAD, OVERWRITE, DISK_ONLY, CANCEL }

    /**
     * Muestra el diálogo de confirmación ante un cambio externo en disco.
     *
     * @param fileName nombre del archivo afectado
     * @param forSave {@code true} si el diálogo se muestra antes de guardar
     *     (única opción «conservar» = sobrescribir); {@code false} si se muestra
     *     antes de compilar/ejecutar (añade la opción «usar la versión de disco»)
     * @return la acción elegida, o {@link Optional#empty()} si se cerró el diálogo
     */
    private Optional<ExternalChangeAction> askExternalChangeAction(String fileName, boolean forSave) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        Stage owner = getStage();
        if (owner != null) alert.initOwner(owner);
        alert.setTitle(msg("external.change.title", "El archivo ha cambiado en disco"));
        alert.setHeaderText(msg("external.change.header", "Cambio externo detectado"));
        alert.setContentText(msgFmt(
            "external.change.content",
            "El archivo ''{0}'' fue modificado fuera del editor (p. ej. por opencode).\n¿Cómo quieres continuar?",
            fileName
        ));

        ButtonType reload = new ButtonType(msg("external.change.reload", "Recargar desde disco"), ButtonBar.ButtonData.OK_DONE);
        ButtonType overwrite = new ButtonType(msg("external.change.keep", "Conservar mi versión del editor"), ButtonBar.ButtonData.OTHER);
        ButtonType diskOnly = forSave ? null
            : new ButtonType(msg("external.change.diskOnly", "No tocar: usar la versión de disco"), ButtonBar.ButtonData.OTHER);
        ButtonType cancel = new ButtonType(msg("dialog.template.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);

        if (forSave) {
            alert.getButtonTypes().setAll(reload, overwrite, cancel);
        } else {
            alert.getButtonTypes().setAll(reload, overwrite, diskOnly, cancel);
        }

        return alert.showAndWait().map(button -> {
            if (button == reload) return ExternalChangeAction.RELOAD;
            if (button == overwrite) return ExternalChangeAction.OVERWRITE;
            if (diskOnly != null && button == diskOnly) return ExternalChangeAction.DISK_ONLY;
            return ExternalChangeAction.CANCEL;
        });
    }

    /**
     * Recarga una pestaña desde disco y actualiza la huella registrada.
     *
     * @return {@code true} si la recarga tuvo éxito
     */
    private boolean reloadTabFromDisk(Tab tab, File file, CodeArea codeArea) {
        try {
            editorModel.openFile(file);
        } catch (IOException ex) {
            terminalController.appendConsoleOutput(msgFmt("main.external.reloadFailed", "No se pudo recargar el archivo desde disco: {0}", String.valueOf(ex.getMessage())), consoleOutputArea);
            return false;
        }
        String fresh = editorModel.getFileContent(file);
        String reloaded = fresh != null ? fresh : "";
        codeArea.replaceText(reloaded);
        fxUtils.markTabSaved(tab, fxUtils.getDefaultFileName(tab), reloaded);
        terminalController.appendConsoleOutput(msgFmt("main.external.reloaded", "Archivo recargado desde disco: {0}", file.getName()), consoleOutputArea);
        return true;
    }

    /**
     * Detecta cambios externos en el archivo de la pestaña activa antes de
     * compilar o ejecutar. Si el archivo en disco se modificó fuera del editor
     * (p. ej. por opencode), pregunta al usuario cómo continuar.
     *
     * @return {@link BuildSync#PROCEED_UNCHANGED} si no hay conflicto y el flujo
     *     normal (guardar + compilar) puede continuar; {@link BuildSync#PROCEED_SYNCED}
     *     si el conflicto ya se resolvió (recargado, sobrescrito o «usar disco»)
     *     y debe omitirse el guardado automático; {@link BuildSync#ABORT} para
     *     cancelar la operación.
     */
    private BuildSync ensureFileSyncedBeforeBuild() {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        if (tab == null) return BuildSync.PROCEED_UNCHANGED;
        File file = tabFileMap.get(tab);
        if (file == null) return BuildSync.PROCEED_UNCHANGED;
        CodeArea codeArea = fxUtils.getCodeArea(tab);
        if (codeArea == null) return BuildSync.PROCEED_UNCHANGED;

        String registered = fxUtils.getDiskFingerprint(tab);
        if (registered == null) return BuildSync.PROCEED_UNCHANGED;
        if (!ExternalFileChangeService.hasExternalChange(file, registered)) {
            return BuildSync.PROCEED_UNCHANGED;
        }

        Optional<ExternalChangeAction> decision = askExternalChangeAction(file.getName(), false);
        if (decision.isEmpty()) return BuildSync.ABORT;

        return switch (decision.get()) {
            case RELOAD -> reloadTabFromDisk(tab, file, codeArea) ? BuildSync.PROCEED_SYNCED : BuildSync.ABORT;
            case OVERWRITE -> {
                boolean saved = fileOptionsController.onSaveFile(null, tabPane, tabFileMap, editorModel);
                if (!saved) {
                    terminalController.appendConsoleOutput(msg("main.external.overwriteFailed", "No se pudo guardar la versión del editor sobre el disco."), consoleOutputArea);
                    yield BuildSync.ABORT;
                }
                terminalController.appendConsoleOutput(msgFmt("main.external.overwritten", "Versión del editor guardada sobre el disco: {0}", file.getName()), consoleOutputArea);
                yield BuildSync.PROCEED_SYNCED;
            }
            case DISK_ONLY -> {
                terminalController.appendConsoleOutput(msgFmt("main.external.diskOnly", "Se compilará la versión del disco (el editor no se modifica): {0}", file.getName()), consoleOutputArea);
                yield BuildSync.PROCEED_SYNCED;
            }
            case CANCEL -> BuildSync.ABORT;
        };
    }

    @FXML
    private void onCompilar(ActionEvent event) {
        BuildSync sync = ensureFileSyncedBeforeBuild();
        if (sync == BuildSync.ABORT) return;
        if (sync == BuildSync.PROCEED_UNCHANGED) {
            boolean saved = fileOptionsController.onSaveFile(event, tabPane, tabFileMap, editorModel);
            if (!saved) {
                terminalController.appendConsoleOutput(msg("build.compile.unsaved", "No se puede compilar: el archivo no está guardado."), consoleOutputArea);
                return;
            }
        }
        lastCompilationHasErrors = false;
        lastCompilationHasWarnings = false;
        updateCompileStatusUI();
        clearCompileDiagnostics();
        buildController.onCompilar(
            event,
            consoleOutputArea,
            tabPane,
            tabFileMap,
            configModel,
            currentProjectDir,
            compilationListener
        );
    }

    @FXML
    private void onCancelarCompilacion(ActionEvent event) {
        buildController.cancelActiveCompilation(consoleOutputArea);
    }

    @FXML
    private void onEjecutar(ActionEvent event) {
        BuildSync sync = ensureFileSyncedBeforeBuild();
        if (sync == BuildSync.ABORT) return;
        if (sync == BuildSync.PROCEED_UNCHANGED) {
            boolean saved = fileOptionsController.onSaveFile(event, tabPane, tabFileMap, editorModel);
            if (!saved) {
                terminalController.appendConsoleOutput(msg("build.compile.unsaved", "No se puede compilar: el archivo no está guardado."), consoleOutputArea);
                return;
            }
        }
        buildController.onEjecutar(
            event,
            consoleOutputArea,
            tabPane,
            tabFileMap,
            configModel,
            currentProjectDir,
            getStage()
        );
    }

    @FXML
    private void onCompilarYEjecutar(ActionEvent event) {
        onEjecutar(event);
    }

    @FXML
    private void onExportAtr(ActionEvent event) {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        File source = tab != null ? tabFileMap.get(tab) : null;
        if (source == null || !BasicDialectResolver.isBasicFile(source)) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("menu.export.atr", "Exportar ATR"));
            alert.setHeaderText(msg("menu.export.atr", "Exportar ATR"));
            alert.setContentText(msg("atari.export.noSource", "Abre un fichero .bas para exportar la imagen ATR."));
            alert.showAndWait();
            return;
        }
        if (basicDialectResolver.resolve(source, currentProjectDir) != BasicDialect.ATARI) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("menu.export.atr", "Exportar ATR"));
            alert.setHeaderText(msg("menu.export.atr", "Exportar ATR"));
            alert.setContentText(msg("basic.dialect.notAtari",
                    "Este .bas no parece un programa Atari BASIC. Fija el dialecto con 'Herramientas > Dialecto BASIC...' antes de exportar el ATR."));
            alert.showAndWait();
            return;
        }

        BuildSync sync = ensureFileSyncedBeforeBuild();
        if (sync == BuildSync.ABORT) return;
        if (sync == BuildSync.PROCEED_UNCHANGED) {
            boolean saved = fileOptionsController.onSaveFile(event, tabPane, tabFileMap, editorModel);
            if (!saved) return;
        }

        String name = source.getName();
        int dot = name.lastIndexOf('.');
        String baseName = dot >= 0 ? name.substring(0, dot) : name;

        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle(msg("menu.export.atr", "Exportar ATR"));
        chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Atari ATR (*.atr)", "*.atr"));
        chooser.setInitialFileName(baseName + ".atr");
        File target = chooser.showSaveDialog(getStage());
        if (target == null) return;

        AtariBasicVariant variant = AtariBasicVariant.fromConfig(
                configModel.getConfigProperty("atari_basic_variant", AtariBasicVariant.ATARI_BASIC.name()));
        try {
            new AtariBasicExportService().exportToAtr(
                    source.toPath(), target.toPath(), AtariBasicExportService.DEFAULT_ENTRY_NAME, variant);
            terminalController.appendConsoleOutput(
                    msgFmt("atari.info.atrExported", "Imagen ATR exportada: {0}", target.getName()), consoleOutputArea);
        } catch (AtariBasicSyntaxException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(msg("atari.error.syntax.title", "Error de sintaxis Atari BASIC"));
            alert.setHeaderText(msg("atari.error.syntax.header", "No se pudo generar la imagen ATR"));
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
            terminalController.appendConsoleOutput(
                    msg("atari.error.syntax.prefix", "Error de sintaxis Atari BASIC") + ": " + ex.getMessage(), consoleOutputArea);
        } catch (IOException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(msg("menu.export.atr", "Exportar ATR"));
            alert.setHeaderText(msg("atari.error.export.header", "No se pudo escribir la imagen ATR"));
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
        }
    }

    @FXML
    private void onExportXex(ActionEvent event) {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        File source = tab != null ? tabFileMap.get(tab) : null;
        if (source == null || !BasicDialectResolver.isBasicFile(source)) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("menu.export.xex", "Exportar XEX"));
            alert.setHeaderText(msg("menu.export.xex", "Exportar XEX"));
            alert.setContentText(msg("atari.export.xexNoSource",
                    "Abre un fichero .bas para exportar un XEX (requiere Atari BASIC Rev. B/C)."));
            alert.showAndWait();
            return;
        }
        if (basicDialectResolver.resolve(source, currentProjectDir) != BasicDialect.ATARI) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("menu.export.xex", "Exportar XEX"));
            alert.setHeaderText(msg("menu.export.xex", "Exportar XEX"));
            alert.setContentText(msg("atari.export.xexNotAtari",
                    "Este .bas no parece un programa Atari BASIC. Fija el dialecto con 'Herramientas > Dialecto BASIC...' antes de exportar el XEX."));
            alert.showAndWait();
            return;
        }

        BuildSync sync = ensureFileSyncedBeforeBuild();
        if (sync == BuildSync.ABORT) return;
        if (sync == BuildSync.PROCEED_UNCHANGED) {
            boolean saved = fileOptionsController.onSaveFile(event, tabPane, tabFileMap, editorModel);
            if (!saved) return;
        }

        String name = source.getName();
        int dot = name.lastIndexOf('.');
        String baseName = dot >= 0 ? name.substring(0, dot) : name;

        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle(msg("menu.export.xex", "Exportar XEX"));
        chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Atari XEX (*.xex)", "*.xex"));
        chooser.setInitialFileName(baseName + ".xex");
        File target = chooser.showSaveDialog(getStage());
        if (target == null) return;

        AtariBasicVariant variant = AtariBasicVariant.fromConfig(
                configModel.getConfigProperty("atari_basic_variant", AtariBasicVariant.ATARI_BASIC.name()));
        try {
            new AtariBasicXexExportService().exportToXex(source.toPath(), target.toPath(), variant);
            terminalController.appendConsoleOutput(
                    msgFmt("atari.info.xexExported", "XEX exportado: {0}", target.getName()), consoleOutputArea);
            terminalController.appendConsoleOutput(
                    msg("atari.info.xexRequiresBasic",
                            "El XEX requiere Atari BASIC Rev. B/C activo para ejecutarse."), consoleOutputArea);
        } catch (AtariBasicSyntaxException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(msg("atari.error.syntax.title", "Error de sintaxis Atari BASIC"));
            alert.setHeaderText(msg("atari.error.syntax.header", "No se pudo generar el programa Atari BASIC"));
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
            terminalController.appendConsoleOutput(
                    msg("atari.error.syntax.prefix", "Error de sintaxis Atari BASIC") + ": " + ex.getMessage(), consoleOutputArea);
        } catch (XexException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(msg("atari.error.xex.title", "Error al empaquetar el XEX"));
            alert.setHeaderText(msg("atari.error.xex.header", "No se pudo empaquetar el XEX"));
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
            terminalController.appendConsoleOutput(
                    msgFmt("atari.error.xex", "Error al empaquetar el XEX: {0}", ex.getMessage()), consoleOutputArea);
        } catch (IOException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(msg("atari.error.export.xex.title", "Error al escribir el XEX"));
            alert.setHeaderText(msg("atari.error.export.xex.header", "No se pudo escribir el XEX"));
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
        }
    }

    @FXML
    public void onFormatCode(ActionEvent event) {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        if (tab == null) return;
        CodeArea codeArea = fxUtils.getCodeArea(tab);
        if (codeArea == null) return;
        String fileName = tab.getText();
        FoldingCodeArea.expandAllFolds(codeArea);
        String formatted = CodeFormatterService.formatCode(codeArea.getText(), fileName);
        codeArea.replaceText(formatted);
    }

    @FXML
    private void onNuevoProyecto(ActionEvent event) {
        File creado = fxUtils.createNewProject(getStage(), bundle, resolveInitialProjectDirectory());
        if (creado != null) {
            if (fxUtils.wasLastCreatedProjectGameBoyTemplate()) {
                configModel.applyGameBoyProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectSpectrumTemplate()) {
                configModel.applySpectrumProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectCpcTemplate()) {
                configModel.applyCpcProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectSmsTemplate()) {
                configModel.applySmsProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectGameGearTemplate()) {
                configModel.applyGameGearProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectMsxTemplate()) {
                configModel.applyMsxProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectNesTemplate()) {
                configModel.applyNesProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectCc65Template()) {
                configModel.applyAtariProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectCc65C64Template()) {
                configModel.applyC64Profile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectAtariBasicTemplate()) {
                configModel.setConfigProperty("atari_basic_variant",
                        fxUtils.getLastCreatedAtariBasicVariant().name());
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectSpectrumAsmTemplate()) {
                configModel.applySpectrumProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            } else if (fxUtils.wasLastCreatedProjectAtariAsmTemplate()) {
                configModel.applyAtariProfile();
                configRepository.save(userConfigFile, configModel.toProperties());
            }

            UserActionMonitor.projectCreated(creado.getAbsolutePath());
            setProyectoActual(creado);

            File defaultMainFile = new File(creado, "src/main.c");
            if (!defaultMainFile.isFile()) {
                defaultMainFile = new File(creado, "src/main.bas");
            }
            if (!defaultMainFile.isFile()) {
                defaultMainFile = new File(creado, "src/main.asm");
            }
            if (defaultMainFile.isFile()) {
                openFileFromExplorer(defaultMainFile);
            }
        } else {
            if (fxUtils.wasLastCreatedProjectGitHubTemplate()) {
                onOpenGitHubRepoBrowser(null);
                return;
            }
            if (fxUtils.wasLastProjectCreationCancelled()) {
                UserActionMonitor.errorOccurred("PROJECT_CREATE", "Dialogo de proyecto cancelado");
                return;
            }
            UserActionMonitor.errorOccurred("PROJECT_CREATE", "No se pudo crear la carpeta del proyecto");
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(bundle.getString("alert.project.create.title"));
            alert.setHeaderText(bundle.getString("alert.project.create.header"));
            alert.setContentText(bundle.getString("alert.project.create.content"));
            alert.showAndWait();
        }
    }

    @FXML
    private void onAbrirProyecto(ActionEvent event) {
        File carpeta = fxUtils.openExistingProject(getStage(), bundle, resolveInitialProjectDirectory());
        if (carpeta != null) {
            UserActionMonitor.projectOpened(carpeta.getAbsolutePath());
            setProyectoActual(carpeta);
            maybeApplyDetectedProfileForOpenedProject(carpeta);
        } else {
            UserActionMonitor.errorOccurred("PROJECT_OPEN", "Diálogo de proyecto cancelado");
        }
    }

    private void maybeApplyDetectedProfileForOpenedProject(File projectDir) {
        ProjectPlatformDetectionService.DetectionResult detected = projectPlatformDetectionService.detectProjectPlatform(projectDir);
        if (detected == null) return;

        ProjectPlatformDetectionService.Platform platform = detected.getPlatform();
        if (platform != ProjectPlatformDetectionService.Platform.UNKNOWN) {
            lastDetectedPlatform = platform.name();
        }
        // SMS/Game Gear y las plataformas no reconocidas no tienen toolchain integrada,
        // asi que no hay perfil que proponer: antes caian en el nombre de ZX Spectrum.
        ProjectProfileService.Profile profile = projectProfileService.profileFor(platform).orElse(null);
        if (profile == null) return;
        // Un proyecto de Atari BASIC (.bas) no usa toolchain: no proponer el perfil CC65.
        if (platform == ProjectPlatformDetectionService.Platform.ATARI && hasAtariBasicSources(projectDir)) return;
        if (projectProfileService.isCurrentProfile(platform, configModel)) return;

        String detectedProfileName = msg(profile.bundleKey(), profile.fallbackName());
        String confidenceText = Integer.toString(detected.getConfidence());
        String evidence = detected.getEvidence() != null ? detected.getEvidence() : "";

        ButtonType applyButton = new ButtonType(msg("dialog.project.detected.action.apply", "Aplicar perfil"), javafx.scene.control.ButtonBar.ButtonData.YES);
        ButtonType keepButton = new ButtonType(msg("dialog.project.detected.action.keep", "Mantener actual"), javafx.scene.control.ButtonBar.ButtonData.NO);
        ButtonType cancelButton = new ButtonType(msg("dialog.project.detected.action.cancel", "Cancelar"), javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
            msg("dialog.project.detected.content", "Se ha detectado una plataforma para este proyecto. ¿Quieres aplicar su perfil de compilación?")
                + "\n\n"
                + msg("dialog.project.detected.content.profile", "Perfil detectado:") + " " + detectedProfileName
                + "\n"
                + msg("dialog.project.detected.content.confidence", "Confianza:") + " " + confidenceText + "%"
                + (evidence.isBlank() ? "" : "\n" + msg("dialog.project.detected.content.evidence", "Evidencias:") + " " + evidence),
            applyButton,
            keepButton,
            cancelButton
        );

        alert.setTitle(msg("dialog.project.detected.title", "Perfil detectado"));
        alert.setHeaderText(msg("dialog.project.detected.header", "El proyecto abierto parece ser de otra plataforma"));

        Optional<ButtonType> selected = alert.showAndWait();
        if (!selected.isPresent() || selected.get() != applyButton) return;

        projectProfileService.apply(platform, configModel);
        configRepository.save(userConfigFile, configModel.toProperties());
    }

    /** True si el proyecto contiene fuentes de Atari BASIC (.bas). */
    private static boolean hasAtariBasicSources(File projectDir) {
        if (projectDir == null || !projectDir.isDirectory()) return false;
        try (java.util.stream.Stream<java.nio.file.Path> paths = java.nio.file.Files.walk(projectDir.toPath())) {
            return paths.filter(java.nio.file.Files::isRegularFile)
                .limit(300)
                .anyMatch(p -> p.getFileName() != null
                    && p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".bas"));
        } catch (java.io.IOException ex) {
            return false;
        }
    }


    private String msg(String key, String fallback) {
        if (bundle == null) return fallback;
        try {
            return bundle.getString(key);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    /**
     * Resuelve una clave i18n para las plantillas; devuelve null si no se encuentra
     * para que el servicio use el texto por defecto de la plantilla.
     */
    private String msgFromBundle(String key) {
        return msg(key, null);
    }

    public File getCurrentProjectDir() { return currentProjectDir; }

    // Expose MenuBar for plugins or other host integrations
    public MenuBar getMenuBar() { return menuBar; }

    public void setProyectoActual(File carpeta) {
        File previousProject = this.currentProjectDir;
        this.currentProjectDir = carpeta;
        if (previousProject != null && !sameFile(previousProject, carpeta)) {
            closeTabsFromPreviousProject(previousProject, carpeta);
        }
        UserActionMonitor.projectSet(carpeta != null ? carpeta.getName() : null);

        if (terminalController != null) {
            terminalController.restartTerminalIfWorkingDirectoryChanged(terminalContainer, carpeta);
        }

        // Cargar workspace si existe
        if (carpeta != null) {
            WorkspaceModel workspace = workspaceService.loadWorkspace(carpeta);
            configModel.setActiveWorkspace(workspace);
        } else {
            configModel.setActiveWorkspace(null);
        }

        if (projectExplorerController != null) projectExplorerController.setRootDirectory(carpeta);
        refreshTodoPanel();
        refreshAiWorkspace(carpeta);
        gitPanelController.setProject(carpeta);
        try {
            if (carpeta != null) {
                fileOptionsController.setDefaultOpenDirectory(carpeta);
                fileOptionsController.setDefaultSaveDirectory(carpeta);
                configModel.setConfigProperty(LAST_OPEN_PROJECT_DIR_PROPERTY, carpeta.getAbsolutePath());
                configModel.setConfigProperty(LAST_OPEN_FILE_DIR_PROPERTY, carpeta.getAbsolutePath());
                configRepository.save(userConfigFile, configModel.toProperties());
                    rememberRecentProject(carpeta);
                    persistSessionState();
                }
            } catch (Exception ex) {
                AppLogger.error("MainController", "Error en setProyectoActual", ex);
            }
    }

    /**
     * Cierra las pestanas de archivos que pertenecian al proyecto anterior y no
     * forman parte del nuevo. Los archivos externos abiertos manualmente se
     * conservan, ya que no viven dentro del directorio del proyecto anterior.
     */
    private void closeTabsFromPreviousProject(File previousProject, File newProject) {
        closeTabsFromPreviousProject(tabPane, previousProject, newProject);
        closeTabsFromPreviousProject(secondaryTabPane, previousProject, newProject);
    }

    private void closeTabsFromPreviousProject(TabPane pane, File previousProject, File newProject) {
        if (pane == null) return;

        List<Tab> toClose = new ArrayList<>();
        for (Tab tab : new ArrayList<>(pane.getTabs())) {
            File file = tabFileMap.get(tab);
            if (file != null && isInside(file, previousProject) && !isInside(file, newProject)) {
                toClose.add(tab);
            }
        }

        for (Tab tab : toClose) {
            pane.getTabs().remove(tab);
            tabFileMap.remove(tab);
        }
    }

    private static boolean isInside(File file, File directory) {
        if (file == null || directory == null) return false;
        try {
            Path filePath = file.getAbsoluteFile().toPath().normalize();
            Path directoryPath = directory.getAbsoluteFile().toPath().normalize();
            return filePath.startsWith(directoryPath);
        } catch (Exception ex) {
            String filePath = file.getAbsolutePath().replace('\\', '/').toLowerCase(java.util.Locale.ROOT);
            String directoryPath = directory.getAbsolutePath().replace('\\', '/').toLowerCase(java.util.Locale.ROOT);
            return filePath.equals(directoryPath) || filePath.startsWith(directoryPath + "/");
        }
    }

    /**
     * El agente trabaja sobre el proyecto abierto, nunca sobre el directorio desde el que
     * se lanzo el IDE. Cambiar de proyecto reinicia ademas la conversacion, para que el
     * modelo no conserve contexto de otro directorio.
     */
    private void refreshAiWorkspace(File projectDir) {
        if (aiChatController == null || aiService == null) return;
        Path workspace = projectDir != null ? projectDir.toPath() : null;
        if (workspace == null && aiSettings.workingDirectory() != null) {
            workspace = aiSettings.workingDirectory();
        }
        aiChatController.useWorkspace(workspace);
    }

    /**
     * Escanea el proyecto actual en busca de comentarios TODO/FIXME y actualiza
     * el panel de tareas. La búsqueda se hace en segundo plano para no
     * bloquear el hilo de JavaFX.
     */
    private void refreshTodoPanel() {
        if (todoViewController == null) return;
        File project = currentProjectDir;
        CompletableFuture.runAsync(() -> {
            List<TodoScanService.TodoItem> items = project != null
                    ? todoScanService.scanProject(project)
                    : java.util.List.of();
            Platform.runLater(() -> {
                if (todoViewController != null) {
                    todoViewController.setItems(items);
                }
            });
        });
    }

    /** Abre el archivo de un TODO en la línea indicada al hacer doble clic. */
    private void openTodoItem(File file, int line) {
        if (file == null) return;
        try {
            boolean alreadyOpen = findTabForFile(file) != null;
            if (!alreadyOpen) {
                openFileInEditorTab(file, false);
            }
            CodeArea area = fxUtils.getCurrentCodeArea(tabPane);
            if (area != null) {
                try {
                    int targetOffset = area.position(Math.max(0, line - 1), 0).toOffset();
                    area.moveTo(targetOffset);
                    area.requestFollowCaret();
                    area.requestFocus();
                } catch (Exception ignored) {
                }
            }
        } catch (IOException ex) {
            AppLogger.error("MainController", "Error en openTodoItem", ex);
        }
    }

    public boolean isSupportedRomFile(File file) {
        return buildController.isSupportedRomFile(file);
    }

    public void runRomFromProjectExplorer(File romFile) {
        buildController.runRomFile(romFile, consoleOutputArea, getStage());
    }

    public void openFileFromExplorer(File file) {
        openFileFromExplorer(file, false);
    }

    public void openFileFromExplorer(File file, boolean preview) {
        if (file == null || !file.isFile()) {
            UserActionMonitor.errorOccurred("FILE_OPEN", "Intento de abrir archivo inválido o nulo");
            return;
        }
        rememberRecentFile(file);
        if (file.getParentFile() != null) {
            fileOptionsController.setDefaultOpenDirectory(file.getParentFile());
            fileOptionsController.setDefaultSaveDirectory(file.getParentFile());
        }
        if (TileEditorController.isTileFile(file)) {
            Tab existing = findTileTabForFile(file);
            if (existing != null) {
                tabPane.getSelectionModel().select(existing);
                return;
            }
            openTileEditorTab(file);
            return;
        }
        if (TilemapPersistenceService.isTilemapFile(file)) {
            Tab existing = findTilemapTabForFile(file);
            if (existing != null) {
                tabPane.getSelectionModel().select(existing);
                return;
            }
            openTilemapEditorTab(file);
            return;
        }
        if (ZxScreenPersistenceService.isZxScreenFile(file)) {
            Tab existing = findZxScreenTabForFile(file);
            if (existing != null) {
                tabPane.getSelectionModel().select(existing);
                return;
            }
            openZxScreenEditorTab(file, null);
            return;
        }
        for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
            if (file.equals(entry.getValue())) {
                UserActionMonitor.fileOpenedFromSearch(file.getName());
                if (!preview && fxUtils.isTabPreview(entry.getKey())) {
                    fxUtils.setTabPreview(entry.getKey(), false);
                }
                tabPane.getSelectionModel().select(entry.getKey());
                applyDiagnosticsForTab(entry.getKey());
                return;
            }
        }

        if (preview) {
            for (Tab candidate : new ArrayList<>(tabPane.getTabs())) {
                if (fxUtils.isTabPreview(candidate)) closeTabFromContextMenu(candidate);
            }
        }

        OpenChoice openChoice = shouldAskOpenMode(file) ? askHowToOpenFile(file) : OpenChoice.EDITOR_TEXT;
        if (openChoice == OpenChoice.CANCEL) return;
        if (openChoice == OpenChoice.SYSTEM_DEFAULT) {
            openFileWithSystem(file);
            return;
        }

        try {
            openFileInEditorTab(file, openChoice == OpenChoice.EDITOR_FORCE_TEXT, preview);
        } catch (IOException e) {
            if (openChoice != OpenChoice.EDITOR_FORCE_TEXT && shouldOfferForceTextOpen(e)) {
                OpenChoice retryChoice = askHowToOpenFile(file);
                if (retryChoice == OpenChoice.SYSTEM_DEFAULT) {
                    openFileWithSystem(file);
                    return;
                }
                if (retryChoice == OpenChoice.EDITOR_FORCE_TEXT) {
                    try {
                        openFileInEditorTab(file, true, preview);
                        return;
                    } catch (IOException retryError) {
                        showOpenFileError(file, retryError);
                        return;
                    }
                }
                return;
            }
            showOpenFileError(file, e);
        }
    }

    public void openFileInSecondaryTab(File file) {
        if (file == null || !file.isFile()) return;
        if (editorSplitPane == null) {
            onSplitEditor(null);
        }
        if (secondaryTabPane == null) return;

        for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
            if (file.equals(entry.getValue()) && secondaryTabPane.getTabs().contains(entry.getKey())) {
                secondaryTabPane.getSelectionModel().select(entry.getKey());
                return;
            }
        }

        try {
            String content = editorModel != null ? editorModel.getFileContent(file) : null;
            if (content == null) {
                editorModel.openFile(file);
                content = editorModel.getFileContent(file);
            }
            boolean isMarkdown = file.getName().toLowerCase(Locale.ROOT).endsWith(".md");
            Tab tab = isMarkdown 
                ? fxUtils.addMarkdownTab(file.getName(), content, syntaxHighlighter, secondaryTabPane)
                : fxUtils.addTab(file.getName(), content, syntaxHighlighter, secondaryTabPane);
            
            tabFileMap.put(tab, file.getAbsoluteFile());
            secondaryTabPane.getSelectionModel().select(tab);
            applyBasicDialectToTab(tab, file);
            persistSessionState();

            // Antes de cerrar con la X integrada, si la pestaña está sucia y el
            // archivo cambió externamente, pregunta (Recargar/Conservar/Cancelar)
            // en vez de descartar el buffer o sobrescribir la versión de disco.
            tab.setOnCloseRequest(e -> {
                if (!confirmCloseEditorTab(tab)) {
                    e.consume();
                }
            });
        } catch (Exception ex) {
            AppLogger.error("MainController", "Error en openFileInSecondaryTab", ex);
        }
    }

    private void openFileInEditorTab(File file, boolean forceSingleByteText) throws IOException {
        openFileInEditorTab(file, forceSingleByteText, false);
    }

    private void openFileInEditorTab(File file, boolean forceSingleByteText, boolean preview) throws IOException {
        if (TileEditorController.isTileFile(file)) {
            openTileEditorTab(file);
            return;
        }

        if (TilemapPersistenceService.isTilemapFile(file)) {
            openTilemapEditorTab(file);
            return;
        }

        if (ZxScreenPersistenceService.isZxScreenFile(file)) {
            openZxScreenEditorTab(file, null);
            return;
        }

        if (forceSingleByteText) {
            editorModel.openFileAsSingleByteText(file);
        } else {
            editorModel.openFile(file);
        }

        String content = editorModel.getFileContent(file);
        Tab tab = fxUtils.isMarkdownFileName(file.getName())
            ? fxUtils.addMarkdownTab(file.getName(), content, syntaxHighlighter, tabPane, preview)
            : fxUtils.addTab(file.getName(), content, syntaxHighlighter, tabPane, preview);
        tabFileMap.put(tab, file);
        applyBasicDialectToTab(tab, file);
        applyDiagnosticsForTab(tab);
        persistSessionState();

        // Antes de cerrar con la X integrada, si la pestaña está sucia y el
        // archivo cambió externamente, pregunta (Recargar/Conservar/Cancelar)
        // en vez de descartar o sobrescribir en silencio.
        tab.setOnCloseRequest(e -> {
            if (!confirmCloseEditorTab(tab)) {
                e.consume();
            }
        });

        // Limpieza cuando el usuario cierra el tab con la X integrada
        tab.setOnClosed(e -> {
            tabFileMap.remove(tab);
            editorModel.closeFile(file);
            UserActionMonitor.fileClosed(file.getName());
            persistSessionState();
        });
    }

    private boolean shouldAskOpenMode(File file) {
        String ext = getExtension(file.getName());
        return ext != null && NON_TEXT_EXTENSIONS.contains(ext.toLowerCase(Locale.ROOT));
    }

    private boolean shouldOfferForceTextOpen(IOException e) {
        if (e == null || e.getMessage() == null) return false;
        String message = e.getMessage().toLowerCase(Locale.ROOT);
        return message.contains("binario") || message.contains("decodificar") || message.contains("malformed");
    }

    private OpenChoice askHowToOpenFile(File file) {
        ButtonType openAsTextButton = new ButtonType(msg("main.openMode.text", "Abrir como texto"));
        ButtonType openWithSystemButton = new ButtonType(msg("main.openMode.system", "Abrir con aplicación del sistema"));
        ButtonType cancelButton = ButtonType.CANCEL;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(msg("main.openMode.title", "Abrir archivo"));
        alert.setHeaderText(msgFmt("main.openMode.header", "Selecciona cómo abrir: {0}", file.getName()));
        alert.setContentText(msg("main.openMode.content", "Este archivo puede no ser de texto. ¿Cómo quieres abrirlo?"));
        alert.getButtonTypes().setAll(openAsTextButton, openWithSystemButton, cancelButton);

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == openAsTextButton) {
            return OpenChoice.EDITOR_FORCE_TEXT;
        }
        if (result.isPresent() && result.get() == openWithSystemButton) {
            return OpenChoice.SYSTEM_DEFAULT;
        }
        return OpenChoice.CANCEL;
    }

    private void openFileWithSystem(File file) {
        try {
            if (!Desktop.isDesktopSupported()) {
                throw new IOException("Desktop no soportado en este sistema.");
            }
            Desktop.getDesktop().open(file);
        } catch (IOException ex) {
            showOpenFileError(file, ex);
        }
    }

    private void showOpenFileError(File file, Exception e) {
        String message = e != null && e.getMessage() != null ? e.getMessage() : msg("main.openError.unknown", "Error desconocido al abrir el archivo.");
        UserActionMonitor.errorOccurred("FILE_OPEN_EXPLORER", message);
        if (e != null) AppLogger.error("MainController", "Error en showOpenFileError", e);

        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(msg("main.openError.title", "Error al abrir archivo"));
        alert.setHeaderText(file != null ? file.getName() : msg("main.openError.noFile", "Archivo no disponible"));
        alert.setContentText(message);
        alert.showAndWait();
    }

    private String getExtension(String fileName) {
        if (fileName == null) return null;
        int idx = fileName.lastIndexOf('.');
        if (idx < 0 || idx == fileName.length() - 1) return null;
        return fileName.substring(idx + 1);
    }

    private enum OpenChoice {
        EDITOR_TEXT,
        EDITOR_FORCE_TEXT,
        SYSTEM_DEFAULT,
        CANCEL
    }

    /**
     * Cierra pestañas abiertas que apuntan a un archivo borrado o a archivos dentro
     * de una carpeta borrada.
     * @param deletedTarget Archivo/carpeta eliminado.
     * @param targetWasDirectory true si el elemento eliminado era una carpeta.
     */
    public void closeTabsForDeletedTarget(File deletedTarget, boolean targetWasDirectory) {
        if (deletedTarget == null || tabPane == null) return;

        Path targetPath;
        try {
            targetPath = deletedTarget.toPath().toAbsolutePath().normalize();
        } catch (Exception ex) {
            return;
        }

        List<Tab> tabsToClose = new ArrayList<>();

        for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
            File mappedFile = entry.getValue();
            if (mappedFile == null) continue;

            try {
                Path filePath = mappedFile.toPath().toAbsolutePath().normalize();
                boolean shouldClose = targetWasDirectory ? filePath.startsWith(targetPath) : filePath.equals(targetPath);
                if (shouldClose) tabsToClose.add(entry.getKey());
            } catch (Exception ignored) {
            }
        }

        for (Tab tab : tabsToClose) {
            File mappedFile = tabFileMap.remove(tab);
            if (mappedFile != null && editorModel != null) {
                editorModel.closeFile(mappedFile);
                compileDiagnosticsByFile.remove(mappedFile.getAbsoluteFile());
            }
            tabPane.getTabs().remove(tab);
        }
        persistSessionState();
    }

    public void onProjectExplorerTargetRenamed(File previousTarget, File renamedTarget, boolean targetWasDirectory) {
        if (previousTarget == null || renamedTarget == null || tabPane == null) return;

        Path previousPath;
        Path renamedPath;
        try {
            previousPath = previousTarget.toPath().toAbsolutePath().normalize();
            renamedPath = renamedTarget.toPath().toAbsolutePath().normalize();
        } catch (Exception ex) {
            return;
        }

        List<Map.Entry<Tab, File>> entries = new ArrayList<>(tabFileMap.entrySet());
        for (Map.Entry<Tab, File> entry : entries) {
            Tab tab = entry.getKey();
            File mappedFile = entry.getValue();
            if (tab == null || mappedFile == null) continue;

            Path mappedPath;
            try {
                mappedPath = mappedFile.toPath().toAbsolutePath().normalize();
            } catch (Exception ex) {
                continue;
            }

            final File updatedFile;
            if (targetWasDirectory) {
                if (!mappedPath.startsWith(previousPath)) continue;
                Path relative = previousPath.relativize(mappedPath);
                updatedFile = renamedPath.resolve(relative).toFile();
            } else {
                if (!mappedPath.equals(previousPath)) continue;
                updatedFile = renamedPath.toFile();
            }

            tabFileMap.put(tab, updatedFile);
            TilemapEditorController tilemap = getTilemapEditorController(tab);
            if (tilemap != null) {
                tilemap.updateCurrentFile(updatedFile);
                refreshTilemapTabTitle(tab);
            }
            ZxScreenEditorController zxScreen = getZxScreenEditorController(tab);
            if (zxScreen != null) {
                zxScreen.updateCurrentFile(updatedFile);
                refreshZxScreenTabTitle(tab);
            }
            if (editorModel != null) {
                editorModel.renameOpenFile(mappedFile, updatedFile);
            }
            updateTabTitleAfterRename(tab, updatedFile.getName());

            File oldDiagnosticsKey = mappedFile.getAbsoluteFile();
            if (compileDiagnosticsByFile.containsKey(oldDiagnosticsKey)) {
                CompileLineDiagnostics diagnostics = compileDiagnosticsByFile.remove(oldDiagnosticsKey);
                compileDiagnosticsByFile.put(updatedFile.getAbsoluteFile(), diagnostics);
            }
        }

        if (renamedTarget.isFile()) {
            removeRecentEntry(RECENT_FILES_PROPERTY, previousTarget, false);
            updateRecentEntries(RECENT_FILES_PROPERTY, renamedTarget, false);
        }

        persistSessionState();
    }

    private void updateTabTitleAfterRename(Tab tab, String newFileName) {
        if (tab == null || newFileName == null || newFileName.isBlank()) return;

        String currentTitle = tab.getText();
        boolean dirty = currentTitle != null && currentTitle.startsWith("*");
        tab.setText((dirty ? "*" : "") + newFileName);
    }

    private void openHomeTab() {
        if (tabPane == null) return;
        try {
            fxUtils.addHomeTab(buildHomeView(), tabPane, getHomeTabTitle(), HOME_TAB_ID);
        } catch (Throwable ignored) {
            fxUtils.addNewTab(null, "", tabFileMap, syntaxHighlighter, tabPane, newFileCounter);
        }
    }

    private File resolveStoredSessionProject() {
        String raw = configModel.getConfigProperty(LAST_SESSION_PROJECT_PROPERTY, "");
        if (raw == null || raw.isBlank()) return null;
        File candidate = new File(raw).getAbsoluteFile();
        return candidate.exists() && candidate.isDirectory() ? candidate : null;
    }

    private List<File> loadSessionOpenFiles() {
        String raw = configModel.getConfigProperty(LAST_SESSION_OPEN_FILES_PROPERTY, "");
        if (raw == null || raw.isBlank()) return Collections.emptyList();

        List<File> files = new ArrayList<>();
        String[] lines = raw.split("\\R");
        for (String line : lines) {
            if (line == null || line.isBlank()) continue;
            File file = new File(line.trim()).getAbsoluteFile();
            if (!file.exists() || !file.isFile()) continue;
            if (!containsFile(files, file)) {
                files.add(file);
            }
        }
        return files;
    }

    private void restoreSessionState() {
        // Leer el estado persistido ANTES de tocar el proyecto o las pestañas:
        // setProyectoActual()/abrir ficheros llaman a persistSessionState(), que
        // de lo contrario sobrescribiría estos valores y rompería la restauración.
        File sessionProject = resolveStoredSessionProject();
        List<File> filesToRestore = loadSessionOpenFiles();
        String activeFilePath = configModel.getConfigProperty(LAST_SESSION_ACTIVE_FILE_PROPERTY, "");

        try {
            if (sessionProject != null) {
                setProyectoActual(sessionProject);
                maybeApplyDetectedProfileForOpenedProject(sessionProject);
            }

            for (File file : filesToRestore) {
                if (file == null || !file.isFile()) continue;
                try {
                    openFileInEditorTab(file, false);
                } catch (IOException ex) {
                    AppLogger.error("MainController", "Error en restoreSessionState", ex);
                }
            }

            if (activeFilePath != null && !activeFilePath.isBlank()) {
                File activeFile = new File(activeFilePath).getAbsoluteFile();
                for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
                    if (sameFile(entry.getValue(), activeFile)) {
                        tabPane.getSelectionModel().select(entry.getKey());
                        break;
                    }
                }
            }
        } catch (Exception ex) {
            AppLogger.error("MainController", "Error en restoreSessionState", ex);
        }

        // La pantalla de inicio solo se abre si no se ha restaurado ni proyecto
        // ni archivos y la preferencia del usuario está activada.
        boolean restoredSomething = sessionProject != null || !filesToRestore.isEmpty();
        if (tabPane.getTabs().isEmpty() && !restoredSomething && configModel.isShowHomeOnStartup()) {
            openHomeTab();
        }
        persistSessionState();

        promptAutosaveRecovery();

        // Después de la recuperación para no encadenar dos diálogos a la vez:
        // la consulta va en segundo plano y solo avisa si hay versión nueva.
        updateController.checkOnStartup();
    }

    /**
     * Programa el volcado periódico de las pestañas modificadas a la carpeta
     * de autosave. Se ejecuta en FX thread para leer los CodeArea y escribe
     * los snapshot en un hilo de fondo.
     */
    private void scheduleAutosave() {
        autosaveScheduler.scheduleWithFixedDelay(() -> {
            try {
                Platform.runLater(this::autosaveDirtyTabs);
            } catch (Throwable ignored) {
            }
        }, AUTOSAVE_INTERVAL_SECONDS, AUTOSAVE_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    private void autosaveDirtyTabs() {
        if (tabPane == null) return;
        expandAllFoldsInTabs();
        List<Map.Entry<File, String>> dirty = new ArrayList<>();
        for (Tab tab : tabPane.getTabs()) {
            File file = tabFileMap.get(tab);
            if (file == null || !file.isFile()) continue;
            CodeArea area = fxUtils.getCodeArea(tab);
            if (area == null) continue;
            String text = area.getText();
            if (text == null) continue;
            // Mismo fallback de codificaciones que al abrir: leerlo como UTF-8
            // fallaba con los fuentes windows-1252 y nunca se hacia su copia.
            String disk = ExternalFileChangeService.readCurrentContent(file);
            if (!text.equals(disk)) {
                dirty.add(new java.util.AbstractMap.SimpleEntry<>(file, text));
            }
        }
        if (dirty.isEmpty()) return;
        CompletableFuture.runAsync(() -> {
            for (Map.Entry<File, String> entry : dirty) {
                AutoSaveService.saveSnapshot(entry.getKey(), entry.getValue());
            }
        });
    }

    /**
     * Expande todos los plegados activos de todas las pestañas de código antes de
     * que cualquier flujo externo lea el buffer (guardar, autosave, formato,
     * compilar, renombrar...), evitando persistir la forma plegada.
     */
    private void expandAllFoldsInTabs() {
        if (tabPane == null) return;
        for (Tab tab : tabPane.getTabs()) {
            CodeArea area = fxUtils.getCodeArea(tab);
            FoldingCodeArea.expandAllFolds(area);
        }
    }

    /**
     * Si hay snapshots de autosave pendientes de una sesión anterior, pregunta
     * al usuario si quiere recuperarlos o descartarlos.
     */
    private void promptAutosaveRecovery() {
        if (tabPane == null) return;
        List<AutoSaveService.RecoverableFile> recoverable = AutoSaveService.listRecoverable();
        if (recoverable.isEmpty()) return;

        String title   = msg("autosave.recovery.title", "Recuperación de archivos");
        String header  = msgFmt("autosave.recovery.header",
                "Se han recuperado {0} archivos con cambios sin guardar de una sesión anterior.",
                recoverable.size());
        String restoreBtn   = msg("autosave.recovery.restore", "Recuperar");
        String discardBtn   = msg("autosave.recovery.discard", "Descartar");

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(header);
        StringBuilder content = new StringBuilder();
        for (AutoSaveService.RecoverableFile r : recoverable) {
            content.append("• ").append(r.getOriginalFile().getName()).append('\n');
        }
        alert.setContentText(content.toString().trim());
        alert.initOwner(tabPane.getScene() != null ? tabPane.getScene().getWindow() : null);

        ButtonType restoreType = new ButtonType(restoreBtn);
        ButtonType discardType = new ButtonType(discardBtn);
        alert.getButtonTypes().setAll(restoreType, discardType);

        if (alert.showAndWait().orElse(discardType) == restoreType) {
            for (AutoSaveService.RecoverableFile r : recoverable) {
                restoreAutosavedFile(r);
            }
        }
        AutoSaveService.clearAll();
    }

    private void restoreAutosavedFile(AutoSaveService.RecoverableFile recoverable) {
        File original = recoverable.getOriginalFile();
        String snapshot = AutoSaveService.loadSnapshotContent(recoverable.getSnapshotFile());
        if (snapshot.isEmpty() && original == null) return;

        Tab tab = findTabForFile(original);
        if (tab == null && original != null && original.exists() && original.isFile()) {
            try {
                openFileInEditorTab(original, false);
            } catch (IOException ex) {
                AppLogger.error("MainController", "Error en restoreAutosavedFile", ex);
            }
            tab = findTabForFile(original);
        }
        if (tab == null) return;
        CodeArea area = fxUtils.getCodeArea(tab);
        if (area != null) {
            area.replaceText(snapshot);
        }
    }

    private Tab findTabForFile(File file) {
        if (file == null || tabFileMap.isEmpty()) return null;
        for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
            if (sameFile(entry.getValue(), file)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private void persistSessionState() {
        try {
            if (currentProjectDir != null && currentProjectDir.exists() && currentProjectDir.isDirectory()) {
                configModel.setConfigProperty(LAST_SESSION_PROJECT_PROPERTY, currentProjectDir.getAbsolutePath());
            } else {
                configModel.setConfigProperty(LAST_SESSION_PROJECT_PROPERTY, "");
            }

            List<File> openFiles = new ArrayList<>();
            if (tabPane != null) {
                for (Tab tab : tabPane.getTabs()) {
                    File mapped = tabFileMap.get(tab);
                    if (mapped == null || !mapped.exists() || !mapped.isFile()) continue;
                    if (!containsFile(openFiles, mapped)) {
                        openFiles.add(mapped.getAbsoluteFile());
                    }
                }
            }
            configModel.setConfigProperty(LAST_SESSION_OPEN_FILES_PROPERTY, joinRecentEntries(openFiles));

            String activeFilePath = "";
            if (tabPane != null) {
                Tab selectedTab = tabPane.getSelectionModel().getSelectedItem();
                File selectedFile = selectedTab != null ? tabFileMap.get(selectedTab) : null;
                if (selectedFile != null && selectedFile.exists() && selectedFile.isFile()) {
                    activeFilePath = selectedFile.getAbsolutePath();
                }
            }
            configModel.setConfigProperty(LAST_SESSION_ACTIVE_FILE_PROPERTY, activeFilePath);
            configRepository.save(userConfigFile, configModel.toProperties());
        } catch (Exception ex) {
            AppLogger.error("MainController", "Error en persistSessionState", ex);
        }
    }

    /** Recibe la salida y el código de salida de cada compilación lanzada desde el IDE. */
    private final CompilationListener compilationListener = new CompilationListener() {
        @Override
        public void onOutputLine(File buildSubject, String line) {
            onCompilerOutputLine(buildSubject, line);
        }

        @Override
        public void onFinished(File buildSubject, int exitCode) {
            if (exitCode == 0) return;
            Platform.runLater(() -> {
                lastCompilationHasErrors = true;
                updateCompileStatusUI();
            });
        }
    };

    private void onCompilerOutputLine(File sourceFile, String outputLine) {
        if (outputLine == null || outputLine.isBlank()) return;

        CompilationDiagnosticParserService.DiagnosticLocation location =
            compilationDiagnosticParserService.parseCompilerDiagnosticLocation(sourceFile, outputLine, this::resolveConsoleFileReference);
        if (location == null || location.getLine() <= 0) return;
        Optional<Problem> problem = problemsService.parse(sourceFile, outputLine, this::resolveConsoleFileReference);

        Platform.runLater(() -> {
            problem.ifPresent(found -> {
                problemsService.add(found);
                if (problemsPanel != null) problemsPanel.refresh();
            });
            File key = toFileKey(location.getFile());
            CompileLineDiagnostics diagnostics = compileDiagnosticsByFile.computeIfAbsent(key, k -> new CompileLineDiagnostics());
            diagnostics.addMessage(location.getLine(), problem.map(Problem::message).orElse(outputLine.trim()));
            if (location.isWarning()) {
                diagnostics.warnings.add(location.getLine());
                lastCompilationHasWarnings = true;
            } else {
                diagnostics.errors.add(location.getLine());
                lastCompilationHasErrors = true;
            }

            updateCompileStatusUI();

            for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
                File mapped = entry.getValue();
                if (mapped == null) continue;
                if (toFileKey(mapped).equals(key)) {
                    applyDiagnosticsForTab(entry.getKey());
                }
            }
        });
    }

    /**
     * Diagnóstico al guardar (item 14): tras guardar un archivo de código con GCC
     * configurado, ejecuta {@code gcc -fsyntax-only} sobre ese único archivo en
     * background y subraya los errores/warnings en la pestaña, sin abrir la consola.
     */
    private void runSaveTimeSyntaxCheck(File file) {
        if (file == null || configModel == null || !configModel.isSyntaxCheckOnSave()) return;
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".c") && !name.endsWith(".h")) return;

        String selectedCompiler = configModel.getConfigProperty("compilador_seleccionado", "");
        if (!gccSyntaxCheckService.isApplicable(selectedCompiler)) return;
        if (buildController != null && buildController.isCompilationRunning()) return;

        Thread worker = new Thread(() -> {
            List<String> command = gccSyntaxCheckService.buildSyntaxCheckCommand(
                configModel.getConfigProperty("gcc_bin", ""),
                configModel.getConfigProperty("gcc_opt_level", "none"),
                configModel.getConfigProperty("gcc_defines", ""),
                configModel.getConfigProperty("gcc_includes", ""),
                configModel.getConfigProperty("gcc_extra_args", ""),
                file
            );
            gccSyntaxCheckService.run(command, file.getParentFile(), line -> onSyntaxCheckOutputLine(file, line));
        }, "gcc-syntax-check");
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * Procesa una línea del parse de sintaxis al guardar: la inserta en
     * {@code compileDiagnosticsByFile} y subraya la pestaña correspondiente,
     * sin alterar el estado de compilación ni la consola.
     */
    private void onSyntaxCheckOutputLine(File sourceFile, String outputLine) {
        if (outputLine == null || outputLine.isBlank()) return;

        CompilationDiagnosticParserService.DiagnosticLocation location =
            compilationDiagnosticParserService.parseCompilerDiagnosticLocation(sourceFile, outputLine, this::resolveConsoleFileReference);
        if (location == null || location.getLine() <= 0) return;
        String message = problemsService.parse(sourceFile, outputLine, this::resolveConsoleFileReference)
            .map(Problem::message).orElse(outputLine.trim());

        Platform.runLater(() -> {
            File key = toFileKey(location.getFile());
            CompileLineDiagnostics diagnostics = compileDiagnosticsByFile.computeIfAbsent(key, k -> new CompileLineDiagnostics());
            diagnostics.addMessage(location.getLine(), message);
            if (location.isWarning()) {
                diagnostics.warnings.add(location.getLine());
            } else {
                diagnostics.errors.add(location.getLine());
            }

            for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
                File mapped = entry.getValue();
                if (mapped == null) continue;
                if (toFileKey(mapped).equals(key)) {
                    applyDiagnosticsForTab(entry.getKey());
                }
            }
        });
    }

    private void clearCompileDiagnostics() {
        compileDiagnosticsByFile.clear();
        problemsService.clear();
        if (problemsPanel != null) problemsPanel.refresh();
        for (Tab tab : tabPane.getTabs()) {
            clearDiagnosticsForTab(tab);
        }
    }

    /** Reaplica el gutter de todos los editores tras cambiar su visibilidad. */
    private void reapplyLineNumberGutters() {
        reapplyLineNumberGutters(tabPane);
        reapplyLineNumberGutters(secondaryTabPane);
    }

    /** Reaplica la visibilidad del minimapa a todos los paneles de editor. */
    private void applyMinimapVisibility() {
        fxUtils.applyMinimapVisibility(tabPane);
        fxUtils.applyMinimapVisibility(secondaryTabPane);
    }

    private void installTabContextMenus() {
        FXUtils.TabContextActions actions = tabContextActions();
        java.util.function.Supplier<FXUtils.TabContextLabels> labels = this::tabContextLabels;
        fxUtils.installTabContextMenu(tabPane, actions, labels);
        fxUtils.installTabContextMenu(secondaryTabPane, actions, labels);
    }

    private FXUtils.TabContextActions tabContextActions() {
        return new FXUtils.TabContextActions() {
            @Override
            public void close(Tab tab) {
                closeTabFromContextMenu(tab);
            }

            @Override
            public void closeOthers(Tab tab) {
                TabPane pane = paneForTab(tab);
                if (pane == null) return;
                for (Tab other : new ArrayList<>(pane.getTabs())) {
                    if (other != tab) closeTabFromContextMenu(other);
                }
            }

            @Override
            public void closeRight(Tab tab) {
                TabPane pane = paneForTab(tab);
                if (pane == null) return;
                int index = pane.getTabs().indexOf(tab);
                if (index < 0) return;
                for (Tab other : new ArrayList<>(pane.getTabs()).subList(index + 1, pane.getTabs().size())) {
                    closeTabFromContextMenu(other);
                }
            }

            @Override
            public void copyPath(Tab tab) {
                File file = tab != null ? tabFileMap.get(tab) : null;
                if (file == null) return;
                ClipboardContent content = new ClipboardContent();
                content.putString(file.getAbsolutePath());
                Clipboard.getSystemClipboard().setContent(content);
            }

            @Override
            public void reveal(Tab tab) {
                File file = tab != null ? tabFileMap.get(tab) : null;
                if (file != null && projectExplorerController != null) {
                    projectExplorerController.revealFile(file);
                }
            }
        };
    }

    private FXUtils.TabContextLabels tabContextLabels() {
        return new FXUtils.TabContextLabels(
            msg("tab.context.close", "Cerrar"),
            msg("tab.context.closeOthers", "Cerrar otras"),
            msg("tab.context.closeRight", "Cerrar a la derecha"),
            msg("tab.context.copyPath", "Copiar ruta"),
            msg("tab.context.reveal", "Revelar en el explorador"));
    }

    private TabPane paneForTab(Tab tab) {
        if (tab == null) return null;
        if (tabPane != null && tabPane.getTabs().contains(tab)) return tabPane;
        if (secondaryTabPane != null && secondaryTabPane.getTabs().contains(tab)) return secondaryTabPane;
        return null;
    }

    private boolean closeTabFromContextMenu(Tab tab) {
        TabPane pane = paneForTab(tab);
        if (pane == null || !tab.isClosable()) return false;
        if (isTilemapEditorTab(tab) && !confirmCloseTilemapTab(tab)) return false;
        if (isZxScreenEditorTab(tab) && !confirmCloseZxScreenTab(tab)) return false;
        if (!confirmCloseEditorTab(tab)) return false;

        File closing = tabFileMap.get(tab);
        pane.getTabs().remove(tab);
        if (closing != null) {
            tabFileMap.remove(tab);
            editorModel.closeFile(closing);
            AutoSaveService.clearSnapshot(closing);
        }
        persistSessionState();
        return true;
    }

    private void reapplyLineNumberGutters(TabPane pane) {
        if (pane == null) return;
        for (Tab tab : new ArrayList<>(pane.getTabs())) {
            applyDiagnosticsForTab(tab);
        }
    }

    private void clearDiagnosticsForTab(Tab tab) {
        CodeArea codeArea = getCodeAreaFromTab(tab);
        if (codeArea == null) return;

        compilationDiagnosticsUiHelper.clear(codeArea, configModel.isShowLineNumbers());
    }

    private void applyDiagnosticsForTab(Tab tab) {
        CodeArea codeArea = getCodeAreaFromTab(tab);
        if (codeArea == null) return;

        clearDiagnosticsForTab(tab);

        boolean showLineNumbers = configModel.isShowLineNumbers();
        File mappedFile = tabFileMap.get(tab);
        if (mappedFile == null) return;

        CompileLineDiagnostics diagnostics = compileDiagnosticsByFile.get(toFileKey(mappedFile));
        if (diagnostics == null) {
            compilationDiagnosticsUiHelper.apply(codeArea, java.util.Collections.emptySet(),
                java.util.Collections.emptySet(), showLineNumbers);
            return;
        }

        Set<Integer> errorLines = diagnostics.errors;
        Set<Integer> warningLines = diagnostics.warnings;

        compilationDiagnosticsUiHelper.apply(codeArea, errorLines, warningLines,
            diagnostics.messagesByLine(), showLineNumbers);
    }

    /**
     * Muestra en la barra de estado la sangria, la codificacion y el final de
     * linea con los que se guardara el fichero de la pestana activa.
     */
    private void updateFileFormatStatus() {
        if (lblFileFormat == null || tabPane == null) return;
        Tab tab = tabPane.getSelectionModel().getSelectedItem();
        boolean editor = tab != null && getCodeAreaFromTab(tab) != null;
        lblFileFormat.setVisible(editor);
        lblFileFormat.setManaged(editor);
        if (!editor) return;
        File file = tabFileMap.get(tab);
        FileFormat format = file != null ? editorModel.getFormat(file) : FileFormat.DEFAULT;
        lblFileFormat.setText(msgFmt("status.fileFormat", "Espacios: {0}  \u00b7  {1}  \u00b7  {2}",
            IndentationService.TAB_SIZE, format.charsetLabel(), format.lineEndings().label()));
        if (lblFileFormat.getTooltip() == null) {
            lblFileFormat.setTooltip(new Tooltip());
            lblFileFormat.setCursor(javafx.scene.Cursor.HAND);
            lblFileFormat.setOnMouseClicked(event -> showFileFormatMenu());
        }
        lblFileFormat.getTooltip().setText(msg("status.fileFormat.tooltip",
            "Sangr\u00eda, codificaci\u00f3n y fin de l\u00ednea con los que se guardar\u00e1 el fichero"));
    }

    // ------------------------------------------------------------ formato del fichero

    /** Menu de la barra de estado para cambiar el fin de linea o la codificacion al guardar. */
    private void showFileFormatMenu() {
        Tab tab = tabPane != null ? tabPane.getSelectionModel().getSelectedItem() : null;
        File file = tab != null ? tabFileMap.get(tab) : null;
        if (file == null || lblFileFormat == null) return;
        FileFormat current = editorModel.getFormat(file);

        ContextMenu menu = new ContextMenu();
        MenuItem lineEndingsTitle = new MenuItem(msg("status.fileFormat.lineEndings", "Fin de l\u00ednea"));
        lineEndingsTitle.setDisable(true);
        menu.getItems().add(lineEndingsTitle);
        ToggleGroup lineEndingsGroup = new ToggleGroup();
        for (LineEndings lineEndings : List.of(LineEndings.LF, LineEndings.CRLF)) {
            RadioMenuItem item = new RadioMenuItem(lineEndings.label());
            item.setToggleGroup(lineEndingsGroup);
            item.setSelected(current.lineEndings() == lineEndings);
            item.setOnAction(e -> changeFileFormat(tab, file, new FileFormat(current.charset(), lineEndings)));
            menu.getItems().add(item);
        }
        menu.getItems().add(new SeparatorMenuItem());
        MenuItem encodingTitle = new MenuItem(msg("status.fileFormat.encoding", "Codificaci\u00f3n al guardar"));
        encodingTitle.setDisable(true);
        menu.getItems().add(encodingTitle);
        ToggleGroup encodingGroup = new ToggleGroup();
        for (java.nio.charset.Charset charset : List.of(StandardCharsets.UTF_8,
                java.nio.charset.Charset.forName("windows-1252"), StandardCharsets.ISO_8859_1)) {
            RadioMenuItem item = new RadioMenuItem(charset.name());
            item.setToggleGroup(encodingGroup);
            item.setSelected(current.charset().equals(charset));
            item.setOnAction(e -> changeFileFormat(tab, file, new FileFormat(charset, current.lineEndings())));
            menu.getItems().add(item);
        }
        menu.show(lblFileFormat, javafx.geometry.Side.TOP, 0, 0);
    }

    private void changeFileFormat(Tab tab, File file, FileFormat format) {
        if (format.equals(editorModel.getFormat(file))) return;
        editorModel.setFormat(file, format);
        fxUtils.markFormatChanged(tab);
    }

    // ------------------------------------------------------------ navegacion y edicion

    /** Posicion del cursor en un fichero, para ir atras y adelante. */
    private record EditorLocation(File file, int offset) {
    }

    /** Salto minimo, en lineas, que se guarda en el historial de navegacion. */
    private static final int NAVIGATION_JUMP_LINES = 10;
    private final NavigationHistory<EditorLocation> navigationHistory = new NavigationHistory<>();
    private boolean navigating;

    private EditorLocation locationOf(Tab tab) {
        File file = tab != null ? tabFileMap.get(tab) : null;
        CodeArea area = tab != null ? getCodeAreaFromTab(tab) : null;
        if (file == null || area == null) return null;
        return new EditorLocation(file.getAbsoluteFile(), area.getCaretPosition());
    }

    private void recordNavigation(EditorLocation location) {
        if (location != null) navigationHistory.record(location);
    }

    /** Guarda en el historial la posicion de antes de cada salto largo del cursor. */
    private void attachNavigationTracking(Tab tab) {
        CodeArea area = getCodeAreaFromTab(tab);
        if (area == null || Boolean.TRUE.equals(area.getProperties().get("samaruc.navigationTracking"))) return;
        area.getProperties().put("samaruc.navigationTracking", Boolean.TRUE);
        area.currentParagraphProperty().addListener((obs, oldLine, newLine) -> {
            if (navigating || oldLine == null || newLine == null) return;
            if (Math.abs(newLine - oldLine) < NAVIGATION_JUMP_LINES) return;
            File file = tabFileMap.get(tab);
            if (file == null || oldLine >= area.getParagraphs().size()) return;
            recordNavigation(new EditorLocation(file.getAbsoluteFile(), area.getAbsolutePosition(oldLine, 0)));
        });
    }

    // ------------------------------------------------------------ marcadores entre sesiones

    private BookmarkStore bookmarkStore;
    private javafx.animation.PauseTransition bookmarkSaveDelay;

    private BookmarkStore bookmarkStore() {
        if (bookmarkStore == null) bookmarkStore = BookmarkStore.load(BookmarkStore.DEFAULT_FILE);
        return bookmarkStore;
    }

    /** Pone los marcadores guardados del fichero de la pestana y guarda los cambios. */
    private void attachBookmarkPersistence(Tab tab) {
        CodeArea area = getCodeAreaFromTab(tab);
        File file = tabFileMap.get(tab);
        if (area == null || Boolean.TRUE.equals(area.getProperties().get("samaruc.bookmarkPersistence"))) return;
        area.getProperties().put("samaruc.bookmarkPersistence", Boolean.TRUE);
        if (file != null) EditorBookmarks.restore(area, bookmarkStore().linesFor(file));
        EditorBookmarks.setOnChange(area, () -> {
            // El fichero se mira al cambiar: la pestana pudo guardarse con otro nombre.
            File current = tabFileMap.get(tab);
            if (current == null) return;
            bookmarkStore().put(current, EditorBookmarks.of(area).map(b -> b.lines()).orElse(java.util.Set.of()));
            scheduleBookmarkSave();
        });
    }

    /** Escribe los marcadores un poco despues del ultimo cambio, fuera del hilo de JavaFX. */
    private void scheduleBookmarkSave() {
        if (bookmarkSaveDelay == null) {
            bookmarkSaveDelay = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1));
            bookmarkSaveDelay.setOnFinished(e -> {
                BookmarkStore store = bookmarkStore();
                java.util.concurrent.CompletableFuture.runAsync(store::save);
            });
        }
        bookmarkSaveDelay.playFromStart();
    }

    private void saveBookmarksNow() {
        if (bookmarkStore == null) return;
        if (bookmarkSaveDelay != null) bookmarkSaveDelay.stop();
        bookmarkStore.save();
    }

    /**
     * Historial de navegacion y marcadores guardados en las pestanas de un panel
     * de editor que no es el principal (la vista dividida).
     */
    private void trackEditorTabs(TabPane pane) {
        pane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (!navigating) recordNavigation(locationOf(oldTab));
        });
        pane.getTabs().addListener((javafx.collections.ListChangeListener<Tab>) change -> {
            while (change.next()) {
                if (!change.wasAdded()) continue;
                List<Tab> added = new ArrayList<>(change.getAddedSubList());
                Platform.runLater(() -> added.forEach(tab -> {
                    attachNavigationTracking(tab);
                    attachBookmarkPersistence(tab);
                }));
            }
        });
    }

    /** Pestana del editor con el foco (en cualquiera de los dos paneles) o la activa del principal. */
    private Tab focusedEditorTab() {
        CodeArea focused = focusedCodeArea();
        for (TabPane pane : new TabPane[] {tabPane, secondaryTabPane}) {
            if (pane == null) continue;
            Tab selected = pane.getSelectionModel().getSelectedItem();
            if (selected != null && focused != null && getCodeAreaFromTab(selected) == focused) return selected;
        }
        return fxUtils.getSelectedTab(tabPane);
    }

    @FXML
    private void onNavigateBack(ActionEvent event) {
        EditorLocation current = locationOf(focusedEditorTab());
        navigationHistory.back(current).ifPresent(this::goToLocation);
    }

    @FXML
    private void onNavigateForward(ActionEvent event) {
        EditorLocation current = locationOf(focusedEditorTab());
        navigationHistory.forward(current).ifPresent(this::goToLocation);
    }

    private void goToLocation(EditorLocation location) {
        if (location.file() == null || !location.file().isFile()) return;
        // Si el fichero ya esta abierto (en el panel con el foco o en el otro), se vuelve a esa pestana.
        Tab existing = openTabFor(location.file());
        if (existing != null) {
            navigating = true;
            try {
                TabPane pane = paneForTab(existing);
                if (pane != null) pane.getSelectionModel().select(existing);
                CodeArea area = getCodeAreaFromTab(existing);
                if (area != null) {
                    area.moveTo(Math.min(location.offset(), area.getLength()));
                    area.requestFollowCaret();
                    area.requestFocus();
                }
            } finally {
                navigating = false;
            }
            return;
        }
        navigating = true;
        openFileFromExplorer(location.file());
        Platform.runLater(() -> {
            try {
                CodeArea area = fxUtils.getCurrentCodeArea(tabPane);
                if (area != null) {
                    area.moveTo(Math.min(location.offset(), area.getLength()));
                    area.requestFollowCaret();
                    area.requestFocus();
                }
            } finally {
                navigating = false;
            }
        });
    }

    private Tab openTabFor(File file) {
        Tab focusedTab = focusedEditorTab();
        TabPane preferred = paneForTab(focusedTab);
        Tab fallback = null;
        for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
            if (entry.getValue() == null || !sameFile(entry.getValue(), file)) continue;
            TabPane pane = paneForTab(entry.getKey());
            if (pane == null) continue;
            if (pane == preferred) return entry.getKey();
            if (fallback == null) fallback = entry.getKey();
        }
        return fallback;
    }

    /** Editor con el foco (tambien en la vista dividida) o, si no, el de la pestana activa. */
    private CodeArea focusedCodeArea() {
        javafx.scene.Node focused = tabPane != null && tabPane.getScene() != null
            ? tabPane.getScene().getFocusOwner() : null;
        if (focused instanceof CodeArea area) return area;
        return fxUtils.getCurrentCodeArea(tabPane);
    }

    /** Lista las funciones, etiquetas, macros... del archivo para saltar a una (Ctrl+F12). */
    @FXML
    private void onGoToSymbol(ActionEvent event) {
        CodeArea area = focusedCodeArea();
        Stage stage = getStage();
        if (area == null || stage == null) return;
        List<StructureViewService.StructureSymbol> symbols = new StructureViewService().getStructure(area.getText());
        Tab tab = focusedEditorTab();
        List<CommandPalette.Entry> entries = new ArrayList<>();
        for (StructureViewService.StructureSymbol symbol : symbols) {
            if (symbol.getLine() <= 0) continue;
            String hint = symbol.getType() + " \u00b7 L" + symbol.getLine();
            entries.add(new CommandPalette.Entry(symbol.getSignature(), hint, () -> {
                recordNavigation(locationOf(tab));
                int paragraph = Math.min(symbol.getLine() - 1, area.getParagraphs().size() - 1);
                area.moveTo(paragraph, 0);
                area.showParagraphAtCenter(paragraph);
                area.requestFocus();
            }));
        }
        CommandPalette.show(stage, activePaletteStylesheets(),
            msg("palette.symbol.prompt", "Ir a símbolo..."), entries);
    }

    @FXML
    private void onGoToBracket(ActionEvent event) {
        CodeArea area = focusedCodeArea();
        if (area == null) return;
        BracketMatchService.jumpTarget(area.getText(), area.getCaretPosition()).ifPresent(target -> {
            area.moveTo(target);
            area.requestFollowCaret();
        });
    }

    @FXML
    private void onJumpNextWord(ActionEvent event) {
        WordOccurrenceJump.jump(focusedCodeArea(), false);
    }

    @FXML
    private void onJumpPreviousWord(ActionEvent event) {
        WordOccurrenceJump.jump(focusedCodeArea(), true);
    }

    @FXML
    private void onSelectNextOccurrence(ActionEvent event) {
        MultiSelection.of(focusedCodeArea()).ifPresent(MultiSelection::selectNextOccurrence);
    }

    @FXML
    private void onSelectAllOccurrences(ActionEvent event) {
        MultiSelection.of(focusedCodeArea()).ifPresent(MultiSelection::selectAllOccurrences);
    }

    @FXML
    private void onToggleComment(ActionEvent event) {
        TabPane pane = paneForTab(focusedEditorTab());
        editOptionsController.toggleLineComments(pane != null ? pane : tabPane);
    }

    @FXML
    private void onExpandSelection(ActionEvent event) {
        EditorTextActions.expandSelection(focusedCodeArea());
    }

    @FXML
    private void onShrinkSelection(ActionEvent event) {
        EditorTextActions.shrinkSelection(focusedCodeArea());
    }

    @FXML
    private void onUpperCase(ActionEvent event) {
        EditorTextActions.upperCase(focusedCodeArea());
    }

    @FXML
    private void onLowerCase(ActionEvent event) {
        EditorTextActions.lowerCase(focusedCodeArea());
    }

    @FXML
    private void onSortLines(ActionEvent event) {
        EditorTextActions.sortLines(focusedCodeArea(), false);
    }

    @FXML
    private void onSortLinesDescending(ActionEvent event) {
        EditorTextActions.sortLines(focusedCodeArea(), true);
    }

    @FXML
    private void onJoinLines(ActionEvent event) {
        EditorTextActions.joinLines(focusedCodeArea());
    }

    @FXML
    private void onTrimTrailingWhitespace(ActionEvent event) {
        EditorTextActions.cleanUpForSave(focusedCodeArea(), true, false);
    }

    @FXML
    private void onToggleBookmark(ActionEvent event) {
        EditorBookmarks.toggleAtCaret(focusedCodeArea());
    }

    @FXML
    private void onNextBookmark(ActionEvent event) {
        EditorBookmarks.goToNext(focusedCodeArea(), false);
    }

    @FXML
    private void onPreviousBookmark(ActionEvent event) {
        EditorBookmarks.goToNext(focusedCodeArea(), true);
    }

    private CodeArea getCodeAreaFromTab(Tab tab) {
        return fxUtils.getCodeArea(tab);
    }

    private File toFileKey(File file) {
        return file == null ? null : file.getAbsoluteFile();
    }

    @FXML
    public void onOpenConfig(ActionEvent event) {
        if (event != null) event.consume();
        if (isRefreshingLanguage) return;

        configDialogCoordinator.open(
            getStage(),
            configModel,
            currentProjectDir,
            configRepository,
            pluginApplicationService,
            themeService,
            bundle,
            () -> {
                String langCode = configModel.getConfigProperty("idioma", "es");
                Locale newLocale = java.util.Locale.forLanguageTag(langCode);
                
                // Cargar el bundle usando LanguageService para soportar idiomas externos
                File i18nDir = new File(System.getProperty("user.home"), ".samaruc-editor/i18n");
                LanguageService langService = new LanguageService(i18nDir);
                bundle = langService.getBundleForCode(langCode);
                buildController.setBundle(bundle);
                
                AppLogger.setBundle(bundle);
                Platform.runLater(() -> {
                    fxUtils.refreshLanguage(getUIElements(), bundle);
                    applyBundleToUI();
                });
            },
            () -> {
                String activeId = themeService.resolveActiveThemeId(configModel);
                applyEditorThemeToOpenTabs(activeId);
                applyWordWrap();
                if (tabPane != null && tabPane.getScene() != null) {
                    applyApplicationAppearance(tabPane.getScene(), themeToShellAppearance(activeId));
                }
            },
            MainController.this::initAiFromSettings,
            UserActionMonitor::configDialogOpened,
            UserActionMonitor::configDialogClosed,
            e -> {
                UserActionMonitor.errorOccurred("CONFIG_OPEN", e.getMessage());
                System.err.println("[ERROR] No se pudo abrir la configuración:");
                AppLogger.error("MainController", "Error en onOpenConfig", e);
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle(bundle.getString("alert.config.open.title"));
                alert.setHeaderText(bundle.getString("alert.config.open.header"));
                alert.setContentText(e.getMessage());
                alert.showAndWait();
            }
        );
    }

    /**
     * Metodo para generar un nuevo tab de editor
     */
    @FXML
    public void onNewTab(ActionEvent event) {
        // Asegurarse de que hay un proyecto abierto antes de crear un nuevo archivo
        if (this.currentProjectDir == null) {
            UserActionMonitor.errorOccurred("TAB_NEW", "Sin proyecto abierto");
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle(bundle.getString("alert.project.notOpen.title"));
            alert.setHeaderText(null);
            alert.setContentText(bundle.getString("alert.project.notOpen.content"));
            alert.showAndWait();
            return;
        }

        NewFileChoice choice = askNewFileChoice();
        if (choice == null) return;

        String baseName = "nuevo" + newFileCounter;
        switch (choice) {
            case TEXT -> fxUtils.addNewTabNamed(null, "", baseName + ".txt", tabFileMap, syntaxHighlighter, tabPane);
            case C -> fxUtils.addNewTabNamed(null, "", baseName + ".c", tabFileMap, syntaxHighlighter, tabPane);
            case HEADER -> fxUtils.addNewTabNamed(null, "", baseName + ".h", tabFileMap, syntaxHighlighter, tabPane);
            case ASM -> fxUtils.addNewTabNamed(null, "", baseName + ".asm", tabFileMap, syntaxHighlighter, tabPane);
            case BASIC -> {
                fxUtils.addNewTabNamed(null, "", baseName + ".bas", tabFileMap, syntaxHighlighter, tabPane);
                applyBasicDialectToTab(fxUtils.getSelectedTab(tabPane), new File(baseName + ".bas"));
            }
            case MARKDOWN -> fxUtils.addNewTabNamed(null, "", baseName + ".md", tabFileMap, syntaxHighlighter, tabPane);
            case JSON -> fxUtils.addNewTabNamed(null, "", baseName + ".json", tabFileMap, syntaxHighlighter, tabPane);
            case SPRITE -> openTileEditorTab(null, baseName + ".tile");
            case TILEMAP -> openTilemapEditorTab(null, baseName + ".tilemap");
            case ZXSCREEN -> openZxScreenEditorTab(null, baseName + ".zxscreen");
        }
        newFileCounter++;
    }

    private enum NewFileChoice {
        TEXT, C, HEADER, ASM, BASIC, MARKDOWN, JSON, SPRITE, TILEMAP, ZXSCREEN
    }

    /**
     * Pregunta qué tipo de archivo crear mediante un desplegable. Se usa un
     * {@code ComboBox} (en vez de una fila de botones) para que la lista pueda
     * crecer cómodamente con más tipos.
     *
     * @return la opción elegida, o {@code null} si se cancela.
     */
    private NewFileChoice askNewFileChoice() {
        ComboBox<NewFileChoice> combo = new ComboBox<>();
        combo.getItems().setAll(NewFileChoice.values());
        combo.getSelectionModel().selectFirst();
        combo.setPrefWidth(320);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(NewFileChoice item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : newFileChoiceLabel(item));
            }
        });
        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(NewFileChoice item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : newFileChoiceLabel(item));
            }
        });

        Dialog<NewFileChoice> dialog = new Dialog<>();
        Stage owner = getStage();
        if (owner != null) dialog.initOwner(owner);
        dialog.setTitle(msg("dialog.newFile.title", "Nuevo archivo"));
        dialog.setHeaderText(msg("dialog.newFile.header", "¿Qué tipo de archivo quieres crear?"));
        ButtonType createType = new ButtonType(msg("dialog.newFile.confirm", "Crear archivo"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType(msg("dialog.template.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(createType, cancelType);
        dialog.getDialogPane().setContent(combo);
        dialog.setResultConverter(button -> button == createType ? combo.getValue() : null);
        return dialog.showAndWait().orElse(null);
    }

    private String newFileChoiceLabel(NewFileChoice choice) {
        return switch (choice) {
            case TEXT -> msg("dialog.newFile.text", "Archivo de texto (.txt)");
            case C -> msg("dialog.newFile.c", "Archivo C (.c)");
            case HEADER -> msg("dialog.newFile.headerC", "Cabecera C (.h)");
            case ASM -> msg("dialog.newFile.asm", "Ensamblador (.asm)");
            case BASIC -> msg("dialog.newFile.bas", "BASIC (.bas)");
            case MARKDOWN -> msg("dialog.newFile.md", "Markdown (.md)");
            case JSON -> msg("dialog.newFile.json", "JSON (.json)");
            case SPRITE -> msg("dialog.newFile.sprite", "Sprite (.tile)");
            case TILEMAP -> msg("dialog.newFile.tilemap", "Tilemap (.tilemap)");
            case ZXSCREEN -> msg("dialog.newFile.zxscreen", "Pantalla ZX (.zxscreen)");
        };
    }

    /**
     * Aplica el dialecto BASIC resuelto a una pestaña .bas recién creada/abierta:
     * lo fija como propiedad de la pestaña y recalcula el resaltado inicial.
     */
    private void applyBasicDialectToTab(Tab tab, File file) {
        if (tab == null || file == null || !BasicDialectResolver.isBasicFile(file)) return;
        BasicDialect dialect = basicDialectResolver.resolve(file, currentProjectDir);
        tab.getProperties().put(FXUtils.TAB_PROP_BASIC_DIALECT, dialect);
        CodeArea codeArea = fxUtils.getCodeArea(tab);
        if (codeArea != null) {
            try {
                codeArea.setStyleSpans(0, syntaxHighlighter.computeHighlighting(
                        codeArea.getText(), file.getName(), dialect));
            } catch (Exception ex) {
                AppLogger.error("MainController", "Error en applyBasicDialectToTab", ex);
            }
        }
    }

    /** Herramientas > Dialecto BASIC...: muestra y permite fijar el dialecto del .bas activo. */
    @FXML
    private void onChangeBasicDialect(ActionEvent event) {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        File file = tab != null ? tabFileMap.get(tab) : null;
        if (file == null || !BasicDialectResolver.isBasicFile(file)) {
            Alert info = new Alert(Alert.AlertType.INFORMATION);
            info.setTitle(msg("menu.tools.basicDialect", "Dialecto BASIC..."));
            info.setHeaderText(msg("basic.dialect.noSource.header", "No hay un archivo BASIC activo"));
            info.setContentText(msg("basic.dialect.noSource", "Abre un archivo .bas y vuelve a intentarlo."));
            info.showAndWait();
            return;
        }
        BasicDialect current = basicDialectResolver.resolve(file, currentProjectDir);
        Optional<BasicDialect> chosen = askBasicDialectChoice(current);
        if (chosen.isEmpty()) return;
        persistBasicDialectChoice(file, chosen.get());
        applyBasicDialectToTab(tab, file);
    }

    private Optional<BasicDialect> askBasicDialectChoice(BasicDialect current) {
        ComboBox<BasicDialect> combo = new ComboBox<>();
        BasicDialect[] options = {
            BasicDialect.ATARI, BasicDialect.ZX, BasicDialect.CPC,
            BasicDialect.C64, BasicDialect.MSX, BasicDialect.GENERIC
        };
        combo.getItems().setAll(options);
        combo.getSelectionModel().select(current != null ? current : BasicDialect.GENERIC);
        combo.setPrefWidth(300);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(BasicDialect item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : basicDialectLabel(item));
            }
        });
        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(BasicDialect item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : basicDialectLabel(item));
            }
        });

        Dialog<BasicDialect> dialog = new Dialog<>();
        Stage owner = getStage();
        if (owner != null) dialog.initOwner(owner);
        dialog.setTitle(msg("menu.tools.basicDialect", "Dialecto BASIC..."));
        dialog.setHeaderText(msg("basic.dialect.header", "¿Qué dialecto BASIC es este archivo?"));
        ButtonType setType = new ButtonType(msg("basic.dialect.confirm", "Establecer"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType(msg("dialog.template.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(setType, cancelType);
        dialog.getDialogPane().setContent(combo);
        dialog.setResultConverter(button -> button == setType ? combo.getValue() : null);
        return dialog.showAndWait();
    }

    private String basicDialectLabel(BasicDialect dialect) {
        return msg("basic.dialect." + dialect.name().toLowerCase(Locale.ROOT), dialect.getDefaultLabel());
    }

    private void persistBasicDialectChoice(File file, BasicDialect dialect) {
        if (currentProjectDir == null || dialect == null || !dialect.isConcrete()) return;
        try {
            new BasicDialectStore(currentProjectDir.toPath()).setDialect(
                    BasicDialectStore.relativePathOf(currentProjectDir.toPath(), file.toPath()), dialect);
        } catch (java.io.IOException ex) {
            System.err.println("No se pudo guardar el dialecto BASIC del proyecto: " + ex.getMessage());
        }
    }

    @FXML
    private void onNuevoArchivoDesdePlantilla(ActionEvent event) {
        if (this.currentProjectDir == null) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle(bundle.getString("alert.project.notOpen.title"));
            alert.setHeaderText(null);
            alert.setContentText(bundle.getString("alert.project.notOpen.content"));
            alert.showAndWait();
            return;
        }

        List<FileTemplateService.FileTemplate> templates = fileTemplateService.getTemplates(this::msgFromBundle);
        if (templates.isEmpty()) return;

        Dialog<FileTemplateService.FileTemplate> dialog = new Dialog<>();
        dialog.setTitle(bundle.getString("dialog.template.title"));
        dialog.setHeaderText(bundle.getString("dialog.template.header"));

        ButtonType createType = new ButtonType(bundle.getString("dialog.template.confirm"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType(bundle.getString("dialog.template.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(createType, cancelType);

        ListView<FileTemplateService.FileTemplate> listView = new ListView<>();
        listView.getItems().setAll(templates);
        listView.setPrefSize(500, 240);
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(FileTemplateService.FileTemplate item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.name() + "  (" + item.fileName() + ")" + System.lineSeparator() + item.description());
                }
            }
        });
        listView.getSelectionModel().select(0);

        dialog.getDialogPane().setContent(listView);
        dialog.setResultConverter(button -> button == createType ? listView.getSelectionModel().getSelectedItem() : null);

        Optional<FileTemplateService.FileTemplate> result = dialog.showAndWait();
        result.ifPresent(template -> createFileFromTemplate(template));
    }

    private void createFileFromTemplate(FileTemplateService.FileTemplate template) {
        try {
            Path target = fileTemplateService.createTemplateFile(template, currentProjectDir.toPath());
            File created = target.toFile();
            openFileFromExplorer(created);
        } catch (IOException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(bundle.getString("alert.template.error.title"));
            alert.setHeaderText(null);
            alert.setContentText(bundle.getString("alert.template.error.content").replace("{0}", ex.getMessage()));
            alert.showAndWait();
        }
    }

    @FXML
    private void onExit(ActionEvent event) { 
        shutdown();
        UserActionMonitor.tabClosed("Aplicación cerrada por el usuario");
        Platform.exit(); 
    }

    /**
     * Comprueba, antes de cerrar la aplicación, si alguna pestaña de editor
     * (tanto del panel principal como del panel secundario) tiene un archivo en
     * disco modificado externamente con un buffer sucio en el editor. Si es así,
     * pregunta con el diálogo de 3 botones (Recargar desde disco / Conservar mi
     * versión del editor / Cancelar) en lugar de descartar o sobrescribir en
     * silencio.
     *
     * @return {@code false} si el usuario decidió cancelar el cierre de alguna
     *     pestaña; {@code true} si todas las pestañas tienen el conflicto
     *     resuelto (recargado o conservado) o no presentan conflicto y se puede
     *     continuar con el apagado.
     */
    public boolean confirmAllEditorTabsBeforeApplicationExit() {
        if (tabPane != null) {
            for (Tab tab : new ArrayList<>(tabPane.getTabs())) {
                if (!confirmCloseEditorTab(tab)) {
                    return false;
                }
            }
        }
        if (secondaryTabPane != null) {
            for (Tab tab : new ArrayList<>(secondaryTabPane.getTabs())) {
                if (!confirmCloseEditorTab(tab)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Pestañas de cualquier panel con cambios sin guardar (título marcado con «*»). */
    private boolean hasUnsavedEditorTabs() {
        List<Tab> tabs = new ArrayList<>();
        if (tabPane != null) tabs.addAll(tabPane.getTabs());
        if (secondaryTabPane != null) tabs.addAll(secondaryTabPane.getTabs());
        for (Tab tab : tabs) {
            String title = tab.getText();
            if (title != null && (title.startsWith("*") || title.endsWith("*"))) {
                return true;
            }
        }
        return false;
    }

    public void shutdown() {
        persistSessionState();
        saveBookmarksNow();
        try {
            if (externalFileWatcherTimer != null) {
                externalFileWatcherTimer.stop();
                externalFileWatcherTimer = null;
            }
        } catch (Exception ignored) {
        }
        try {
            buildController.stopActiveCompilation();
        } catch (Exception ignored) {
        }
        try {
            if (debugController != null) debugController.shutdown();
        } catch (Exception ignored) {
        }
        try {
            terminalController.stopTerminal();
        } catch (Exception ignored) {
        }
        try {
            if (aiService != null) {
                aiService.close();
                aiService = null;
            }
        } catch (Exception ignored) {
        }
    }

    @FXML
    private void onClearConsole(ActionEvent event) {
        if (consoleOutputArea != null) {
            consoleOutputArea.clear();
            AppLogger.logMonitor("CONSOLA", bundle.getString("log.monitor.console.cleared"));
        }
    }

    @FXML
    private void onClearMonitor(ActionEvent event) {
        if (debuggerOutputArea != null) {
            debuggerOutputArea.clear();
            AppLogger.logConsole("MONITOR", bundle.getString("log.monitor.monitor.cleared"));
        }
    }

    @FXML
    private void onTerminalClear(ActionEvent event) {
        terminalController.clearTerminal();
    }

    @FXML
    private void onTerminalRestart(ActionEvent event) {
        terminalController.restartTerminal(terminalContainer);
    }

    @FXML
    private void onCopyConsole(ActionEvent event) {
        if (consoleOutputArea == null) {
            return;
        }

        ClipboardContent content = new ClipboardContent();
        content.putString(consoleOutputArea.getText() != null ? consoleOutputArea.getText() : "");
        Clipboard.getSystemClipboard().setContent(content);
    }

    @FXML
    private void onConsoleGoTop(ActionEvent event) {
        moveConsoleCaret(0);
    }

    @FXML
    private void onConsoleGoBottom(ActionEvent event) {
        if (consoleOutputArea == null) return;
        moveConsoleCaret(consoleOutputArea.getLength());
    }

    private void moveConsoleCaret(int offset) {
        if (consoleOutputArea == null) return;
        int safeOffset = Math.max(0, Math.min(offset, consoleOutputArea.getLength()));
        consoleOutputArea.moveTo(safeOffset);
        consoleOutputArea.requestFollowCaret();
    }

    @FXML
    private void onOpenFile(ActionEvent event) {
        File opened = fileOptionsController.onOpenFile(event, tabPane, tabFileMap, editorModel, syntaxHighlighter);
        if (opened != null) {
            if (TileEditorController.isTileFile(opened)) {
                rerouteOpenTileAsCodeToTool(opened);
                return;
            }
            if (TilemapPersistenceService.isTilemapFile(opened)) {
                rerouteOpenTilemapAsCodeToTool(opened);
                return;
            }
            if (ZxScreenPersistenceService.isZxScreenFile(opened)) {
                rerouteOpenZxScreenAsCodeToTool(opened);
                return;
            }
            rememberRecentFile(opened);
            persistSessionState();
        }
    }

    /**
     * Cuando un .tile se abrió como pestaña de código (p. ej. vía "Abrir..." de
     * Ctrl+O), se descarta esa pestaña y se reabre en la herramienta de tiles.
     */
    private void rerouteOpenTileAsCodeToTool(File tileFile) {
        for (Tab tab : new ArrayList<>(tabPane.getTabs())) {
            if (tileFile.equals(tabFileMap.get(tab))) {
                tabPane.getTabs().remove(tab);
                break;
            }
        }
        openTileEditorTab(tileFile);
        rememberRecentFile(tileFile);
        persistSessionState();
    }

    private void rerouteOpenTilemapAsCodeToTool(File tilemapFile) {
        for (Tab tab : new ArrayList<>(tabPane.getTabs())) {
            if (tilemapFile.equals(tabFileMap.get(tab))) {
                tabPane.getTabs().remove(tab);
                break;
            }
        }
        openTilemapEditorTab(tilemapFile);
        rememberRecentFile(tilemapFile);
        persistSessionState();
    }

    private void rerouteOpenZxScreenAsCodeToTool(File zxScreenFile) {
        for (Tab tab : new ArrayList<>(tabPane.getTabs())) {
            if (zxScreenFile.equals(tabFileMap.get(tab))) {
                tabPane.getTabs().remove(tab);
                break;
            }
        }
        openZxScreenEditorTab(zxScreenFile, null);
        rememberRecentFile(zxScreenFile);
        persistSessionState();
    }

    @FXML
    private void onSaveFile(ActionEvent event) {
        Tab selectedTab = tabPane != null ? tabPane.getSelectionModel().getSelectedItem() : null;
        if (selectedTab != null && isTilemapEditorTab(selectedTab)) {
            TilemapEditorController tilemap = getTilemapEditorController(selectedTab);
            if (tilemap != null && tilemap.saveCurrentProject()) {
                tabFileMap.put(selectedTab, tilemap.getCurrentFile());
                if (projectExplorerController != null) projectExplorerController.refreshTree();
                persistSessionState();
            }
            return;
        }
        if (selectedTab != null && isZxScreenEditorTab(selectedTab)) {
            ZxScreenEditorController zxScreen = getZxScreenEditorController(selectedTab);
            if (zxScreen != null && zxScreen.saveCurrentProject()) {
                tabFileMap.put(selectedTab, zxScreen.getCurrentFile());
                refreshZxScreenTabTitle(selectedTab);
                if (projectExplorerController != null) projectExplorerController.refreshTree();
                persistSessionState();
            }
            return;
        }
        if (selectedTab != null && isTileEditorTab(selectedTab)) {
            TileEditorController tile = getTileEditorController(selectedTab);
            if (tile != null && tile.saveCurrentProject()) {
                if (projectExplorerController != null) {
                    projectExplorerController.refreshTree();
                }
                persistSessionState();
            }
            return;
        }
        if (!resolveExternalChangeBeforeSave(selectedTab)) {
            return;
        }
        boolean saved = fileOptionsController.onSaveFile(event, tabPane, tabFileMap, editorModel);
        if (saved && projectExplorerController != null) {
            projectExplorerController.refreshTree();
        }
        if (saved) {
            File savedFile = tabFileMap.get(selectedTab);
            if (savedFile != null) {
                AutoSaveService.clearSnapshot(savedFile);
                runSaveTimeSyntaxCheck(savedFile);
            }
        }
    }

    /**
     * Antes de guardar, si el archivo se modificó fuera del editor, pregunta al
     * usuario si quiere recargar desde disco o sobrescribir con su versión.
     *
     * @return {@code true} para continuar con el guardado, {@code false} para cancelarlo
     */
    private boolean resolveExternalChangeBeforeSave(Tab tab) {
        if (tab == null) return true;
        File file = tabFileMap.get(tab);
        CodeArea codeArea = fxUtils.getCodeArea(tab);
        String registered = fxUtils.getDiskFingerprint(tab);
        if (file == null || codeArea == null || registered == null) return true;
        if (!ExternalFileChangeService.hasExternalChange(file, registered)) return true;

        Optional<ExternalChangeAction> decision = askExternalChangeAction(file.getName(), true);
        if (decision.isEmpty()) return false;
        switch (decision.get()) {
            case RELOAD -> {
                if (!reloadTabFromDisk(tab, file, codeArea)) return false;
            }
            case OVERWRITE -> { /* se procede: el guardado sobrescribirá el disco */ }
            default -> { return false; }
        }
        return true;
    }

    /**
     * Decide si se puede cerrar la pestaña dada sin sobrescribir silenciosamente
     * un archivo que cambió en disco fuera del editor.
     * <p>
     * Si la pestaña está sucia y el archivo se modificó externamente (p. ej. por
     * opencode), no se cierra directamente: se pregunta al usuario con las mismas
     * opciones que al guardar (Recargar desde disco / Conservar mi versión en el
     * editor / Cancelar). Así se evita perder las ediciones sin guardar o pisar el
     * cambio externo sin confirmación.
     *
     * @param tab pestaña cuyo cierre se solicita
     * @return {@code true} si procede cerrar (sin conflicto, o ya resuelto
     *     recargando o conservando la versión del editor); {@code false} si el
     *     cierre debe cancelarse (el diálogo se cerró o el usuario eligió
     *     «Cancelar»)
     */
    private boolean confirmCloseEditorTab(Tab tab) {
        if (tab == null) return true;
        File file = tabFileMap.get(tab);
        CodeArea codeArea = fxUtils.getCodeArea(tab);
        String registered = fxUtils.getDiskFingerprint(tab);
        if (file == null || codeArea == null || registered == null) {
            return true;
        }
        if (!ExternalFileChangeService.hasExternalChange(file, registered)) {
            return true;
        }

        Optional<ExternalChangeAction> decision = askExternalChangeAction(file.getName(), true);
        if (decision.isEmpty()) return false;
        switch (decision.get()) {
            case RELOAD -> {
                if (!reloadTabFromDisk(tab, file, codeArea)) return false;
            }
            case OVERWRITE -> {
                if (!persistEditorVersionToDisk(tab, file, codeArea)) return false;
            }
            default -> { return false; }
        }
        return true;
    }

    /**
     * Consigna el buffer del editor de la pestaña sobre el archivo en disco,
     * marcando la pestaña como guardada y actualizando la huella registrada.
     * Se usa cuando el usuario elige «Conservar mi versión» ante un cambio externo.
     *
     * @return {@code true} si se escribió al disco correctamente
     */
    private boolean persistEditorVersionToDisk(Tab tab, File file, CodeArea codeArea) {
        try {
            FoldingCodeArea.expandAllFolds(codeArea);
            editorModel.saveFile(file, codeArea.getText());
            LocalHistoryService.recordSnapshot(file, codeArea.getText());
            fxUtils.markTabSaved(tab, fxUtils.getDefaultFileName(tab), codeArea.getText());
            return true;
        } catch (IOException ex) {
            terminalController.appendConsoleOutput(msgFmt("main.external.keepFailed", "No se pudo conservar la versión del editor: {0}", String.valueOf(ex.getMessage())), consoleOutputArea);
            return false;
        }
    }

    @FXML
    private void onSaveAllFiles(ActionEvent event) {
        if (tabPane == null || tabPane.getTabs().isEmpty()) {
            return;
        }

        Tab originalTab = tabPane.getSelectionModel().getSelectedItem();
        boolean savedAny = false;

        try {
            List<Tab> tabsToSave = new ArrayList<>();
            for (Tab tab : tabPane.getTabs()) {
                TilemapEditorController tilemap = getTilemapEditorController(tab);
                if (tilemap != null) {
                    if (tilemap.getCurrentFile() != null) {
                        tabsToSave.add(tab);
                    }
                } else {
                    ZxScreenEditorController zxScreen = getZxScreenEditorController(tab);
                    if (zxScreen != null) {
                        if (zxScreen.getCurrentFile() != null) {
                            tabsToSave.add(tab);
                        }
                    } else {
                        TileEditorController tile = getTileEditorController(tab);
                        if (tile != null) {
                            if (tile.getCurrentFile() != null) {
                                tabsToSave.add(tab);
                            }
                        } else if (tabFileMap.containsKey(tab)) {
                            tabsToSave.add(tab);
                        }
                    }
                }
            }

            for (Tab tab : tabsToSave) {
                tabPane.getSelectionModel().select(tab);
                if (isTilemapEditorTab(tab)) {
                    TilemapEditorController tilemap = getTilemapEditorController(tab);
                    if (tilemap != null && tilemap.saveCurrentProject()) {
                        tabFileMap.put(tab, tilemap.getCurrentFile());
                        savedAny = true;
                    }
                } else if (isZxScreenEditorTab(tab)) {
                    ZxScreenEditorController zxScreen = getZxScreenEditorController(tab);
                    if (zxScreen != null && zxScreen.saveCurrentProject()) {
                        tabFileMap.put(tab, zxScreen.getCurrentFile());
                        savedAny = true;
                    }
                } else if (isTileEditorTab(tab)) {
                    TileEditorController tile = getTileEditorController(tab);
                    if (tile != null && tile.saveCurrentProject()) {
                        savedAny = true;
                    }
                } else {
                    boolean saved = fileOptionsController.onSaveFile(event, tabPane, tabFileMap, editorModel);
                    if (!saved) {
                        break;
                    }
                    File savedFile = tabFileMap.get(tab);
                    if (savedFile != null) {
                        AutoSaveService.clearSnapshot(savedFile);
                    }
                    savedAny = true;
                }
            }
        } finally {
            if (originalTab != null && tabPane.getTabs().contains(originalTab)) {
                tabPane.getSelectionModel().select(originalTab);
            }
        }

        if (savedAny && projectExplorerController != null) {
            projectExplorerController.refreshTree();
            persistSessionState();
        }
    }

    @FXML
    private void onOpenCap32(ActionEvent event) {
        File cap32Exe = EmulatorLauncher.resolveBundledCap32Executable();

        if (cap32Exe == null) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Caprice32");
            alert.setHeaderText(msg("main.cap32.notFound.header", "No se encontró el emulador de CPC"));
            alert.setContentText(msg("main.cap32.notFound.content", "Ruta esperada: libs/emulators/cap32/cap32.exe"));
            alert.showAndWait();
            return;
        }

        try {
            EmulatorLauncher.launchCap32(cap32Exe, null, null, null);
        } catch (Exception ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Caprice32");
            alert.setHeaderText(msg("main.cap32.startFailed", "No se pudo iniciar Caprice32"));
            alert.setContentText(String.valueOf(ex.getMessage()));
            alert.showAndWait();
        }
    }

    @FXML
    private void onSaveAsFile(ActionEvent event) {
        Tab selectedTab = tabPane != null ? tabPane.getSelectionModel().getSelectedItem() : null;
        if (selectedTab != null && isTilemapEditorTab(selectedTab)) {
            TilemapEditorController tilemap = getTilemapEditorController(selectedTab);
            if (tilemap != null && tilemap.saveProjectAs()) {
                tabFileMap.put(selectedTab, tilemap.getCurrentFile());
                refreshTilemapTabTitle(selectedTab);
                if (projectExplorerController != null) projectExplorerController.refreshTree();
                persistSessionState();
            }
            return;
        }
        if (selectedTab != null && isZxScreenEditorTab(selectedTab)) {
            ZxScreenEditorController zxScreen = getZxScreenEditorController(selectedTab);
            if (zxScreen != null && zxScreen.saveProjectAs()) {
                tabFileMap.put(selectedTab, zxScreen.getCurrentFile());
                refreshZxScreenTabTitle(selectedTab);
                if (projectExplorerController != null) projectExplorerController.refreshTree();
                persistSessionState();
            }
            return;
        }
        if (selectedTab != null && isTileEditorTab(selectedTab)) {
            TileEditorController tile = getTileEditorController(selectedTab);
            if (tile != null && tile.saveProjectAs()) {
                if (projectExplorerController != null) {
                    projectExplorerController.refreshTree();
                }
                persistSessionState();
            }
            return;
        }
        boolean saved = fileOptionsController.onSaveAsFile(event, tabPane, tabFileMap, editorModel);
        if (saved && projectExplorerController != null) {
            projectExplorerController.refreshTree();
            persistSessionState();
        }
        if (saved) {
            Tab savedTab = tabPane != null ? tabPane.getSelectionModel().getSelectedItem() : null;
            File savedFile = savedTab != null ? tabFileMap.get(savedTab) : null;
            if (savedFile != null) {
                runSaveTimeSyntaxCheck(savedFile);
            }
        }
    }

    @FXML
    private void onCloseFile(ActionEvent event)  {
        Tab tab = tabPane != null ? tabPane.getSelectionModel().getSelectedItem() : null;
        if (isTilemapEditorTab(tab) && !confirmCloseTilemapTab(tab)) {
            return;
        }
        if (isZxScreenEditorTab(tab) && !confirmCloseZxScreenTab(tab)) {
            return;
        }
        File closing = tab != null ? tabFileMap.get(tab) : null;
        fileOptionsController.onCloseFile(event, tabPane, tabFileMap, editorModel);
        if (closing != null) {
            AutoSaveService.clearSnapshot(closing);
        }
        persistSessionState();
    }

    @FXML
    private void onUndo(ActionEvent event)       { editOptionsController.onUndo(event, tabPane); }

    @FXML
    private void onRedo(ActionEvent event)       { editOptionsController.onRedo(event, tabPane); }

    @FXML
    private void onCut(ActionEvent event)        { editOptionsController.onCut(event, tabPane); }

    @FXML
    private void onCopy(ActionEvent event)       { editOptionsController.onCopy(event, tabPane); }

    @FXML
    private void onPaste(ActionEvent event)      { editOptionsController.onPaste(event, tabPane); }

    @FXML
    private void onSelectAll(ActionEvent event)  { editOptionsController.onSelectAll(event, tabPane); }

    @FXML
    private void onRenameFromProjectExplorer(ActionEvent event) {
        if (projectExplorerController != null) {
            projectExplorerController.renameSelectedTreeItem();
        }
    }

    @FXML
    private void onRenameSymbol(ActionEvent event) {
        CodeArea codeArea = fxUtils.getCurrentCodeArea(tabPane);
        if (codeArea == null) return;
        FoldingCodeArea.expandAllFolds(codeArea);
        String text = codeArea.getText();
        int caret = codeArea.getCaretPosition();
        String symbol = editOptionsController.extractWordAtCaret(text, caret);
        if (symbol == null || symbol.isBlank()) return;

        TextInputDialog dialog = new TextInputDialog(symbol);
        dialog.setTitle(msg("dialog.rename.title", "Renombrar símbolo"));
        dialog.setHeaderText(msgFmt("dialog.rename.header", "Introduce el nuevo nombre de ''{0}'' en todo el proyecto.", symbol));
        dialog.setContentText(msg("dialog.rename.label", "Nuevo nombre:"));
        dialog.initOwner(tabPane.getScene() != null ? tabPane.getScene().getWindow() : null);
        dialog.getDialogPane().getStylesheets().setAll(tabPane.getScene() != null
                ? tabPane.getScene().getStylesheets()
                : List.of());

        Optional<String> newNameOpt = dialog.showAndWait();
        if (newNameOpt.isEmpty()) return;
        String newName = newNameOpt.get().trim();
        if (newName.isEmpty() || newName.equals(symbol)) return;
        if (!newName.matches("[A-Za-z_]\\w*")) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("dialog.rename.title", "Renombrar símbolo"));
            alert.setHeaderText(null);
            alert.setContentText(msg("dialog.rename.invalid", "El nombre debe ser un identificador válido (letras, números o guion bajo)."));
            alert.showAndWait();
            return;
        }
        if (currentProjectDir == null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("dialog.rename.title", "Renombrar símbolo"));
            alert.setHeaderText(null);
            alert.setContentText(msg("alert.project.notOpen.content", "No hay ningún proyecto abierto."));
            alert.showAndWait();
            return;
        }

        File project = currentProjectDir;
        RenameRefactoringService.OccurrencePreview preview =
            renameRefactoringService.previewOccurrences(project, symbol);
        if (preview.getOccurrences() == 0) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("dialog.rename.title", "Renombrar símbolo"));
            alert.setHeaderText(null);
            alert.setContentText(msgFmt("dialog.rename.none", "No se encontraron ocurrencias de ''{0}'' en el proyecto.", symbol));
            alert.showAndWait();
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(msg("dialog.rename.title", "Renombrar símbolo"));
        confirm.setHeaderText(msgFmt("dialog.rename.confirm",
                "Se renombrarán {0} ocurrencias en {1} archivo(s). ¿Deseas continuar?",
                preview.getOccurrences(), preview.getFiles()));
        confirm.setContentText(msgFmt("dialog.rename.summary", "{0} → {1}", symbol, newName));
        confirm.initOwner(tabPane.getScene() != null ? tabPane.getScene().getWindow() : null);
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) return;

        final String oldSymbol = symbol;
        CompletableFuture.runAsync(() -> {
            RenameRefactoringService.RenameResult rename =
                renameRefactoringService.renameSymbolInProject(project, oldSymbol, newName);
            Platform.runLater(() -> {
                if (projectExplorerController != null) {
                    projectExplorerController.refreshTree();
                }
                reloadAffectedTabsAfterRename(project, oldSymbol);
                String summary = msgFmt("dialog.rename.done",
                        "Renombrado: {0} ocurrencias en {1} archivo(s).",
                        rename.getTotalOccurrences(), rename.getFilesModified());
                terminalController.appendConsoleOutput(summary, consoleOutputArea);
            });
        });
    }

    @FXML
    private void onExtractConstant(ActionEvent event) {
        CodeArea codeArea = fxUtils.getCurrentCodeArea(tabPane);
        if (codeArea == null) return;
        FoldingCodeArea.expandAllFolds(codeArea);
        String text = codeArea.getText();
        int lo = codeArea.getSelection().getStart();
        int hi = codeArea.getSelection().getEnd();
        if (lo >= hi) {
            showRefactorInfoAlert("dialog.refactor.extractConstant.title", "Extraer constante",
                "refactor.extract.selectionRequired", "Selecciona una expresión para extraerla como constante.");
            return;
        }

        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle(msg("dialog.refactor.extractConstant.title", "Extraer constante"));
        dialog.setHeaderText(msg("dialog.refactor.extractConstant.header", "Introduce el nombre de la nueva constante."));
        dialog.setContentText(msg("dialog.refactor.extractConstant.label", "Nombre de la constante:"));
        Window owner = tabPane.getScene() != null ? tabPane.getScene().getWindow() : null;
        dialog.initOwner(owner);
        dialog.getDialogPane().getStylesheets().setAll(sceneStylesheets());

        Optional<String> nameOpt = dialog.showAndWait();
        if (nameOpt.isEmpty()) return;
        String name = nameOpt.get().trim();
        if (name.isEmpty()) return;

        ExtractConstantService.Result result = extractConstantService.extract(text, name, lo, hi);
        if (!result.diagnostic().isEmpty()) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("dialog.refactor.extractConstant.title", "Extraer constante"));
            alert.setHeaderText(null);
            alert.setContentText(result.diagnostic());
            alert.initOwner(owner);
            alert.showAndWait();
            return;
        }
        applyRefactorText(codeArea, result.newText(), result.caretPosition());
    }

    @FXML
    private void onExtractFunction(ActionEvent event) {
        CodeArea codeArea = fxUtils.getCurrentCodeArea(tabPane);
        if (codeArea == null) return;
        FoldingCodeArea.expandAllFolds(codeArea);
        String text = codeArea.getText();
        int lo = codeArea.getSelection().getStart();
        int hi = codeArea.getSelection().getEnd();
        if (lo >= hi) {
            showRefactorInfoAlert("dialog.refactor.extractFunction.title", "Extraer función",
                "refactor.extract.selectionRequired", "Selecciona el código a extraer a una función.");
            return;
        }

        Window owner = tabPane.getScene() != null ? tabPane.getScene().getWindow() : null;
        Dialog<ExtractFunctionNames> dialog = new Dialog<>();
        dialog.setTitle(msg("dialog.refactor.extractFunction.title", "Extraer función"));
        dialog.setHeaderText(msg("dialog.refactor.extractFunction.header",
            "Introduce el nombre y los parámetros de la nueva función."));
        ButtonType okType = new ButtonType(msg("dialog.project.new.template.action.accept", "Aceptar"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(okType, ButtonType.CANCEL);

        TextField txtName = new TextField();
        txtName.setPromptText("mi_funcion");
        TextField txtParams = new TextField();
        txtParams.setPromptText(msg("dialog.refactor.extractFunction.paramsPlaceholder", "int x, int y (vacío = void)"));
        VBox vbox = new VBox(8,
            new Label(msg("dialog.refactor.extractFunction.nameLabel", "Nombre:")), txtName,
            new Label(msg("dialog.refactor.extractFunction.paramsLabel", "Parámetros (vacío = void):")), txtParams);
        vbox.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(vbox);
        dialog.getDialogPane().getStylesheets().setAll(sceneStylesheets());
        dialog.initOwner(owner);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(okType);
        okButton.setDisable(true);
        txtName.textProperty().addListener((obs, o, n) -> okButton.setDisable(n == null || n.isBlank()));

        dialog.setResultConverter(bt -> bt == okType
            ? new ExtractFunctionNames(txtName.getText().trim(), txtParams.getText().trim())
            : null);
        Optional<ExtractFunctionNames> picked = dialog.showAndWait();
        if (picked.isEmpty()) return;
        ExtractFunctionNames names = picked.get();

        ExtractFunctionService.Result result =
            extractFunctionService.extract(text, names.name(), names.params(), lo, hi);
        if (!result.diagnostic().isEmpty()) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(msg("dialog.refactor.extractFunction.title", "Extraer función"));
            alert.setHeaderText(null);
            alert.setContentText(result.diagnostic());
            alert.initOwner(owner);
            alert.showAndWait();
            return;
        }
        applyRefactorText(codeArea, result.newText(), result.caretPosition());
    }

    private record ExtractFunctionNames(String name, String params) {}

    private void showRefactorInfoAlert(String titleKey, String titleFallback, String contentKey, String contentFallback) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(msg(titleKey, titleFallback));
        alert.setHeaderText(null);
        alert.setContentText(msg(contentKey, contentFallback));
        alert.initOwner(tabPane.getScene() != null ? tabPane.getScene().getWindow() : null);
        alert.showAndWait();
    }

    private void applyRefactorText(CodeArea codeArea, String newText, int caret) {
        codeArea.replaceText(0, codeArea.getLength(), newText);
        codeArea.moveTo(Math.min(caret, codeArea.getLength()));
        codeArea.requestFollowCaret();
        fxUtils.updateCursorStatus(tabPane);
    }

    @FXML
    private void onFoldBlock(ActionEvent event) {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        CodeArea area = tab != null ? fxUtils.getCodeArea(tab) : null;
        if (!(area instanceof FoldingCodeArea foldingArea)) return;
        String text = area.getText();
        if (text == null || text.isBlank()) return;
        int caretLine = caretLineOf(area);
        CodeFoldingService.FoldRange best = null;
        for (CodeFoldingService.FoldRange r : new CodeFoldingService().detectFoldRanges(text)) {
            if (r.getStartLine() <= caretLine && r.getEndLine() >= caretLine) {
                boolean moreInner = best == null || r.getStartLine() > best.getStartLine()
                        || (r.getStartLine() == best.getStartLine() && r.getEndLine() < best.getEndLine());
                if (moreInner) best = r;
            }
        }
        if (best == null) {
            terminalController.appendConsoleOutput(msg("folding.none.underCaret", "No hay ningún bloque plegable bajo el cursor."), consoleOutputArea);
            return;
        }
        if (foldingArea.foldRange(best.getStartLine(), best.getEndLine(), best.getTitle())) {
            fxUtils.updateCursorStatus(tabPane);
        }
    }

    @FXML
    private void onUnfoldBlock(ActionEvent event) {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        CodeArea area = tab != null ? fxUtils.getCodeArea(tab) : null;
        if (area instanceof FoldingCodeArea foldingArea && foldingArea.unfoldAtCaret()) {
            fxUtils.updateCursorStatus(tabPane);
            return;
        }
        terminalController.appendConsoleOutput(msg("folding.none.folded", "No hay ningún bloque plegado bajo el cursor."), consoleOutputArea);
    }

    @FXML
    private void onInsertSnippet(ActionEvent event) {
        if (snippets.isEmpty()) {
            snippets.addAll(snippetRepository.load());
        }
        Window owner = tabPane.getScene() != null ? tabPane.getScene().getWindow() : null;
        Optional<SnippetService.NamedSnippet> chosen = SnippetEditorDialog.show(owner,
            tabPane.getScene() != null ? tabPane.getScene().getStylesheets() : List.of(),
            bundle, snippets, true);
        chosen.ifPresent(snippet -> insertSnippetIntoActiveEditor(snippet));
        snippetRepository.save(snippets);
    }

    @FXML
    private void onManageSnippets(ActionEvent event) {
        Window owner = tabPane.getScene() != null ? tabPane.getScene().getWindow() : null;
        SnippetEditorDialog.show(owner,
            tabPane.getScene() != null ? tabPane.getScene().getStylesheets() : List.of(),
            bundle, snippets, false);
        snippetRepository.save(snippets);
    }

    private void insertSnippetIntoActiveEditor(SnippetService.NamedSnippet snippet) {
        Tab tab = fxUtils.getSelectedTab(tabPane);
        CodeArea area = tab != null ? fxUtils.getCodeArea(tab) : null;
        if (area == null) return;
        SnippetTabStopNavigator.insert(area, snippetService, snippet.template());
        fxUtils.updateCursorStatus(tabPane);
    }

    private int caretLineOf(CodeArea area) {
        int caret = Math.max(0, Math.min(area.getCaretPosition(), area.getLength()));
        String before = area.getText(0, caret);
        int line = 1;
        int idx = before.indexOf('\n');
        while (idx >= 0) {
            line++;
            idx = before.indexOf('\n', idx + 1);
        }
        return line;
    }

    /** Recarga desde disco las pestañas abiertas que pertenezcan al proyecto renombrado. */
    private void reloadAffectedTabsAfterRename(File project, String oldSymbol) {
        List<Tab> toReload = new ArrayList<>();
        for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
            File file = entry.getValue();
            if (file != null && file.getAbsolutePath().startsWith(project.getAbsolutePath())) {
                toReload.add(entry.getKey());
            }
        }
        for (Tab tab : toReload) {
            try {
                reloadTabFromDisk(tab, tabFileMap.get(tab), fxUtils.getCodeArea(tab));
            } catch (Exception ignored) {
            }
        }
    }

    @FXML
    private void onOpenTileEditor(ActionEvent event) {
        openTileEditorTab(null);
    }

    private void openTileEditorTab(File fileToOpen) {
        openTileEditorTab(fileToOpen, null);
    }

    private void openTileEditorTab(File fileToOpen, String untitledName) {
        String title = untitledName != null
                ? untitledName
                : toolTitle("menu.tools.tileEditor", "Editor de Tiles (Game Boy)");
        Consumer<File> onExported = exportedFile -> {
            if (projectExplorerController != null) {
                projectExplorerController.refreshTree();
            }
            openFileFromExplorer(exportedFile);
            persistSessionState();
        };
        TileEditorController controller = new TileEditorController();
        Node node = controller.createNode(currentProjectDir, bundle, onExported);
        Tab tab = fxUtils.addToolTab(title, node, tabPane);
        tab.getProperties().put(TAB_PROP_TILE_CONTROLLER, controller);
        controller.setStateListener(() -> refreshTileTabTitle(tab));
        tab.setOnClosed(e -> tab.getProperties().remove(TAB_PROP_TILE_CONTROLLER));
        if (fileToOpen != null && controller.openProject(fileToOpen)) {
            rememberRecentFile(fileToOpen);
        }
        persistSessionState();
    }

    private Tab findTileTabForFile(File file) {
        if (file == null || tabPane == null) return null;
        for (Tab tab : tabPane.getTabs()) {
            TileEditorController tile = getTileEditorController(tab);
            File current = tile != null ? tile.getCurrentFile() : null;
            if (current != null && current.equals(file)) {
                return tab;
            }
        }
        return null;
    }

    private boolean isTileEditorTab(Tab tab) {
        return getTileEditorController(tab) != null;
    }

    private TileEditorController getTileEditorController(Tab tab) {
        if (tab == null) return null;
        Object stored = tab.getProperties().get(TAB_PROP_TILE_CONTROLLER);
        return stored instanceof TileEditorController controller ? controller : null;
    }

    /**
     * El título de la pestaña del editor de tiles refleja el archivo que se está
     * editando (con '*' si hay cambios sin guardar), igual que las pestañas de
     * código.
     */
    private void refreshTileTabTitle(Tab tab) {
        TileEditorController controller = getTileEditorController(tab);
        if (controller == null) return;
        String base;
        File current = controller.getCurrentFile();
        if (current != null) {
            base = current.getName();
        } else {
            Object stored = tab.getProperties().get(FXUtils.TAB_PROP_BASE_TITLE);
            base = stored instanceof String s && !s.isBlank()
                    ? s
                    : toolTitle("menu.tools.tileEditor", "Editor de Tiles (Game Boy)");
        }
        tab.setText(controller.hasUnsavedChanges() ? base + "*" : base);
    }

    @FXML
    private void onOpenTilemapEditor(ActionEvent event) {
        openTilemapEditorTab(null, null);
    }

    @FXML
    private void onOpenZxScreenEditor(ActionEvent event) {
        openZxScreenEditorTab(null, null);
    }

    private void openTilemapEditorTab(File fileToOpen) {
        openTilemapEditorTab(fileToOpen, null);
    }

    private void openTilemapEditorTab(File fileToOpen, String untitledName) {
        String title = untitledName != null
                ? untitledName
                : toolTitle("menu.tools.tilemapEditor", "Editor de Mapas de Tiles");
        Consumer<File> onExported = exportedFile -> {
            if (projectExplorerController != null) {
                projectExplorerController.refreshTree();
            }
            openFileFromExplorer(exportedFile);
            persistSessionState();
        };
        TilemapEditorController controller = new TilemapEditorController();
        Node node = controller.createNode(currentProjectDir, bundle, onExported);
        Tab tab = fxUtils.addToolTab(title, node, tabPane);
        tab.getProperties().put(TAB_PROP_TILEMAP_CONTROLLER, controller);
        controller.setStateListener(() -> refreshTilemapTabTitle(tab));
        tab.setOnCloseRequest(e -> {
            if (!confirmCloseTilemapTab(tab)) e.consume();
        });
        tab.setOnClosed(e -> {
            tabFileMap.remove(tab);
            tab.getProperties().remove(TAB_PROP_TILEMAP_CONTROLLER);
        });
        if (fileToOpen != null) {
            if (controller.openProject(fileToOpen)) {
                tabFileMap.put(tab, controller.getCurrentFile());
                rememberRecentFile(fileToOpen);
                refreshTilemapTabTitle(tab);
            } else {
                tabPane.getTabs().remove(tab);
                return;
            }
        } else if (untitledName != null) {
            File target = currentProjectDir != null
                    ? new File(currentProjectDir, untitledName)
                    : new File(untitledName);
            controller.prepareNewProject(target);
            refreshTilemapTabTitle(tab);
        }
        persistSessionState();
    }

    private Tab findTilemapTabForFile(File file) {
        if (file == null || tabPane == null) return null;
        for (Tab tab : tabPane.getTabs()) {
            TilemapEditorController controller = getTilemapEditorController(tab);
            File current = controller != null ? controller.getCurrentFile() : null;
            if (current != null && current.equals(file)) return tab;
        }
        return null;
    }

    private boolean isTilemapEditorTab(Tab tab) {
        return getTilemapEditorController(tab) != null;
    }

    private TilemapEditorController getTilemapEditorController(Tab tab) {
        if (tab == null) return null;
        Object stored = tab.getProperties().get(TAB_PROP_TILEMAP_CONTROLLER);
        return stored instanceof TilemapEditorController controller ? controller : null;
    }

    private void refreshTilemapTabTitle(Tab tab) {
        TilemapEditorController controller = getTilemapEditorController(tab);
        if (controller == null) return;
        File current = controller.getCurrentFile();
        String base = current != null ? current.getName() : toolTitle("menu.tools.tilemapEditor", "Editor de Mapas de Tiles");
        tab.setText(controller.hasUnsavedChanges() ? base + "*" : base);
    }

    /**
     * Abre el editor de pantalla del ZX Spectrum. Con fileToOpen carga un proyecto .zxscreen;
     * con untitledName crea una pestana nueva ya associada a ese nombre de fichero.
     */
    private void openZxScreenEditorTab(File fileToOpen, String untitledName) {
        String title = untitledName != null
                ? untitledName
                : toolTitle("menu.tools.zxScreenEditor", "Editor de Pantalla ZX");
        Consumer<File> onExported = exportedFile -> {
            if (projectExplorerController != null) {
                projectExplorerController.refreshTree();
            }
            openFileFromExplorer(exportedFile);
            persistSessionState();
        };
        ZxScreenEditorController controller = new ZxScreenEditorController();
        Node node = controller.createNode(currentProjectDir, bundle, onExported);
        Tab tab = fxUtils.addToolTab(title, node, tabPane);
        tab.getProperties().put(TAB_PROP_ZX_SCREEN_CONTROLLER, controller);
        controller.setStateListener(() -> refreshZxScreenTabTitle(tab));
        tab.setOnCloseRequest(e -> {
            if (!confirmCloseZxScreenTab(tab)) e.consume();
        });
        tab.setOnClosed(e -> {
            tabFileMap.remove(tab);
            tab.getProperties().remove(TAB_PROP_ZX_SCREEN_CONTROLLER);
        });
        if (fileToOpen != null) {
            if (controller.openProject(fileToOpen)) {
                tabFileMap.put(tab, controller.getCurrentFile());
                rememberRecentFile(fileToOpen);
            } else {
                tabPane.getTabs().remove(tab);
                return;
            }
        } else if (untitledName != null) {
            controller.prepareNewProject(currentProjectDir != null
                    ? new File(currentProjectDir, untitledName)
                    : new File(untitledName));
            tabFileMap.put(tab, controller.getCurrentFile());
        }
        refreshZxScreenTabTitle(tab);
        persistSessionState();
    }

    private ZxScreenEditorController getZxScreenEditorController(Tab tab) {
        if (tab == null) return null;
        Object stored = tab.getProperties().get(TAB_PROP_ZX_SCREEN_CONTROLLER);
        return stored instanceof ZxScreenEditorController controller ? controller : null;
    }

    private void refreshZxScreenTabTitle(Tab tab) {
        ZxScreenEditorController controller = getZxScreenEditorController(tab);
        if (controller == null) return;
        File current = controller.getCurrentFile();
        String base = current != null
                ? current.getName()
                : toolTitle("menu.tools.zxScreenEditor", "Editor de Pantalla ZX");
        tab.setText(controller.hasUnsavedChanges() ? base + "*" : base);
    }

    private Tab findZxScreenTabForFile(File file) {
        if (file == null || tabPane == null) return null;
        for (Tab tab : tabPane.getTabs()) {
            ZxScreenEditorController controller = getZxScreenEditorController(tab);
            File current = controller != null ? controller.getCurrentFile() : null;
            if (current != null && current.equals(file)) return tab;
        }
        return null;
    }

    private boolean isZxScreenEditorTab(Tab tab) {
        return getZxScreenEditorController(tab) != null;
    }

    private boolean confirmCloseZxScreenTab(Tab tab) {
        ZxScreenEditorController controller = getZxScreenEditorController(tab);
        if (controller == null || !controller.hasUnsavedChanges()) return true;

        ButtonType save = new ButtonType(msg("button.save", "Guardar"), ButtonBar.ButtonData.OK_DONE);
        ButtonType discard = new ButtonType(msg("main.unsaved.discard", "Descartar"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(msg("dialog.template.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(msg("main.zxScreen.close.title", "Cerrar pantalla ZX"));
        alert.setHeaderText(msg("main.unsaved.header", "Hay cambios sin guardar"));
        alert.setContentText(msg("main.zxScreen.close.content", "¿Qué quieres hacer con los cambios de la pantalla?"));
        alert.getButtonTypes().setAll(save, discard, cancel);
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isEmpty() || result.get() == cancel) return false;
        if (result.get() == discard) return true;
        boolean saved = controller.saveCurrentProject();
        if (saved && controller.getCurrentFile() != null) {
            tabFileMap.put(tab, controller.getCurrentFile());
            refreshZxScreenTabTitle(tab);
        }
        return saved;
    }

    private boolean confirmCloseTilemapTab(Tab tab) {
        TilemapEditorController tilemap = getTilemapEditorController(tab);
        if (tilemap == null || !tilemap.hasUnsavedChanges()) return true;

        ButtonType save = new ButtonType(msg("button.save", "Guardar"), ButtonBar.ButtonData.OK_DONE);
        ButtonType discard = new ButtonType(msg("main.unsaved.discard", "Descartar"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(msg("dialog.template.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(msg("main.tilemap.close.title", "Cerrar tilemap"));
        alert.setHeaderText(msg("main.unsaved.header", "Hay cambios sin guardar"));
        alert.setContentText(msg("main.tilemap.close.content", "¿Qué quieres hacer con los cambios del tilemap?"));
        alert.getButtonTypes().setAll(save, discard, cancel);
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isEmpty() || result.get() == cancel) return false;
        if (result.get() == discard) return true;
        boolean saved = tilemap.saveCurrentProject();
        if (saved && tilemap.getCurrentFile() != null) {
            tabFileMap.put(tab, tilemap.getCurrentFile());
            refreshTilemapTabTitle(tab);
        }
        return saved;
    }

    private String toolTitle(String key, String fallback) {
        if (bundle == null) return fallback;
        try {
            return bundle.getString(key);
        } catch (Exception e) {
            return fallback;
        }
    }

    @FXML
    private void onOpenProjectStats(ActionEvent event) {
        if (currentProjectDir == null) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle(bundle != null ? bundle.getString("alert.project.notOpen.title") : "Aviso");
            alert.setHeaderText(null);
            alert.setContentText(bundle != null ? bundle.getString("alert.project.notOpen.content") : "No hay ningún proyecto abierto.");
            alert.showAndWait();
            return;
        }

        ProjectStatisticsService statsService = new ProjectStatisticsService();
        ProjectStatisticsService.ProjectStats stats = statsService.calculateStats(currentProjectDir);

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(msg("main.stats.title", "Estadísticas del proyecto"));
        alert.setHeaderText(msgFmt("main.stats.header", "Estadísticas para: {0}", currentProjectDir.getName()));
        alert.setContentText(msgFmt("main.stats.content",
            "Archivos totales: {0}\nLíneas de código (LOC): {1}\nTamaño ROM / binarios: {2} bytes\nArchivos de tiles/sprites: {3}",
            stats.getTotalFiles(),
            stats.getTotalLinesOfCode(),
            stats.getRomSizeBytes(),
            stats.getTileFilesCount()
        ));
        alert.showAndWait();
    }

    @FXML
    private void onOpenPngToCConverter(ActionEvent event) {
        String title = toolTitle("tool.pngToC.title", "Convertir PNG a C");
        Consumer<File> onExported = exportedFile -> {
            if (projectExplorerController != null) {
                projectExplorerController.refreshTree();
            }
            openFileFromExplorer(exportedFile);
            persistSessionState();
        };
        Node node = pngToCConverterController.createNode(currentProjectDir, bundle, onExported);
        Tab toolTab = fxUtils.addToolTab(title, node, tabPane);
        pngToCConverterController.setOnCloseRequest(() -> tabPane.getTabs().remove(toolTab));
    }

    @FXML
    private void onOpenGameBoyAudioEditor(ActionEvent event) {
        String title = toolTitle("tool.gameBoyAudio.title", "Editor de Audio");
        Consumer<File> onExported = exportedFile -> {
            if (projectExplorerController != null) {
                projectExplorerController.refreshTree();
            }
            openFileFromExplorer(exportedFile);
            persistSessionState();
        };
        Node node = gameBoyAudioEditorController.createNode(currentProjectDir, bundle, onExported);
        Tab toolTab = fxUtils.addToolTab(title, node, tabPane);
        toolTab.setOnClosed(e -> gameBoyAudioEditorController.closeTool());
    }

    @FXML
    private void onOpenGitHubRepoBrowser(ActionEvent event) {
        String title = toolTitle("tool.github.title", "Repositorios de GitHub");
        Consumer<File> onCloned = clonedDir -> {
            if (clonedDir != null && clonedDir.isDirectory()) {
                Platform.runLater(() -> setProyectoActual(clonedDir));
            }
        };
        gitHubRepoBrowserController.setTokenStore(
            () -> configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
        Node node = gitHubRepoBrowserController.createNode(currentProjectDir, bundle, onCloned);
        Tab toolTab = fxUtils.addToolTab(title, node, tabPane);
        gitHubRepoBrowserController.setOnCloseRequest(() -> tabPane.getTabs().remove(toolTab));
    }

    @FXML
    private void onOpenGitPanel(ActionEvent event) {
        openGitPanel();
    }

    @FXML
    private void onViewActiveFileDiff(ActionEvent event) {
        Tab selectedTab = fxUtils.getSelectedTab(tabPane);
        File selectedFile = selectedTab != null ? tabFileMap.get(selectedTab) : null;
        if (selectedTab == null || selectedFile == null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(getStage());
            alert.setTitle(msg("git.diff.title", "Diff de archivo"));
            alert.setHeaderText(null);
            alert.setContentText(msg("git.diff.noFile", "Abre un archivo del proyecto para ver su diff."));
            alert.getDialogPane().getStylesheets().setAll(sceneStylesheets());
            alert.showAndWait();
            return;
        }
        if (currentProjectDir == null || !gitService.isRepository(currentProjectDir.toPath())) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(getStage());
            alert.setTitle(msg("git.diff.title", "Diff de archivo"));
            alert.setHeaderText(null);
            alert.setContentText(msg("git.diff.noRepo", "No hay un repositorio git en el proyecto abierto."));
            alert.getDialogPane().getStylesheets().setAll(sceneStylesheets());
            alert.showAndWait();
            return;
        }
        String relPath = toGitRelativePath(selectedFile);
        if (relPath == null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(getStage());
            alert.setTitle(msg("git.diff.title", "Diff de archivo"));
            alert.setHeaderText(null);
            alert.setContentText(msg("git.diff.outsideRepo", "El archivo activo está fuera del repositorio git."));
            alert.getDialogPane().getStylesheets().setAll(sceneStylesheets());
            alert.showAndWait();
            return;
        }

        Path repoPath = currentProjectDir.toPath();
        GitService svc = gitService;
        CompletableFuture.runAsync(() -> {
            try {
                List<GitModels.GitDiffLine> lines = svc.diffVsHead(repoPath, relPath);
                List<GitModels.GitDiffEntry> entries = GitService.parseDiffWithLineNumbers(
                    lines.stream().map(GitModels.GitDiffLine::text).toList());
                Platform.runLater(() -> showDiffDialog(selectedFile.getName(), relPath, entries));
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    Alert alert = new Alert(Alert.AlertType.ERROR);
                    alert.initOwner(getStage());
                    alert.setTitle(msg("git.diff.title", "Diff de archivo"));
                    alert.setHeaderText(null);
                    alert.setContentText(msg("git.diff.error", "Error cargando el diff: ") + ex.getMessage());
                    alert.getDialogPane().getStylesheets().setAll(sceneStylesheets());
                    alert.showAndWait();
                });
            }
        });
    }

    private List<String> sceneStylesheets() {
        return tabPane.getScene() != null ? tabPane.getScene().getStylesheets() : List.of();
    }

    private void showDiffDialog(String fileName, String relPath, List<GitModels.GitDiffEntry> entries) {
        if (entries.isEmpty()) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(getStage());
            alert.setTitle(msg("git.diff.title", "Diff de archivo"));
            alert.setHeaderText(null);
            alert.setContentText(msg("git.diff.noChanges", "Sin cambios frente a HEAD."));
            alert.getDialogPane().getStylesheets().setAll(sceneStylesheets());
            alert.showAndWait();
            return;
        }
        CodeArea codeArea = GitDiffViewer.create(entries, relPath);
        codeArea.setPrefSize(760, 460);
        VirtualizedScrollPane<CodeArea> scroll = new VirtualizedScrollPane<>(codeArea);
        scroll.setPrefSize(780, 480);

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(msgFmt("git.diff.file", "Diff de {0}", fileName));
        dialog.initOwner(getStage());
        dialog.getDialogPane().getStylesheets().setAll(sceneStylesheets());
        dialog.getDialogPane().setContent(scroll);
        dialog.getDialogPane().setPrefWidth(820);
        dialog.getDialogPane().setPrefHeight(540);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    /** Selecciona la pestaña Git de la barra lateral y fuerza un refresco. */
    public void openGitPanel() {
        if (sidebarTabPane != null && gitSidebarTab != null) {
            sidebarTabPane.getSelectionModel().select(gitSidebarTab);
        }
        gitPanelController.requestRefresh();
    }

    /** Despliega en el panel Git un commit con el mensaje dado (requiere cambios en el índice). */
    public void gitCommit(String message) {
        gitPanelController.setProject(currentProjectDir);
        gitPanelController.commitWithMessage(message);
    }

    /** Ejecuta un pull desde origin en el proyecto abierto. */
    public void gitPull() {
        openGitPanel();
        gitPanelController.pull();
    }

    /** Ejecuta un push a origin en el proyecto abierto. */
    public void gitPush() {
        openGitPanel();
        gitPanelController.push();
    }

    /** Abre el diálogo de nueva rama para el proyecto abierto. */
    public void gitNewBranch() {
        openGitPanel();
        gitPanelController.newBranch();
    }

    /** Guarda los cambios del proyecto abierto en el stash. */
    public void gitStash() {
        openGitPanel();
        gitPanelController.stash();
    }

    /** Recupera los cambios del último stash del proyecto abierto. */
    public void gitStashPop() {
        openGitPanel();
        gitPanelController.popStash();
    }

    /** Abre el diálogo de publicación en GitHub (invocable desde el explorador de proyectos). */
    public void shareToGithub() {
        onShareToGithub(null);
    }

    /**
     * Publica el proyecto actual en GitHub (Share to GitHub): crea el repositorio,
     * hace el commit inicial y sube el contenido con push.
     */
    @FXML
    private void onShareToGithub(ActionEvent event) {
        if (currentProjectDir == null || !currentProjectDir.isDirectory()) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle(msg("git.share.title", "Publicar en GitHub"));
            alert.setHeaderText(null);
            alert.setContentText(msg("git.share.noProject", "No hay proyecto abierto."));
            alert.showAndWait();
            return;
        }

        GitHubShareService.GitHubShareParams params = showShareToGithubDialog();
        if (params == null) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                GitHubAuthService auth = new GitHubAuthService(
                    () -> configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
                GitHubAuthService.ResolvedToken resolved = auth.resolveToken();
                if (!resolved.isPresent()) {
                    throw new IOException(msg("git.share.noToken",
                        "No hay token de GitHub configurado. Configuralo en Configuracion > Integraciones."));
                }
                GitService.GitCredentials creds = new GitService.GitCredentials(resolved.token());
                GitHubShareService.ShareResult result = gitHubShareService.shareProject(
                    currentProjectDir.toPath(), params, resolved.token(), creds);

                Platform.runLater(() -> {
                    String message = msg("git.share.success", "Proyecto publicado: {0}")
                        .replace("{0}", result.htmlUrl());
                    Alert success = new Alert(Alert.AlertType.INFORMATION);
                    success.setTitle(msg("git.share.title", "Publicar en GitHub"));
                    success.setHeaderText(null);
                    success.setContentText(message);
                    success.showAndWait();
                    openInSystemBrowser(result.htmlUrl());
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    Alert error = new Alert(Alert.AlertType.ERROR);
                    error.setTitle(msg("git.share.title", "Publicar en GitHub"));
                    error.setHeaderText(null);
                    error.setContentText(e.getMessage());
                    error.showAndWait();
                });
            }
        });
    }

    /** Diálogo con los datos del repositorio a crear. Devuelve {@code null} si se cancela. */
    private GitHubShareService.GitHubShareParams showShareToGithubDialog() {
        Dialog<GitHubShareService.GitHubShareParams> dialog = new Dialog<>();
        dialog.setTitle(msg("git.share.title", "Publicar en GitHub"));
        dialog.setHeaderText(msg("git.share.header",
            "Crea un repositorio en tu cuenta de GitHub y publica el proyecto actual."));

        ButtonType publishType = new ButtonType(msg("git.share.button", "Publicar"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(publishType, ButtonType.CANCEL);

        String defaultName = currentProjectDir != null ? currentProjectDir.getName() : "my-project";
        TextField txtRepoName = new TextField(defaultName);
        txtRepoName.setPromptText("my-project");
        TextField txtDescription = new TextField();
        txtDescription.setPromptText(msg("git.share.description.label", "Descripcion (opcional):"));
        CheckBox chkPrivate = new CheckBox(msg("git.share.private", "Repositorio privado"));
        TextField txtCommitMessage = new TextField("Initial commit from Samaruc Editor");
        TextField txtUserName = new TextField();
        txtUserName.setPromptText(msg("git.share.userName.placeholder", "Nombre de usuario git"));
        TextField txtUserEmail = new TextField();
        txtUserEmail.setPromptText(msg("git.share.userEmail.placeholder", "Email de usuario git"));

        VBox vbox = new VBox(8,
            new Label(msg("git.share.repoName.label", "Nombre del repositorio:")),
            txtRepoName,
            new Label(msg("git.share.description.label", "Descripcion (opcional):")),
            txtDescription,
            chkPrivate,
            new Label(msg("git.share.commitMessage.label", "Mensaje del commit inicial:")),
            txtCommitMessage,
            new Separator(),
            new Label(msg("git.share.gitIdentity.label", "Identidad git (opcional):")),
            txtUserName,
            txtUserEmail
        );
        vbox.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(vbox);

        var okButton = dialog.getDialogPane().lookupButton(publishType);
        txtRepoName.textProperty().addListener((obs, oldVal, newVal) ->
            okButton.setDisable(newVal == null || newVal.isBlank()));
        if (txtRepoName.getText() == null || txtRepoName.getText().isBlank()) {
            okButton.setDisable(true);
        }

        dialog.setResultConverter(buttonType -> {
            if (buttonType == publishType) {
                return new GitHubShareService.GitHubShareParams(
                    txtRepoName.getText().trim(),
                    txtDescription.getText().trim(),
                    chkPrivate.isSelected(),
                    txtCommitMessage.getText().trim(),
                    txtUserName.getText().trim(),
                    txtUserEmail.getText().trim());
            }
            return null;
        });

        return dialog.showAndWait().orElse(null);
    }

    /** Abre el diálogo de publicación de release (invocable desde el explorador de proyectos). */
    public void publishRelease() {
        onPublishRelease(null);
    }

    /**
     * Publica un GitHub Release con los artefactos compilados del proyecto (ROMs en
     * out/). Reutiliza el remoto origin para localizar owner/repo.
     */
    @FXML
    private void onPublishRelease(ActionEvent event) {
        if (currentProjectDir == null || !currentProjectDir.isDirectory()) {
            showGitReleaseError(msg("git.release.noProject", "No hay ningún proyecto abierto para publicar."));
            return;
        }

        List<File> artifacts = buildController.resolveBuildArtifacts(currentProjectDir);
        if (artifacts.isEmpty()) {
            showGitReleaseError(msg("git.release.noArtifacts",
                "No se encontraron artefactos compilados en la carpeta out/. Compila primero el proyecto."));
            return;
        }

        String remoteUrl;
        try {
            remoteUrl = gitService.remoteUrl(currentProjectDir.toPath(), "origin").orElse("");
        } catch (GitOperationsException ex) {
            remoteUrl = "";
        }
        GitHubReleaseService.OwnerRepo ownerRepo = GitHubReleaseService.parseOwnerRepo(remoteUrl).orElse(null);
        if (ownerRepo == null) {
            showGitReleaseError(msg("git.release.hasRemote",
                "Publica tus cambios en GitHub primero (Compartir proyecto)."));
            return;
        }

        showPublishReleaseDialog(ownerRepo, artifacts);
    }

    /** Diálogo con los datos del release y los artefactos a subir. Devuelve {@code null} si se cancela. */
    private void showPublishReleaseDialog(GitHubReleaseService.OwnerRepo ownerRepo, List<File> artifacts) {
        Dialog<GitHubReleaseService.NewRelease> dialog = new Dialog<>();
        dialog.setTitle(msg("git.release.title", "Publicar Release"));
        dialog.setHeaderText(ownerRepo.owner() + "/" + ownerRepo.repo());

        ButtonType publishType = new ButtonType(msg("git.release.publish", "Publicar"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(publishType, ButtonType.CANCEL);

        TextField txtTag = new TextField("v1.0.0");
        TextField txtName = new TextField();
        txtName.setPromptText(msg("git.release.tag", "Tag (ej. v1.0.0)"));
        TextArea txtDescription = new TextArea();
        txtDescription.setPrefRowCount(3);
        CheckBox chkDraft = new CheckBox(msg("git.release.draft", "Borrador"));
        CheckBox chkPrerelease = new CheckBox(msg("git.release.prerelease", "Prerelease"));

        VBox assetBox = new VBox(4);
        assetBox.setStyle("-fx-border-color: #cccccc; -fx-border-radius: 4; -fx-padding: 6;");
        List<javafx.scene.control.CheckBox> assetChecks = new ArrayList<>();
        for (File artifact : artifacts) {
            CheckBox chk = new CheckBox(artifact.getName());
            chk.setSelected(true);
            assetChecks.add(chk);
            assetBox.getChildren().add(chk);
        }

        VBox vbox = new VBox(8,
            new Label(msg("git.release.tag", "Tag (ej. v1.0.0):")), txtTag,
            new Label(msg("git.release.name", "Nombre del release:")), txtName,
            new Label(msg("git.release.description", "Descripción:")), txtDescription,
            new HBox(12, chkDraft, chkPrerelease),
            new Label(msg("git.release.assets", "Artefactos a subir:")), assetBox);
        vbox.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(vbox);

        dialog.setResultConverter(buttonType -> {
            if (buttonType != publishType) {
                return null;
            }
            List<File> selected = new ArrayList<>();
            for (int i = 0; i < assetChecks.size(); i++) {
                if (assetChecks.get(i).isSelected()) {
                    selected.add(artifacts.get(i));
                }
            }
            if (selected.isEmpty()) {
                return null;
            }
            return new GitHubReleaseService.NewRelease(
                txtTag.getText().trim(),
                txtName.getText().trim(),
                txtDescription.getText(),
                chkDraft.isSelected(),
                chkPrerelease.isSelected());
        });

        dialog.showAndWait().ifPresent(release -> publishReleaseAsync(ownerRepo, release, artifacts));
    }

    /** Publica la release y sube los artefactos en segundo plano (sin bloquear el hilo de JavaFX). */
    private void publishReleaseAsync(GitHubReleaseService.OwnerRepo ownerRepo,
                                     GitHubReleaseService.NewRelease release, List<File> artifacts) {
        CompletableFuture.runAsync(() -> {
            try {
                GitHubAuthService auth = new GitHubAuthService(
                    () -> configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
                GitHubAuthService.ResolvedToken resolved = auth.resolveToken();
                if (!resolved.isPresent()) {
                    throw new IOException(msg("git.release.noToken",
                        "No hay token de GitHub configurado. Configúralo en Configuración > Integraciones."));
                }

                GitHubReleaseService.ReleaseCreated created =
                    gitHubReleaseService.createRelease(resolved.token(), ownerRepo.owner(), ownerRepo.repo(), release);

                for (File artifact : artifacts) {
                    gitHubReleaseService.uploadAsset(resolved.token(), created.uploadUrl(), artifact.toPath());
                }

                Platform.runLater(() -> {
                    String message = msg("git.release.success", "Release publicado: {0}")
                        .replace("{0}", created.htmlUrl());
                    showOperationStatus(message);
                    Alert success = new Alert(Alert.AlertType.INFORMATION);
                    success.setTitle(msg("git.release.title", "Publicar Release"));
                    success.setHeaderText(null);
                    success.setContentText(message);
                    success.showAndWait();
                    openInSystemBrowser(created.htmlUrl());
                });
            } catch (Exception e) {
                Platform.runLater(() -> showGitReleaseError(e.getMessage()));
            }
        });
    }

    private void showGitReleaseError(String message) {
        Alert error = new Alert(Alert.AlertType.ERROR);
        error.setTitle(msg("git.release.title", "Publicar Release"));
        error.setHeaderText(null);
        error.setContentText(message);
        error.showAndWait();
    }

    /** Abre el diálogo de issues del proyecto (invocable desde el explorador de proyectos). */
    public void showIssues() {
        onShowIssues(null);
    }

    /** Lista y crea issues del repositorio remoto del proyecto abierto. */
    @FXML
    private void onShowIssues(ActionEvent event) {
        if (currentProjectDir == null || !currentProjectDir.isDirectory()) {
            showGitReleaseError(msg("git.issue.empty", "No hay issues."));
            return;
        }
        String remoteUrl;
        try {
            remoteUrl = gitService.remoteUrl(currentProjectDir.toPath(), "origin").orElse("");
        } catch (GitOperationsException ex) {
            remoteUrl = "";
        }
        GitHubReleaseService.OwnerRepo ownerRepo = GitHubReleaseService.parseOwnerRepo(remoteUrl).orElse(null);
        if (ownerRepo == null) {
            showGitReleaseError(msg("git.release.hasRemote",
                "Publica tus cambios en GitHub primero (Compartir proyecto)."));
            return;
        }
        showIssuesDialog(ownerRepo);
    }

    /** Diálogo con la lista de issues y un formulario de creación. */
    private void showIssuesDialog(GitHubReleaseService.OwnerRepo ownerRepo) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(msg("git.issue.title", "Issues") + " — " + ownerRepo.owner() + "/" + ownerRepo.repo());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        ListView<GitHubIssueService.Issue> listView = new ListView<>();
        listView.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(GitHubIssueService.Issue item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    return;
                }
                setText("#" + item.number() + "  " + item.title());
            }
        });
        listView.setPrefHeight(220);

        TextField txtTitle = new TextField();
        txtTitle.setPromptText(msg("git.issue.titleLabel", "Título"));
        TextArea txtBody = new TextArea();
        txtBody.setPromptText(msg("git.issue.bodyLabel", "Descripción"));
        txtBody.setPrefRowCount(2);
        Button btnCreate = new Button(msg("git.issue.createBtn", "Crear"));
        VBox form = new VBox(6, txtTitle, txtBody, btnCreate);

        VBox root = new VBox(10, listView, form);
        root.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(root);

        dialog.setOnShown(e -> loadIssues(ownerRepo, listView, btnCreate));

        btnCreate.setOnAction(e -> {
            String title = txtTitle.getText() == null ? "" : txtTitle.getText().trim();
            if (title.isEmpty()) {
                return;
            }
            btnCreate.setDisable(true);
            CompletableFuture.runAsync(() -> {
                try {
                    GitHubAuthService auth = new GitHubAuthService(
                        () -> configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
                    GitHubAuthService.ResolvedToken resolved = auth.resolveToken();
                    if (!resolved.isPresent()) {
                        throw new IOException(msg("git.release.noToken",
                            "No hay token de GitHub configurado. Configúralo en Configuración > Integraciones."));
                    }
                    gitHubIssueService.createIssue(resolved.token(), ownerRepo.owner(), ownerRepo.repo(),
                        title, txtBody.getText());
                    Platform.runLater(() -> {
                        txtTitle.clear();
                        txtBody.clear();
                        btnCreate.setDisable(false);
                        loadIssues(ownerRepo, listView, btnCreate);
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        btnCreate.setDisable(false);
                        showGitReleaseError(msg("git.issue.error", "Error: ") + ex.getMessage());
                    });
                }
            });
        });

        dialog.showAndWait();
    }

    /** Recarga la lista de issues en segundo plano. */
    private void loadIssues(GitHubReleaseService.OwnerRepo ownerRepo,
                            ListView<GitHubIssueService.Issue> listView, Button btnCreate) {
        btnCreate.setDisable(true);
        CompletableFuture.runAsync(() -> {
            try {
                GitHubAuthService auth = new GitHubAuthService(
                    () -> configModel.getConfigProperty(GitHubAuthService.CONFIG_KEY, ""));
                GitHubAuthService.ResolvedToken resolved = auth.resolveToken();
                if (!resolved.isPresent()) {
                    Platform.runLater(() -> {
                        listView.getItems().clear();
                        btnCreate.setDisable(false);
                    });
                    return;
                }
                List<GitHubIssueService.Issue> issues = gitHubIssueService.listOpenIssues(
                    resolved.token(), ownerRepo.owner(), ownerRepo.repo());
                Platform.runLater(() -> {
                    listView.getItems().setAll(issues);
                    btnCreate.setDisable(false);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    listView.getItems().clear();
                    btnCreate.setDisable(false);
                    showGitReleaseError(msg("git.issue.listError", "Error cargando issues: ") + ex.getMessage());
                });
            }
        });
    }

    /**
     * Marca con un punto las pestañas de archivos que tienen cambios git sin commitear
     * (reutiliza tab.getGraphic, que los tabs de editor no usan para otra cosa).
     */
    private void updateGitDirtyTabMarkers(Set<String> dirtyPaths) {
        if (currentProjectDir == null) {
            return;
        }
        for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
            Tab tab = entry.getKey();
            File file = entry.getValue();
            if (tab == null || file == null) continue;
            String relativePath = toGitRelativePath(file);
            setGitDirtyMarker(tab, relativePath != null && dirtyPaths.contains(relativePath));
        }
    }

    private String toGitRelativePath(File file) {
        if (currentProjectDir == null || file == null) return null;
        try {
            Path projectPath = currentProjectDir.getCanonicalFile().toPath();
            Path filePath = file.getCanonicalFile().toPath();
            if (!filePath.startsWith(projectPath)) return null;
            return projectPath.relativize(filePath).toString().replace('\\', '/');
        } catch (IOException e) {
            return null;
        }
    }

    private void setGitDirtyMarker(Tab tab, boolean dirty) {
        Node marker = (Node) tab.getProperties().get(TAB_PROP_GIT_DIRTY);
        HBox iconBox = fxUtils.getFileIconContainer(tab);
        if (dirty) {
            if (marker == null) {
                Label dot = new Label("\u25CF");
                dot.getStyleClass().add("git-dirty-dot");
                marker = dot;
                tab.getProperties().put(TAB_PROP_GIT_DIRTY, marker);
            }
            if (iconBox != null) {
                if (!iconBox.getChildren().contains(marker)) {
                    iconBox.getChildren().add(marker);
                }
            } else {
                tab.setGraphic(marker);
            }
        } else if (marker != null) {
            tab.getProperties().remove(TAB_PROP_GIT_DIRTY);
            if (iconBox != null) {
                iconBox.getChildren().remove(marker);
            } else {
                tab.setGraphic(null);
            }
        }
    }

    /** Actualiza el indicador de estado git en la barra inferior. */
    private void updateGitStatusLabel(String text) {
        if (lblGitBranch == null) return;
        boolean visible = text != null && !text.isBlank();
        lblGitBranch.setVisible(visible);
        lblGitBranch.setManaged(visible);
        lblGitBranch.setText(visible ? text : "");
    }

    /** Muestra un mensaje transitorio de avance (pull/push/commit/release) en la barra inferior. */
    public void showOperationStatus(String text) {
        if (lblOpStatus == null) return;
        boolean visible = text != null && !text.isBlank();
        lblOpStatus.setText(visible ? text : "");
        lblOpStatus.setVisible(visible);
        lblOpStatus.setManaged(visible);
        if (visible) {
            javafx.animation.Timeline timer = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(6),
                    e -> {
                        lblOpStatus.setText("");
                        lblOpStatus.setVisible(false);
                        lblOpStatus.setManaged(false);
                    }));
            timer.setCycleCount(1);
            timer.play();
        }
    }

    /** Arranca el watcher en vivo de cambios externos en los archivos abiertos. */
    private void startExternalFileWatcher() {
        if (tabPane == null || externalFileChangeMonitor != null) return;
        externalFileChangeMonitor = new ExternalFileChangeMonitor();
        externalFileWatcherTimer = new javafx.animation.Timeline(
            new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), e -> pollExternalFileChanges()));
        externalFileWatcherTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        externalFileWatcherTimer.play();
    }

    /**
     * Compara el disco con las huellas registradas de las pestañas abiertas y
     * actualiza el aviso en la barra inferior cuando hay un cambio externo.
     * Se ejecuta en el hilo de JavaFX (Timeline), leyendo ficheros pequeños;
     * los archivos grandes quedan excluidos del aviso en vivo.
     */
    private void pollExternalFileChanges() {
        if (externalFileChangeMonitor == null || tabPane == null) return;
        Map<File, String> registrations = new HashMap<>();
        for (Tab tab : tabPane.getTabs()) {
            File file = tabFileMap.get(tab);
            String registered = fxUtils.getDiskFingerprint(tab);
            if (file != null && registered != null) {
                registrations.put(file, registered);
            }
        }
        externalFileChangeMonitor.refresh(registrations);
        updateExternalChangeBanner();
    }

    /** Sincroniza el banner de cambio externo con el estado actual del monitor. */
    private void updateExternalChangeBanner() {
        if (lblExternalChange == null || externalFileChangeMonitor == null) return;
        Set<File> changed = externalFileChangeMonitor.currentExternalChanges();
        if (changed.isEmpty()) {
            hideExternalChangeBanner();
            return;
        }
        File representative = externalFileChangeMonitor.lastNotifiedFile();
        if (representative == null || !changed.contains(representative)) {
            representative = changed.iterator().next();
        }
        if (representative.equals(pendingExternalChangeFile)) {
            return;
        }
        pendingExternalChangeFile = representative;
        String fileName = representative.getName();
        lblExternalChange.setText(msgFmt("external.change.banner",
            "''{0}'' cambió fuera del editor — clic para recargar", fileName));
        lblExternalChange.setTooltip(new Tooltip(msg("external.change.banner.tooltip",
            "El archivo se modificó fuera de Samaruc (p. ej. por opencode). Haz clic para recargar desde disco.")));
        lblExternalChange.setVisible(true);
        lblExternalChange.setManaged(true);
    }

    private void hideExternalChangeBanner() {
        pendingExternalChangeFile = null;
        if (lblExternalChange != null) {
            lblExternalChange.setVisible(false);
            lblExternalChange.setManaged(false);
        }
    }

    @FXML
    private void onExternalChangeBannerClicked() {
        File file = pendingExternalChangeFile;
        if (file == null) return;
        Tab tab = null;
        for (Tab t : tabPane.getTabs()) {
            if (file.equals(tabFileMap.get(t))) {
                tab = t;
                break;
            }
        }
        CodeArea codeArea = tab != null ? fxUtils.getCodeArea(tab) : null;
        if (tab != null && codeArea != null) {
            reloadTabFromDisk(tab, file, codeArea);
        }
    }

    @FXML
    private void onOpenManual()                               { helpController.onOpenManual(); }

    @FXML
    private void onOpenKeyboardShortcuts()                    { helpController.onOpenKeyboardShortcuts(); }

    @FXML
    private void onOpenBasicManual()                          { helpController.onOpenBasicManual(); }

    @FXML
    private void onOpenGbdkDocs()                             { helpController.onOpenGbdkDocs(); }
    
    @FXML
    private void onOpenZ88dkDocs()                            { helpController.onOpenZ88dkDocs(); }

    @FXML
    private void onOpenCc65Docs()                             { helpController.onOpenCc65Docs(); }

    @FXML
    private void onOpenOpenMsxDocs()                          { helpController.onOpenOpenMsxDocs(); }

    @FXML
    private void onOpenMesenDocs()                            { helpController.onOpenMesenDocs(); }

    @FXML
    private void onOpenPluginManual()                         { helpController.onOpenPluginManual(); }

    @FXML
    private void onOpenLicenses()                             { helpController.onOpenThirdPartyLicenses(); }

    @FXML
    private void onOpenLogsFolder()                           { helpController.onOpenLogsFolder(); }

    @FXML
    private void onCheckForUpdates()                          { updateController.checkManually(); }

    @FXML
    private void onShowCredits()                              { helpController.onShowCredits(); }

    /** Abre el fichero de un problema del panel Problemas en su línea. */
    // ---- Depurador (Emulicious) ----

    private DebugController debugController() {
        if (debugController == null) {
            debugController = new DebugController(breakpointService, this::msg, new DebugController.Host() {
                @Override
                public Optional<DebugController.FileLine> caret() {
                    Tab tab = tabPane.getSelectionModel().getSelectedItem();
                    File file = tab == null ? null : tabFileMap.get(tab);
                    CodeArea area = fxUtils.getCurrentCodeArea(tabPane);
                    if (file == null || area == null) return Optional.empty();
                    return Optional.of(new DebugController.FileLine(file, area.getCurrentParagraph() + 1));
                }

                @Override
                public Optional<CodeArea> codeAreaFor(File file) {
                    File key = BreakpointService.key(file);
                    for (Map.Entry<Tab, File> entry : tabFileMap.entrySet()) {
                        if (entry.getValue() != null && BreakpointService.key(entry.getValue()).equals(key)) {
                            return Optional.ofNullable(fxUtils.getCodeArea(entry.getKey()));
                        }
                    }
                    return Optional.empty();
                }

                @Override
                public void openAt(File file, int line) {
                    openFileFromExplorer(file);
                    Platform.runLater(() -> {
                        Tab tab = tabPane.getSelectionModel().getSelectedItem();
                        if (tab != null) attachDebugger(tab);
                        editOptionsController.goToLine(tabPane, line);
                    });
                }

                @Override
                public void console(String text) {
                    terminalController.appendConsoleOutput(text, consoleOutputArea);
                }

                @Override
                public void buildForDebug(java.util.function.Consumer<File> onRom, Runnable onFailure) {
                    BuildSync sync = ensureFileSyncedBeforeBuild();
                    if (sync == BuildSync.ABORT) {
                        onFailure.run();
                        return;
                    }
                    if (sync == BuildSync.PROCEED_UNCHANGED
                            && !fileOptionsController.onSaveFile(null, tabPane, tabFileMap, editorModel)) {
                        terminalController.appendConsoleOutput(msg("build.compile.unsaved",
                            "No se puede compilar: el archivo no está guardado."), consoleOutputArea);
                        onFailure.run();
                        return;
                    }
                    lastCompilationHasErrors = false;
                    lastCompilationHasWarnings = false;
                    updateCompileStatusUI();
                    clearCompileDiagnostics();
                    buildController.compileForDebug(consoleOutputArea, tabPane, tabFileMap, configModel,
                        currentProjectDir, compilationListener, onRom, onFailure);
                }

                @Override
                public Optional<File> emulicious() {
                    return buildController.bundledEmulicious();
                }

                @Override
                public List<File> sourceFolders() {
                    List<File> folders = new ArrayList<>();
                    if (currentProjectDir != null) {
                        folders.add(currentProjectDir);
                        File src = new File(currentProjectDir, "src");
                        if (src.isDirectory()) folders.add(src);
                    }
                    Tab tab = tabPane.getSelectionModel().getSelectedItem();
                    File file = tab == null ? null : tabFileMap.get(tab);
                    if (file != null && file.getParentFile() != null) folders.add(file.getParentFile());
                    return folders;
                }

                @Override
                public void showDebugTab() {
                    if (!debugTabShown) {
                        debugTabShown = true;
                        applyOutputTabs();
                    }
                    if (!viewPanelBottomItem.isSelected()) viewPanelBottomItem.setSelected(true);
                    outputTabPane.getSelectionModel().select(debugController.tab());
                }
            });
            debugController.tab().setOnClosed(event -> debugTabShown = false);
            for (Tab tab : tabPane.getTabs()) attachDebugger(tab);
        }
        return debugController;
    }

    /** Breakpoints en el margen del editor de la pestaña (si es de un fichero C o ensamblador). */
    private void attachDebugger(Tab tab) {
        File file = tabFileMap.get(tab);
        if (file == null || !isDebuggableSource(file)) return;
        CodeArea area = fxUtils.getCodeArea(tab);
        if (area != null) debugController().attach(area, file);
    }

    private static boolean isDebuggableSource(File file) {
        String name = file.getName().toLowerCase(java.util.Locale.ROOT);
        return name.endsWith(".c") || name.endsWith(".h") || name.endsWith(".s") || name.endsWith(".asm");
    }

    private void installDebugMenu() {
        if (menuCompilacion == null || menuItemDebugStart != null) return;
        menuItemDebugStart = new MenuItem();
        menuItemDebugStart.setOnAction(e -> debugController().start());
        menuItemDebugStop = new MenuItem();
        menuItemDebugStop.setOnAction(e -> debugController().stop());
        menuItemToggleBreakpoint = new MenuItem();
        menuItemToggleBreakpoint.setOnAction(e -> debugController().toggleBreakpointAtCaret());
        int index = menuItemEjecutar != null ? menuCompilacion.getItems().indexOf(menuItemEjecutar) + 1
            : menuCompilacion.getItems().size();
        menuCompilacion.getItems().addAll(index, List.of(new SeparatorMenuItem(),
            menuItemDebugStart, menuItemDebugStop, menuItemToggleBreakpoint));
    }

    private void openProblem(Problem problem) {
        openFileFromExplorer(problem.file());
        Platform.runLater(() -> {
            if (editOptionsController.goToLine(tabPane, problem.line())) {
                UserActionMonitor.goToLineExecuted(problem.line());
            }
        });
    }

    private void navigateToFileLineFromConsole() {
        if (consoleOutputArea == null) return;

        String clickedLine = getCurrentConsoleLine(consoleOutputArea);
        FileLineLocation target = parseConsoleFileLine(clickedLine);
        if (target == null) return;

        openFileFromExplorer(target.file);
        Platform.runLater(() -> {
            if (editOptionsController.goToLine(tabPane, target.line)) {
                UserActionMonitor.goToLineExecuted(target.line);
            }
        });
    }

    private String getCurrentConsoleLine(StyleClassedTextArea area) {
        String text = area.getText();
        if (text == null || text.isEmpty()) return null;

        int caret = Math.max(0, Math.min(area.getCaretPosition(), text.length()));
        int start = (caret <= 0) ? 0 : text.lastIndexOf('\n', caret - 1) + 1;
        int end = text.indexOf('\n', caret);
        if (end < 0) end = text.length();
        return text.substring(start, end).trim();
    }

    private FileLineLocation parseConsoleFileLine(String lineText) {
        if (lineText == null || lineText.isEmpty()) return null;

        CompilationDiagnosticParserService.DiagnosticLocation location =
            compilationDiagnosticParserService.parseConsoleFileLine(lineText, this::resolveConsoleFileReference);
        if (location == null) {
            location = compilationDiagnosticParserService.parseCompilerDiagnosticLocation(null, lineText, this::resolveConsoleFileReference);
        }
        if (location == null) return null;
        return new FileLineLocation(location.getFile(), location.getLine());
    }

    private File resolveConsoleFileReference(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) return null;

        File direct = new File(rawPath);
        if (direct.isAbsolute()) {
            return direct;
        }

        if (currentProjectDir != null) {
            File fromProject = new File(currentProjectDir, rawPath);
            if (fromProject.exists()) return fromProject;
        }

        Tab selectedTab = fxUtils.getSelectedTab(tabPane);
        File selectedFile = selectedTab != null ? tabFileMap.get(selectedTab) : null;
        if (selectedFile != null && selectedFile.getParentFile() != null) {
            File fromActiveDir = new File(selectedFile.getParentFile(), rawPath);
            if (fromActiveDir.exists()) return fromActiveDir;
        }

        return direct;
    }

    private static final class FileLineLocation {
        private final File file;
        private final int line;
        private final boolean warning;

        private FileLineLocation(File file, int line) {
            this(file, line, false);
        }

        private FileLineLocation(File file, int line, boolean warning) {
            this.file = file;
            this.line = line;
            this.warning = warning;
        }
    }

    private static final class CompileLineDiagnostics {
        private final Set<Integer> errors = new HashSet<>();
        private final Set<Integer> warnings = new HashSet<>();
        private final Map<Integer, Set<String>> messages = new HashMap<>();

        private void addMessage(int line, String message) {
            if (message == null || message.isBlank()) return;
            messages.computeIfAbsent(line, k -> new java.util.LinkedHashSet<>()).add(message.trim());
        }

        /** Mensajes de cada linea, uno por renglon y sin repetir. */
        private Map<Integer, String> messagesByLine() {
            Map<Integer, String> joined = new HashMap<>();
            messages.forEach((line, texts) -> joined.put(line, String.join("\n", texts)));
            return joined;
        }
    }

    /**
     * El panel solo puede ofrecer las acciones si el binario de opencode esta instalado: el
     * proveedor real arranca {@code opencode serve} en el primer envio, no al abrir el IDE.
     */
    /** Recarga los ajustes de IA desde su fichero y reconstruye el proveedor. */
    private void initAiFromSettings() {
        if (aiService == null) {
            return;
        }
        try {
            aiSettings = new AiSettingsRepository().load();
            aiPromptBuilder = new AiPromptBuilder(aiSettings);
            aiService.useProvider(new OpenCodeProvider(new OpenCodeServerBridge(aiSettings)));
            if (aiChatController != null) {
                aiChatController.setSettings(aiSettings);
            }
            applyAiAvailability();
        } catch (Exception e) {
            AppLogger.error("MainController", "Error en initAiFromSettings", e);
        }
    }

    private void applyAiAvailability() {
        if (menuAi == null) {
            return;
        }
        OpenCodeRuntime runtime = new OpenCodeRuntime(aiSettings);
        boolean available = runtime.isAvailable();
        if (menuItemAiExplainError != null) menuItemAiExplainError.setDisable(!available);
        if (menuItemAiExplainSelection != null) menuItemAiExplainSelection.setDisable(!available);
        if (aiChatController != null) {
            aiChatController.setRuntime(runtime);
            if (!available) {
                String hint = runtime.unavailableReason();
                if (hint != null && bundle != null) {
                    aiChatController.showNotice(hint);
                }
            }
        }
    }

    /** Manda a la IA el log de compilacion actual como contexto. */
    @FXML
    private void onAiExplainError() {
        String log = consoleOutputArea != null ? consoleOutputArea.getText() : null;
        if (log == null || log.isBlank()) {
            notifyAiNoContext("ai.chat.noBuildLog", "La consola está vacía: compila antes de pedir la explicación.");
            return;
        }
        submitAiPrompt(log, null);
    }

    /** Manda a la IA la seleccion del editor como contexto. */
    @FXML
    private void onAiExplainSelection() {
        CodeArea area = fxUtils.getCurrentCodeArea(tabPane);
        String selection = area != null ? area.getSelectedText() : null;
        if (selection == null || selection.isBlank()) {
            notifyAiNoContext("ai.chat.noSelection", "Selecciona el código que quieres explicar.");
            return;
        }
        submitAiPrompt(null, selection);
    }

    /** Enfoca el panel de IA y explica por que no hay nada que enviar. */
    private void notifyAiNoContext(String key, String fallback) {
        if (!focusAiPanel()) {
            return;
        }
        String message = bundle != null && bundle.containsKey(key) ? bundle.getString(key) : fallback;
        aiChatController.showNotice(message);
    }

    /**
     * Envia una peticion ya construida al panel. Solo el controlador lee el CodeArea y la
     * consola: el servicio no debe saber de donde sale el contexto.
     */
    private void submitAiPrompt(String buildLog, String selection) {
        if (aiChatController == null || aiPromptBuilder == null) {
            return;
        }
        if (!focusAiPanel()) {
            return;
        }
        AiPromptBuilder.Context context = new AiPromptBuilder.Context(
                currentAiFileName(), selection, buildLog, aiToolchainLabel(), aiPlatformLabel());
        String prompt = buildLog != null && !buildLog.isBlank()
                ? aiPromptBuilder.explainCompilationError(context, null)
                : aiPromptBuilder.explainSelection(context, null);
        if (prompt == null || prompt.isBlank()) {
            return;
        }
        aiChatController.submitPrompt(prompt);
    }

    private String currentAiFileName() {
        Tab selected = fxUtils.getSelectedTab(tabPane);
        File file = selected != null ? tabFileMap.get(selected) : null;
        return file != null ? file.getName() : null;
    }

    /** Toolchain configurada para el proyecto: lo que de verdad produjo el log. */
    private String aiToolchainLabel() {
        if (configModel == null) {
            return null;
        }
        String compiler = configModel.getCompiladorSeleccionado();
        String profile = configModel.getZ88dkProfile();
        if (profile == null || profile.isBlank() || ConfigModel.Z88DK_PROFILE_SPECTRUM.equals(profile)) {
            return compiler;
        }
        return compiler != null && !compiler.isBlank() ? compiler + "-" + profile : profile;
    }

    private String aiPlatformLabel() {
        // Reutiliza la deteccion ya hecha al abrir el proyecto: recorrer el arbol de ficheros
        // en cada peticion seria caro y el resultado no cambia.
        return lastDetectedPlatform != null && !lastDetectedPlatform.isBlank()
                ? lastDetectedPlatform
                : null;
    }

    /**
     * Abre el TUI de opencode en la terminal integrada. No pasa por AiService a
     * proposito: es el segundo canal del documento y es codigo de terminal, no HTTP.
     */
    @FXML
    private void onAiOpenTerminal() {
        if (terminalController == null) {
            return;
        }
        Optional<Path> executable = new OpenCodeRuntime(aiSettings).resolveExecutable();
        if (executable.isEmpty()) {
            terminalController.appendConsoleOutput(
                    msg("main.opencode.missing", "opencode no está instalado. Usa el menú IA para ver cómo instalarlo."), consoleOutputArea);
            return;
        }
        terminalController.executeCommandInTerminal(executable.get().toString());
        if (outputTabPane != null && tabTerminal != null) {
            outputTabPane.getSelectionModel().select(tabTerminal);
        }
        terminalController.requestTerminalFocus();
    }

    /** Muestra el panel. Devuelve false si el panel no esta disponible. */
    private boolean focusAiPanel() {
        if (aiChatAnchor == null || aiChatController == null) {
            return false;
        }
        if (aiTab != null && aiTab.getTabPane() != null) {
            aiTab.getTabPane().getSelectionModel().select(aiTab);
        }
        aiChatAnchor.requestFocus();
        return true;
    }

    /** Textos de la IA: menu y panel, que se painted aparte del resto de la ventana. */
    private void applyAiTexts() {
        if (bundle == null) return;
        if (menuAi != null) menuAi.setText(bundle.getString("menu.ai"));
        if (menuItemAiExplainError != null) menuItemAiExplainError.setText(bundle.getString("menu.ai.explainError"));
        if (menuItemAiExplainSelection != null) menuItemAiExplainSelection.setText(bundle.getString("menu.ai.explainSelection"));
        if (menuItemAiOpenTerminal != null) menuItemAiOpenTerminal.setText(bundle.getString("menu.ai.openTerminal"));
        if (aiTab != null) aiTab.setText(bundle.getString("ai.chat.tab"));
        applyAiAvailability();
        if (aiChatController != null) {
            aiChatController.applyTexts();
        }
    }

    /**
     * Textos de menús, pestañas laterales y paneles que el FXML trae en español. Se llama al
     * arrancar y en cada cambio de idioma.
     */
    private void applyMenuAndPanelTexts() {
        if (menuItemCompilarYEjecutar != null) menuItemCompilarYEjecutar.setText(msg("button.compileAndRun", "Compilar y ejecutar"));
        if (menuItemGoToDefinition != null) menuItemGoToDefinition.setText(msg("menu.goto.definition", "Ir a definición"));
        if (menuItemGoToSymbol != null) menuItemGoToSymbol.setText(msg("menu.edit.goToSymbol", "Ir a símbolo del archivo..."));
        if (menuItemGoToBracket != null) menuItemGoToBracket.setText(msg("menu.edit.goToBracket", "Ir al corchete pareja"));
        if (menuItemNavigateBack != null) menuItemNavigateBack.setText(msg("menu.edit.navigateBack", "Ir atrás"));
        if (menuItemNavigateForward != null) menuItemNavigateForward.setText(msg("menu.edit.navigateForward", "Ir adelante"));
        if (menuMultiSelection != null) menuMultiSelection.setText(msg("menu.edit.multiSelection", "Selección múltiple"));
        if (menuItemJumpNextWord != null) menuItemJumpNextWord.setText(msg("menu.edit.jumpNextWord", "Ir a la siguiente aparición de la palabra"));
        if (menuItemJumpPreviousWord != null) menuItemJumpPreviousWord.setText(msg("menu.edit.jumpPreviousWord", "Ir a la aparición anterior de la palabra"));
        if (menuItemSelectNextOccurrence != null) menuItemSelectNextOccurrence.setText(msg("menu.edit.selectNextOccurrence", "Añadir siguiente ocurrencia"));
        if (menuItemSelectAllOccurrences != null) menuItemSelectAllOccurrences.setText(msg("menu.edit.selectAllOccurrences", "Seleccionar todas las ocurrencias"));
        if (menuItemColumnSelectionHint != null) menuItemColumnSelectionHint.setText(msg("menu.edit.columnSelectionHint", "Selección en columna: Alt+arrastrar o Ctrl+Alt+Shift+flechas"));
        if (menuBookmarks != null) menuBookmarks.setText(msg("menu.edit.bookmarks", "Marcadores"));
        if (menuItemToggleBookmark != null) menuItemToggleBookmark.setText(msg("menu.edit.bookmarks.toggle", "Poner/quitar marcador"));
        if (menuItemNextBookmark != null) menuItemNextBookmark.setText(msg("menu.edit.bookmarks.next", "Siguiente marcador"));
        if (menuItemPreviousBookmark != null) menuItemPreviousBookmark.setText(msg("menu.edit.bookmarks.previous", "Marcador anterior"));
        if (menuItemToggleComment != null) menuItemToggleComment.setText(msg("menu.edit.toggleComment", "Comentar/descomentar líneas"));
        if (menuItemExpandSelection != null) menuItemExpandSelection.setText(msg("menu.edit.expandSelection", "Ampliar selección"));
        if (menuItemShrinkSelection != null) menuItemShrinkSelection.setText(msg("menu.edit.shrinkSelection", "Reducir selección"));
        if (menuTransform != null) menuTransform.setText(msg("menu.edit.transform", "Transformar"));
        if (menuItemUpperCase != null) menuItemUpperCase.setText(msg("menu.edit.transform.upper", "A mayúsculas"));
        if (menuItemLowerCase != null) menuItemLowerCase.setText(msg("menu.edit.transform.lower", "A minúsculas"));
        if (menuItemSortLines != null) menuItemSortLines.setText(msg("menu.edit.transform.sort", "Ordenar líneas"));
        if (menuItemSortLinesDesc != null) menuItemSortLinesDesc.setText(msg("menu.edit.transform.sortDesc", "Ordenar líneas (descendente)"));
        if (menuItemJoinLines != null) menuItemJoinLines.setText(msg("menu.edit.transform.join", "Unir líneas"));
        if (menuItemTrimWhitespace != null) menuItemTrimWhitespace.setText(msg("menu.edit.transform.trim", "Quitar espacios al final de las líneas"));
        if (menuItemSplitEditor != null) menuItemSplitEditor.setText(msg("menu.edit.splitEditor", "Dividir vista de editor"));
        if (menuFolding         != null) menuFolding.setText(msg("menu.edit.folding", "Plegado de código"));
        if (menuItemFoldBlock   != null) menuItemFoldBlock.setText(msg("menu.edit.foldBlock", "Plegar bloque"));
        if (menuItemUnfoldBlock != null) menuItemUnfoldBlock.setText(msg("menu.edit.unfoldBlock", "Desplegar bloque"));
        if (menuItemGameBoyAudioEditor != null) menuItemGameBoyAudioEditor.setText(msg("menu.tools.audioEditor", "Editor de audio"));
        if (menuItemProjectStats != null) menuItemProjectStats.setText(msg("main.stats.title", "Estadísticas del proyecto"));
        if (menuItemBasicDialect != null) menuItemBasicDialect.setText(msg("menu.tools.basicDialect", "Dialecto BASIC..."));
        if (sidebarProjectTab   != null) sidebarProjectTab.setText(msg("sidebar.project", "Proyecto"));
        if (sidebarStructureTab != null) sidebarStructureTab.setText(msg("sidebar.structure", "Estructura"));
        if (sidebarTodoTab      != null) sidebarTodoTab.setText(msg("sidebar.todo", "Tareas"));
        if (btnClearConsole     != null) btnClearConsole.setTooltip(new Tooltip(msg("tooltip.console.clear", "Limpiar consola")));
        if (btnCopyConsole      != null) btnCopyConsole.setTooltip(new Tooltip(msg("tooltip.console.copy", "Copiar consola")));
        if (btnClearMonitor     != null) btnClearMonitor.setTooltip(new Tooltip(msg("tooltip.monitor.clear", "Limpiar monitor")));
        if (structureViewController != null) structureViewController.setRefreshTooltip(msg("tooltip.structure.refresh", "Actualizar estructura"));
        if (todoViewController  != null) todoViewController.setFilterPrompt(msg("todo.filter.prompt", "Filtrar..."));
    }

    private void applyBundleToUI() {
        if (bundle == null) return;
        applyAiTexts();

        if (btnCompilar         != null) btnCompilar.setTooltip(new Tooltip(bundle.getString("button.compile")));
        if (btnCancelarCompilacion != null) btnCancelarCompilacion.setTooltip(new Tooltip(bundle.getString("button.cancelCompile")));
        if (btnEjecutar         != null) btnEjecutar.setTooltip(new Tooltip(bundle.getString("button.run")));
        if (btnNuevo            != null) btnNuevo.setTooltip(new Tooltip(bundle.getString("button.new")));
        if (btnOpen             != null) btnOpen.setTooltip(new Tooltip(bundle.getString("button.open")));
        if (btnSave             != null) btnSave.setTooltip(new Tooltip(bundle.getString("button.save")));
        if (btnClose            != null) btnClose.setTooltip(new Tooltip(bundle.getString("button.close")));
        if (btnConfig           != null) btnConfig.setTooltip(new Tooltip(bundle.getString("button.config")));
        if (btnNuevoProyecto    != null) btnNuevoProyecto.setTooltip(new Tooltip(bundle.getString("button.newProject")));
        if (btnAbrirProyecto    != null) btnAbrirProyecto.setTooltip(new Tooltip(bundle.getString("button.openProject")));
        if (btnFind             != null) btnFind.setTooltip(new Tooltip(bundle.getString("tooltip.find.file")));
        if (btnFindProject      != null) btnFindProject.setTooltip(new Tooltip(bundle.getString("tooltip.find.project")));
        if (btnManual           != null) btnManual.setTooltip(new Tooltip(bundle.getString("tooltip.manual.open")));
        if (btnUndo             != null) btnUndo.setTooltip(new Tooltip(bundle.getString("button.undo")));
        if (btnRedo             != null) btnRedo.setTooltip(new Tooltip(bundle.getString("button.redo")));
        if (btnCut              != null) btnCut.setTooltip(new Tooltip(bundle.getString("button.cut")));
        if (btnCopy             != null) btnCopy.setTooltip(new Tooltip(bundle.getString("button.copy")));
        if (btnPaste            != null) btnPaste.setTooltip(new Tooltip(bundle.getString("button.paste")));
        if (btnConsoleTop       != null) btnConsoleTop.setTooltip(new Tooltip(bundle.getString("tooltip.console.top")));
        if (btnConsoleBottom    != null) btnConsoleBottom.setTooltip(new Tooltip(bundle.getString("tooltip.console.bottom")));
        if (btnTerminalRestart  != null) btnTerminalRestart.setTooltip(new Tooltip(msg("tooltip.terminal.restart", "Reiniciar terminal")));
        if (btnTerminalClear    != null) btnTerminalClear.setTooltip(new Tooltip(msg("tooltip.terminal.clear", "Limpiar terminal")));
        updateCompileStatusUI();

        if (menuArchivo         != null) menuArchivo.setText(bundle.getString("menu.file"));
        if (menuCompilacion     != null) menuCompilacion.setText(bundle.getString("menu.project"));
        if (menuEdicion         != null) menuEdicion.setText(bundle.getString("menu.edit"));
        if (menuRefactor        != null) menuRefactor.setText(bundle.getString("menu.refactor"));
        if (menuHerramientas    != null) menuHerramientas.setText(bundle.getString("menu.tools"));
        if (menuGit             != null) menuGit.setText(bundle.getString("menu.git"));
        if (menuAyuda           != null) menuAyuda.setText(bundle.getString("menu.help"));
        if (menuItemNuevoProyecto != null) menuItemNuevoProyecto.setText(bundle.getString("button.newProject"));
        if (menuItemAbrirProyecto != null) menuItemAbrirProyecto.setText(bundle.getString("button.openProject"));
        if (menuItemNuevo       != null) menuItemNuevo.setText(bundle.getString("button.new"));
        if (menuItemNuevoPlantilla != null) menuItemNuevoPlantilla.setText(bundle.getString("menu.file.newFromTemplate"));
        if (menuItemAbrir       != null) menuItemAbrir.setText(bundle.getString("button.open"));
        if (menuItemGuardar     != null) menuItemGuardar.setText(bundle.getString("button.save"));
        if (menuItemGuardarComo != null) menuItemGuardarComo.setText(bundle.getString("button.saveAs"));
        if (menuItemCerrar      != null) menuItemCerrar.setText(bundle.getString("button.close"));
        if (menuItemConfig      != null) menuItemConfig.setText(bundle.getString("button.config"));
        if (menuItemSalir       != null) menuItemSalir.setText(bundle.getString("menu.exit"));
        if (menuItemCompilar    != null) menuItemCompilar.setText(bundle.getString("button.compile"));
        if (menuItemEjecutar    != null) menuItemEjecutar.setText(bundle.getString("button.run"));
        if (menuItemExportAtr   != null) menuItemExportAtr.setText(bundle.getString("menu.export.atr"));
        if (menuItemExportXex   != null) menuItemExportXex.setText(bundle.getString("menu.export.xex"));
        if (menuItemDeshacer    != null) menuItemDeshacer.setText(bundle.getString("button.undo"));
        if (menuItemRehacer     != null) menuItemRehacer.setText(bundle.getString("button.redo"));
        if (menuItemCortar      != null) menuItemCortar.setText(bundle.getString("button.cut"));
        if (menuItemCopiar      != null) menuItemCopiar.setText(bundle.getString("button.copy"));
        if (menuItemPegar       != null) menuItemPegar.setText(bundle.getString("button.paste"));
        if (menuItemRename      != null) menuItemRename.setText(bundle.getString("menu.rename"));
        if (menuItemRenameSymbol != null) menuItemRenameSymbol.setText(bundle.getString("menu.rename.symbol"));
        if (menuItemExtractConstant != null) menuItemExtractConstant.setText(bundle.getString("menu.refactor.extractConstant"));
        if (menuItemExtractFunction != null) menuItemExtractFunction.setText(bundle.getString("menu.refactor.extractFunction"));
        if (menuItemTileEditor  != null) menuItemTileEditor.setText(bundle.getString("menu.tools.tileEditor"));
        applyMenuAndPanelTexts();
        if (menuItemPngToC  != null) menuItemPngToC.setText(bundle.getString("menu.tools.pngToC"));
        if (menuItemGitHubRepos != null) menuItemGitHubRepos.setText(bundle.getString("menu.tools.githubRepos"));
        if (menuItemGitPanel    != null) menuItemGitPanel.setText(bundle.getString("menu.git.panel"));
        if (gitSidebarTab       != null) gitSidebarTab.setText(msg("git.panel.title", "Git"));
        if (lblGitBranch        != null) lblGitBranch.setTooltip(new Tooltip(msg("tooltip.git.openPanel", "Abrir panel Git")));
        if (menuItemViewDiff    != null) menuItemViewDiff.setText(bundle.getString("menu.git.viewDiff"));
        if (menuItemShareToGithub != null) menuItemShareToGithub.setText(bundle.getString("menu.git.share"));
        if (menuItemPublishRelease != null) menuItemPublishRelease.setText(bundle.containsKey("menu.git.release") ? bundle.getString("menu.git.release") : "Publicar release...");
        if (menuItemIssues != null) menuItemIssues.setText(bundle.containsKey("menu.git.issues") ? bundle.getString("menu.git.issues") : "Issues...");
        if (btnGit              != null) btnGit.setTooltip(new Tooltip(msg("tooltip.git.openPanel", "Abrir panel Git")));
        if (menuItemGoToLine    != null) menuItemGoToLine.setText(bundle.getString("menu.goto.line"));
        if (menuItemFind        != null) menuItemFind.setText(bundle.getString("menu.find.file"));
        if (menuItemFindProject != null) menuItemFindProject.setText(bundle.getString("menu.find.project"));
        if (menuSnippets          != null) menuSnippets.setText(bundle.getString("menu.edit.snippets"));
        if (menuItemInsertSnippet != null) menuItemInsertSnippet.setText(bundle.getString("menu.edit.snippets.insert"));
        if (menuItemManageSnippets != null) menuItemManageSnippets.setText(bundle.getString("menu.edit.snippets.manage"));
        if (menuItemManual      != null) menuItemManual.setText(bundle.getString("menu.help.manual"));
        if (menuItemKeyboardShortcuts != null) menuItemKeyboardShortcuts.setText(bundle.getString("menu.help.keyboardShortcuts"));
        if (menuItemBasicManual != null) menuItemBasicManual.setText(bundle.getString("menu.help.basicManual"));
        if (menuItemGbdkDocs    != null) menuItemGbdkDocs.setText(bundle.getString("menu.help.gbdkDocs"));
        if (menuItemZ88dkDocs   != null) menuItemZ88dkDocs.setText(bundle.getString("menu.help.z88dkDocs"));
        if (menuItemCc65Docs    != null) menuItemCc65Docs.setText(bundle.getString("menu.help.cc65Docs"));
        if (menuItemOpenMsxDocs != null) menuItemOpenMsxDocs.setText(bundle.getString("menu.help.openMsxDocs"));
        if (menuItemMesenDocs   != null) menuItemMesenDocs.setText(bundle.getString("menu.help.mesenDocs"));
        if (menuItemPluginManual != null) menuItemPluginManual.setText(bundle.getString("menu.help.pluginsManual"));
        if (menuItemLicenses    != null) menuItemLicenses.setText(bundle.getString("menu.help.licenses"));
        if (menuItemCreditos    != null) menuItemCreditos.setText(bundle.getString("menu.help.credits"));
        
        if (lblFooter != null) {
            lblFooter.setText(msg("footer.copyright", "Desarrollado por Andres Gimenez © 2025") + " - v" + AppInfo.getVersion());
        }

        updateOutputTabsI18n();
        refreshRecentMenus();
        refreshViewMenuLabels();
        applyDiagnosticLegendI18n();
        applyMenuAccelerators();
        applyShortcutTooltips();
        refreshHomeTabLanguage();
    }

    private void updateOutputTabsI18n() {
        if (outputTabPane == null) return;
        if (problemsPanel != null) problemsPanel.refreshTexts();
        if (debugController != null) debugController.refreshTexts();
        if (menuItemDebugStart != null) menuItemDebugStart.setText(msg("debug.menu.start", "Depurar"));
        if (menuItemDebugStop != null) menuItemDebugStop.setText(msg("debug.menu.stop", "Detener depuración"));
        if (menuItemToggleBreakpoint != null) {
            menuItemToggleBreakpoint.setText(msg("debug.menu.breakpoint", "Poner/quitar breakpoint"));
        }
        if (tabConsola != null) {
            tabConsola.setText(msg("tab.console", "Consola"));
        } else if (outputTabPane.getTabs().size() > 0) {
            outputTabPane.getTabs().get(0).setText(msg("tab.console", "Consola"));
        }
        if (tabMonitor != null) {
            tabMonitor.setText(msg("tab.monitor", "Monitor"));
        } else if (outputTabPane.getTabs().size() > 1) {
            outputTabPane.getTabs().get(1).setText(msg("tab.monitor", "Monitor"));
        }
        if (tabTerminal != null) {
            tabTerminal.setText(msg("tab.terminal", "Terminal"));
        } else if (outputTabPane.getTabs().size() > 2) {
            outputTabPane.getTabs().get(2).setText(msg("tab.terminal", "Terminal"));
        }
    }

    private void buildViewMenu() {
        if (menuVer == null) {
            return;
        }
        menuVerMenus   = new Menu();
        menuVerToolbar = new Menu();
        menuVerBottom  = new Menu();
        buildViewMenuMenus();
        buildViewMenuToolbar();
        buildViewMenuBottomTabs();
        viewWordWrapItem = new CheckMenuItem();
        addViewToggle("word_wrap", viewWordWrapItem, this::applyWordWrap, null, false);
        viewIndentGuidesItem = new CheckMenuItem();
        addViewToggle("indent_guides", viewIndentGuidesItem, this::applyEditorGuides, null, true);
        viewWhitespaceItem = new CheckMenuItem();
        addViewToggle("show_whitespace", viewWhitespaceItem, this::applyEditorGuides, null, false);
        viewOccurrencesItem = new CheckMenuItem();
        addViewToggle("highlight_occurrences", viewOccurrencesItem, this::applyEditorGuides, null, true);
        viewZoomInItem = new MenuItem();
        viewZoomOutItem = new MenuItem();
        viewZoomResetItem = new MenuItem();
        viewZoomInItem.setOnAction(e -> changeEditorZoom(10));
        viewZoomOutItem.setOnAction(e -> changeEditorZoom(-10));
        viewZoomResetItem.setOnAction(e -> resetEditorZoom());
        menuVer.getItems().addAll(viewWordWrapItem, viewIndentGuidesItem, viewWhitespaceItem, viewOccurrencesItem);
        menuVer.getItems().add(new SeparatorMenuItem());
        menuVer.getItems().addAll(viewZoomInItem, viewZoomOutItem, viewZoomResetItem);
        menuVer.getItems().add(new SeparatorMenuItem());
        menuVer.getItems().addAll(menuVerMenus, menuVerToolbar, menuVerBottom);
        refreshViewMenuLabels();
    }

    private CheckMenuItem addViewToggle(String configKey, CheckMenuItem item, Runnable apply, Runnable reflow) {
        return addViewToggle(configKey, item, apply, reflow, true);
    }

    private CheckMenuItem addViewToggle(String configKey, CheckMenuItem item, Runnable apply,
                                        Runnable reflow, boolean defaultSelected) {
        boolean selected = Boolean.parseBoolean(configModel.getConfigProperty(configKey, Boolean.toString(defaultSelected)));
        item.setSelected(selected);
        item.selectedProperty().addListener((obs, oldV, newV) -> {
            configModel.setConfigProperty(configKey, Boolean.toString(newV));
            configRepository.save(userConfigFile, configModel.toProperties());
            apply.run();
            if (reflow != null) {
                reflow.run();
            }
        });
        apply.run();
        if (reflow != null) {
            reflow.run();
        }
        return item;
    }

    private void buildViewMenuMenus() {
        List<ViewMenuEntry> entries = List.of(
            new ViewMenuEntry("view.menu.archivo",      menuArchivo,     new CheckMenuItem(menuText(menuArchivo))),
            new ViewMenuEntry("view.menu.compilacion",  menuCompilacion, new CheckMenuItem(menuText(menuCompilacion))),
            new ViewMenuEntry("view.menu.edicion",      menuEdicion,     new CheckMenuItem(menuText(menuEdicion))),
            new ViewMenuEntry("view.menu.herramientas", menuHerramientas,new CheckMenuItem(menuText(menuHerramientas))),
            new ViewMenuEntry("view.menu.ai",           menuAi,          new CheckMenuItem(menuText(menuAi))),
            new ViewMenuEntry("view.menu.git",          menuGit,         new CheckMenuItem(menuText(menuGit))),
            new ViewMenuEntry("view.menu.ayuda",        menuAyuda,       new CheckMenuItem(menuText(menuAyuda)))
        );
        for (ViewMenuEntry entry : entries) {
            viewMenuEntries.add(entry);
            addViewToggle(entry.configKey(), entry.item(), () -> {
                if (entry.menu() != null) {
                    boolean visible = entry.item().isSelected();
                    entry.menu().setVisible(visible);
                }
            }, null);
            menuVerMenus.getItems().add(entry.item());
        }
    }

    private void buildViewMenuToolbar() {
        List<ViewButtonEntry> entries = List.of(
            new ViewButtonEntry("view.btn.nuevoProyecto",       btnNuevoProyecto,       "button.newProject",     new CheckMenuItem(tooltipText(btnNuevoProyecto))),
            new ViewButtonEntry("view.btn.abrirProyecto",       btnAbrirProyecto,       "button.openProject",    new CheckMenuItem(tooltipText(btnAbrirProyecto))),
            new ViewButtonEntry("view.btn.nuevo",               btnNuevo,               "button.new",            new CheckMenuItem(tooltipText(btnNuevo))),
            new ViewButtonEntry("view.btn.save",                btnSave,                "button.save",           new CheckMenuItem(tooltipText(btnSave))),
            new ViewButtonEntry("view.btn.close",               btnClose,               "button.close",          new CheckMenuItem(tooltipText(btnClose))),
            new ViewButtonEntry("view.btn.undo",                btnUndo,                "button.undo",           new CheckMenuItem(tooltipText(btnUndo))),
            new ViewButtonEntry("view.btn.redo",                btnRedo,                "button.redo",           new CheckMenuItem(tooltipText(btnRedo))),
            new ViewButtonEntry("view.btn.find",                btnFind,                "tooltip.find.file",     new CheckMenuItem(tooltipText(btnFind))),
            new ViewButtonEntry("view.btn.findProject",         btnFindProject,         "tooltip.find.project",  new CheckMenuItem(tooltipText(btnFindProject))),
            new ViewButtonEntry("view.btn.cut",                 btnCut,                 "button.cut",            new CheckMenuItem(tooltipText(btnCut))),
            new ViewButtonEntry("view.btn.copy",                btnCopy,                "button.copy",           new CheckMenuItem(tooltipText(btnCopy))),
            new ViewButtonEntry("view.btn.paste",               btnPaste,               "button.paste",          new CheckMenuItem(tooltipText(btnPaste))),
            new ViewButtonEntry("view.btn.compilar",            btnCompilar,            "button.compile",        new CheckMenuItem(tooltipText(btnCompilar))),
            new ViewButtonEntry("view.btn.cancelarCompilacion", btnCancelarCompilacion, "button.cancelCompile",  new CheckMenuItem(tooltipText(btnCancelarCompilacion))),
            new ViewButtonEntry("view.btn.ejecutar",            btnEjecutar,            "button.run",            new CheckMenuItem(tooltipText(btnEjecutar))),
            new ViewButtonEntry("view.btn.config",              btnConfig,              "button.config",         new CheckMenuItem(tooltipText(btnConfig))),
            new ViewButtonEntry("view.btn.manual",              btnManual,              "tooltip.manual.open",   new CheckMenuItem(tooltipText(btnManual))),
            new ViewButtonEntry("view.btn.git",                 btnGit,                 "tooltip.git.openPanel", new CheckMenuItem(tooltipText(btnGit)))
        );
        for (ViewButtonEntry entry : entries) {
            viewButtonEntries.add(entry);
            addViewToggle(entry.configKey(), entry.item(), this::applyToolbarButtons, this::applyToolbarSeparators);
            menuVerToolbar.getItems().add(entry.item());
        }
    }

    private void buildViewMenuBottomTabs() {
        viewPanelBottomItem  = new CheckMenuItem();
        viewTabConsoleItem   = new CheckMenuItem();
        viewTabMonitorItem   = new CheckMenuItem();
        viewTabTerminalItem  = new CheckMenuItem();
        viewTabProblemsItem  = new CheckMenuItem();
        if (problemsPanel == null) {
            problemsPanel = new ProblemsPanel(problemsService, this::msg, this::openProblem);
        }

        addViewToggle(VIEW_PANEL_BOTTOM_KEY, viewPanelBottomItem, this::applyBottomPanel, null);
        addViewToggle("view.tab.console",  viewTabConsoleItem,  this::applyOutputTabs, null);
        addViewToggle("view.tab.problems", viewTabProblemsItem, this::applyOutputTabs, null);
        addViewToggle("view.tab.monitor",  viewTabMonitorItem,  this::applyOutputTabs, null);
        addViewToggle("view.tab.terminal", viewTabTerminalItem, this::applyOutputTabs, null);

        menuVerBottom.getItems().add(viewPanelBottomItem);
        menuVerBottom.getItems().add(new SeparatorMenuItem());
        menuVerBottom.getItems().add(viewTabConsoleItem);
        menuVerBottom.getItems().add(viewTabProblemsItem);
        menuVerBottom.getItems().add(viewTabMonitorItem);
        menuVerBottom.getItems().add(viewTabTerminalItem);
    }

    private void applyToolbarButtons() {
        for (ViewButtonEntry entry : viewButtonEntries) {
            boolean visible = entry.item().isSelected();
            entry.button().setVisible(visible);
            entry.button().setManaged(visible);
        }
    }

    private void applyToolbarSeparators() {
        if (toolBar == null) {
            return;
        }
        ObservableList<Node> items = toolBar.getItems();
        for (int i = 0; i < items.size(); i++) {
            Node node = items.get(i);
            if (node instanceof Separator) {
                boolean visible = hasVisibleToolbarItemBefore(items, i) && hasVisibleToolbarItemAfter(items, i);
                node.setVisible(visible);
                node.setManaged(visible);
            }
        }
    }

    private boolean hasVisibleToolbarItemBefore(ObservableList<Node> items, int index) {
        for (int i = 0; i < index; i++) {
            if (isToolbarItemVisible(items.get(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasVisibleToolbarItemAfter(ObservableList<Node> items, int index) {
        for (int i = index + 1; i < items.size(); i++) {
            if (isToolbarItemVisible(items.get(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean isToolbarItemVisible(Node node) {
        return node != null && !(node instanceof Separator) && node.isVisible() && node.isManaged();
    }

    private void applyOutputTabs() {
        if (outputTabPane == null || tabConsola == null || tabMonitor == null || tabTerminal == null) {
            return;
        }
        List<Tab> visible = new ArrayList<>();
        if (viewTabConsoleItem.isSelected())  visible.add(tabConsola);
        if (viewTabProblemsItem.isSelected() && problemsPanel != null) visible.add(problemsPanel.tab());
        if (viewTabMonitorItem.isSelected())  visible.add(tabMonitor);
        if (viewTabTerminalItem.isSelected()) visible.add(tabTerminal);
        if (debugTabShown && debugController != null) visible.add(debugController.tab());
        outputTabPane.getTabs().setAll(visible);
        applyBottomPanel();
    }

    private void applyWordWrap() {
        if (viewWordWrapItem != null && viewWordWrapItem.isSelected() != configModel.isWordWrap()) {
            viewWordWrapItem.setSelected(configModel.isWordWrap());
        }
        fxUtils.applyWordWrap(tabPane);
        fxUtils.applyWordWrap(secondaryTabPane);
    }

    /** Regla, guias de sangria y espacios en blanco: editores y casillas del menu Ver. */
    private void applyEditorGuides() {
        if (viewIndentGuidesItem != null && viewIndentGuidesItem.isSelected() != configModel.isIndentGuides()) {
            viewIndentGuidesItem.setSelected(configModel.isIndentGuides());
        }
        if (viewWhitespaceItem != null && viewWhitespaceItem.isSelected() != configModel.isShowWhitespace()) {
            viewWhitespaceItem.setSelected(configModel.isShowWhitespace());
        }
        if (viewOccurrencesItem != null && viewOccurrencesItem.isSelected() != configModel.isHighlightOccurrences()) {
            viewOccurrencesItem.setSelected(configModel.isHighlightOccurrences());
        }
        fxUtils.applyEditorGuides(tabPane, secondaryTabPane);
    }

    private void toggleWordWrap() {
        if (viewWordWrapItem != null) {
            viewWordWrapItem.fire();
            return;
        }
        boolean next = !configModel.isWordWrap();
        configModel.setWordWrap(next);
        configRepository.save(userConfigFile, configModel.toProperties());
        applyWordWrap();
    }

    private void changeEditorZoom(int delta) {
        setEditorZoom(configModel.getEditorZoom() + delta);
    }

    private void resetEditorZoom() {
        setEditorZoom(ConfigModel.EDITOR_ZOOM_DEFAULT);
    }

    private void setEditorZoom(int zoom) {
        int normalized = ConfigModel.normalizeEditorZoom(zoom);
        if (normalized == configModel.getEditorZoom()) {
            return;
        }
        configModel.setEditorZoom(normalized);
        configRepository.save(userConfigFile, configModel.toProperties());
        applyEditorZoom();
    }

    private void applyEditorZoom() {
        applyEditorThemeToOpenTabs();
    }

    private void applyBottomPanel() {
        if (outputContainer == null || editorOutputSplitPane == null) {
            return;
        }
        boolean panelOn  = viewPanelBottomItem.isSelected();
        boolean anyTab   = viewTabConsoleItem.isSelected()
                        || viewTabProblemsItem.isSelected()
                        || viewTabMonitorItem.isSelected()
                        || viewTabTerminalItem.isSelected();
        boolean showTabs = panelOn && anyTab;

        viewTabConsoleItem.setDisable(!panelOn);
        viewTabProblemsItem.setDisable(!panelOn);
        viewTabMonitorItem.setDisable(!panelOn);
        viewTabTerminalItem.setDisable(!panelOn);

        outputTabPane.setVisible(showTabs);
        outputTabPane.setManaged(showTabs);

        ObservableList<Node> splitItems = editorOutputSplitPane.getItems();
        if (!panelOn && splitItems.contains(outputContainer)) {
            splitItems.remove(outputContainer);
        } else if (panelOn && !splitItems.contains(outputContainer)) {
            splitItems.add(outputContainer);
            Platform.runLater(() -> editorOutputSplitPane.setDividerPositions(0.72));
        }
        if (panelOn) {
            outputContainer.setMinHeight(showTabs ? 120 : 32);
            outputContainer.setPrefHeight(showTabs ? 220 : 32);
        }
    }

    private void refreshViewMenuLabels() {
        if (menuVer == null) {
            return;
        }
        menuVer.setText(msg("menu.view", "Ver"));
        if (menuVerMenus != null) {
            menuVerMenus.setText(msg("menu.view.menus", "Menú de la ventana"));
        }
        if (menuVerToolbar != null) {
            menuVerToolbar.setText(msg("menu.view.toolbar", "Barra de herramientas"));
        }
        if (menuVerBottom != null) {
            menuVerBottom.setText(msg("menu.view.bottom", "Panel inferior"));
        }
        if (viewWordWrapItem != null) {
            viewWordWrapItem.setText(msg("menu.view.wordWrap", "Ajustar líneas al ancho del editor"));
        }
        if (viewIndentGuidesItem != null) {
            viewIndentGuidesItem.setText(msg("config.appearance.indent_guides", "Mostrar guías de sangría"));
        }
        if (viewOccurrencesItem != null) {
            viewOccurrencesItem.setText(msg("config.appearance.highlight_occurrences", "Resaltar las apariciones de la palabra del cursor"));
        }
        if (viewWhitespaceItem != null) {
            viewWhitespaceItem.setText(msg("config.appearance.show_whitespace", "Mostrar espacios en blanco"));
        }
        if (viewZoomInItem != null) {
            viewZoomInItem.setText(msg("menu.view.zoomIn", "Aumentar zoom del editor"));
        }
        if (viewZoomOutItem != null) {
            viewZoomOutItem.setText(msg("menu.view.zoomOut", "Reducir zoom del editor"));
        }
        if (viewZoomResetItem != null) {
            viewZoomResetItem.setText(msg("menu.view.zoomReset", "Restablecer zoom del editor"));
        }
        for (ViewMenuEntry entry : viewMenuEntries) {
            if (entry.item() != null) {
                entry.item().setText(menuText(entry.menu()));
            }
        }
        for (ViewButtonEntry entry : viewButtonEntries) {
            if (entry.item() != null) {
                entry.item().setText(msg(entry.bundleKey(), tooltipText(entry.button())));
            }
        }
        if (viewPanelBottomItem != null) {
            viewPanelBottomItem.setText(msg("menu.view.bottomPanel", "Mostrar panel inferior"));
        }
        if (viewTabConsoleItem != null) {
            viewTabConsoleItem.setText(msg("tab.console", "Consola"));
        }
        if (viewTabMonitorItem != null) {
            viewTabMonitorItem.setText(msg("tab.monitor", "Monitor"));
        }
        if (viewTabProblemsItem != null) {
            viewTabProblemsItem.setText(msg("tab.problems", "Problemas"));
        }
        if (viewTabTerminalItem != null) {
            viewTabTerminalItem.setText(msg("tab.terminal", "Terminal"));
        }
    }

    private String menuText(Menu menu) {
        if (menu != null && menu.getText() != null && !menu.getText().isBlank()) {
            return menu.getText();
        }
        return "?";
    }

    private String tooltipText(Button button) {
        Tooltip tooltip = button != null ? button.getTooltip() : null;
        if (tooltip != null && tooltip.getText() != null && !tooltip.getText().isBlank()) {
            return tooltip.getText();
        }
        return button != null && button.getId() != null ? button.getId() : "";
    }

    private void setupRecentMenus() {
        if (menuArchivo == null || menuRecentes != null) {
            return;
        }

        menuRecentes = new Menu();
        menuRecentFiles = new Menu();
        menuRecentProjects = new Menu();
        menuClearRecentFiles = new MenuItem();
        menuClearRecentProjects = new MenuItem();

        menuClearRecentFiles.setOnAction(e -> clearRecentFiles());
        menuClearRecentProjects.setOnAction(e -> clearRecentProjects());

        menuRecentes.getItems().add(menuRecentProjects);
        menuRecentes.getItems().add(menuRecentFiles);

        if (!menuArchivo.getItems().contains(menuRecentes)) {
            // Buscamos un separador para insertar antes o al final si no hay
            int insertIndex = -1;
            for (int i = 0; i < menuArchivo.getItems().size(); i++) {
                if (menuArchivo.getItems().get(i) instanceof javafx.scene.control.SeparatorMenuItem) {
                    insertIndex = i + 1; // Después del primer separador ("Abrir proyecto" / "Abrir")
                    break;
                }
            }
            if (insertIndex == -1) insertIndex = Math.min(2, menuArchivo.getItems().size());
            menuArchivo.getItems().add(insertIndex, menuRecentes);
            menuArchivo.getItems().add(insertIndex + 1, new javafx.scene.control.SeparatorMenuItem());
        }
    }

    private void refreshRecentMenus() {
        if (menuRecentes == null) {
            return;
        }

        String recentLabel = msg("menu.recent", "Recientes");
        String recentFilesLabel = msg("menu.recent.files", "Archivos recientes");
        String recentProjectsLabel = msg("menu.recent.projects", "Proyectos recientes");
        String emptyLabel = msg("menu.recent.empty", "Vacío");
        String clearFilesLabel = msg("menu.recent.clearFiles", "Limpiar archivos recientes");
        String clearProjectsLabel = msg("menu.recent.clearProjects", "Limpiar proyectos recientes");

        menuRecentes.setText(recentLabel);
        menuRecentProjects.setText(recentProjectsLabel);
        menuRecentFiles.setText(recentFilesLabel);
        menuClearRecentFiles.setText(clearFilesLabel);
        menuClearRecentProjects.setText(clearProjectsLabel);

        populateRecentMenu(menuRecentFiles, loadRecentEntries(RECENT_FILES_PROPERTY, false), emptyLabel, this::openRecentFile);
        populateRecentMenu(menuRecentProjects, loadRecentEntries(RECENT_PROJECTS_PROPERTY, true), emptyLabel, this::openRecentProject);
    }

    private void populateRecentMenu(Menu menu, List<File> entries, String emptyLabel, java.util.function.Consumer<File> action) {
        if (menu == null) return;

        menu.getItems().clear();
        if (entries == null || entries.isEmpty()) {
            MenuItem emptyItem = new MenuItem(emptyLabel);
            emptyItem.setDisable(true);
            menu.getItems().add(emptyItem);
            return;
        }

        for (File entry : entries) {
            if (entry == null) continue;
            MenuItem item = new MenuItem(formatRecentEntryLabel(entry));
            item.setOnAction(e -> action.accept(entry));
            menu.getItems().add(item);
        }

        menu.getItems().add(new javafx.scene.control.SeparatorMenuItem());
        MenuItem clearItem = menu == menuRecentFiles ? menuClearRecentFiles : menuClearRecentProjects;
        if (clearItem != null) {
            menu.getItems().add(clearItem);
        }
    }

    private String formatRecentEntryLabel(File entry) {
        if (entry == null) return "";
        String name = entry.getName();
        String parent = entry.getParent();
        if (parent == null || parent.isBlank()) {
            return name;
        }
        return name + " — " + parent;
    }

    private List<File> loadRecentEntries(String propertyKey, boolean directoryOnly) {
        String raw = configModel.getConfigProperty(propertyKey, "");
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }

        List<File> entries = new ArrayList<>();
        String[] tokens = raw.split("\\R");
        for (String token : tokens) {
            if (token == null) continue;
            String path = token.trim();
            if (path.isEmpty()) continue;

            File candidate = new File(path).getAbsoluteFile();
            if (directoryOnly) {
                if (!candidate.exists() || !candidate.isDirectory()) continue;
            } else {
                if (!candidate.exists() || !candidate.isFile()) continue;
            }

            if (!containsFile(entries, candidate)) {
                entries.add(candidate);
            }
        }

        return entries;
    }

    private void rememberRecentFile(File file) {
        updateRecentEntries(RECENT_FILES_PROPERTY, file, false);
        if (file != null && file.getParentFile() != null) {
            setLastDirectory(LAST_OPEN_FILE_DIR_PROPERTY, file.getParentFile());
        }
    }

    private void rememberRecentProject(File projectDir) {
        updateRecentEntries(RECENT_PROJECTS_PROPERTY, projectDir, true);
        if (projectDir != null) {
            setLastDirectory(LAST_OPEN_PROJECT_DIR_PROPERTY, projectDir);
        }
    }

    private void clearRecentFiles() {
        configModel.setConfigProperty(RECENT_FILES_PROPERTY, "");
        configRepository.save(userConfigFile, configModel.toProperties());
        refreshRecentMenus();
    }

    private void removeRecentEntry(String propertyKey, File entry, boolean directoryOnly) {
        if (entry == null) return;

        List<File> entries = new ArrayList<>(loadRecentEntries(propertyKey, directoryOnly));
        removeFile(entries, entry.getAbsoluteFile());
        configModel.setConfigProperty(propertyKey, joinRecentEntries(entries));
        configRepository.save(userConfigFile, configModel.toProperties());
        refreshRecentMenus();
    }

    private void clearRecentProjects() {
        configModel.setConfigProperty(RECENT_PROJECTS_PROPERTY, "");
        configRepository.save(userConfigFile, configModel.toProperties());
        refreshRecentMenus();
    }

    private void updateRecentEntries(String propertyKey, File entry, boolean directoryOnly) {
        if (entry == null) return;
        File normalizedEntry = entry.getAbsoluteFile();
        if (directoryOnly) {
            if (!normalizedEntry.exists() || !normalizedEntry.isDirectory()) return;
        } else {
            if (!normalizedEntry.exists() || !normalizedEntry.isFile()) return;
        }

        List<File> entries = new ArrayList<>(loadRecentEntries(propertyKey, directoryOnly));
        removeFile(entries, normalizedEntry);
        entries.add(0, normalizedEntry);
        while (entries.size() > MAX_RECENT_ITEMS) {
            entries.remove(entries.size() - 1);
        }

        configModel.setConfigProperty(propertyKey, joinRecentEntries(entries));
        configRepository.save(userConfigFile, configModel.toProperties());
        refreshRecentMenus();
    }

    private String joinRecentEntries(List<File> entries) {
        if (entries == null || entries.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        for (File entry : entries) {
            if (entry == null) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(entry.getAbsolutePath());
        }
        return sb.toString();
    }

    private void removeFile(List<File> entries, File target) {
        if (entries == null || entries.isEmpty() || target == null) return;
        entries.removeIf(entry -> sameFile(entry, target));
    }

    private boolean containsFile(List<File> entries, File target) {
        if (entries == null || entries.isEmpty() || target == null) return false;
        for (File entry : entries) {
            if (sameFile(entry, target)) {
                return true;
            }
        }
        return false;
    }

    private boolean sameFile(File left, File right) {
        if (left == null || right == null) return false;
        try {
            return left.getAbsoluteFile().toPath().normalize().equals(right.getAbsoluteFile().toPath().normalize());
        } catch (Exception ex) {
            return left.getAbsolutePath().equalsIgnoreCase(right.getAbsolutePath());
        }
    }

    private void setLastDirectory(String propertyKey, File directory) {
        if (directory == null || !directory.exists() || !directory.isDirectory()) return;
        configModel.setConfigProperty(propertyKey, directory.getAbsolutePath());
        configRepository.save(userConfigFile, configModel.toProperties());
    }

    private File resolveStoredDirectory(String propertyKey) {
        String path = configModel.getConfigProperty(propertyKey, "");
        if (path == null || path.isBlank()) {
            return null;
        }

        File dir = new File(path);
        return dir.exists() && dir.isDirectory() ? dir : null;
    }

    private File resolveInitialProjectDirectory() {
        File current = currentProjectDir;
        if (current != null && current.exists() && current.isDirectory()) {
            return current;
        }

        File storedProject = resolveStoredDirectory(LAST_OPEN_PROJECT_DIR_PROPERTY);
        if (storedProject != null) {
            return storedProject;
        }

        return resolveStoredDirectory(LAST_OPEN_FILE_DIR_PROPERTY);
    }

    private void restoreDialogDirectories() {
        File projectDir = resolveStoredDirectory(LAST_OPEN_PROJECT_DIR_PROPERTY);
        if (projectDir != null) {
            fileOptionsController.setDefaultOpenDirectory(projectDir);
            fileOptionsController.setDefaultSaveDirectory(projectDir);
            return;
        }

        File fileDir = resolveStoredDirectory(LAST_OPEN_FILE_DIR_PROPERTY);
        if (fileDir != null) {
            fileOptionsController.setDefaultOpenDirectory(fileDir);
            fileOptionsController.setDefaultSaveDirectory(fileDir);
        }
    }

    private void openRecentFile(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            showRecentItemMissing("FILE_OPEN", file, msg("menu.recent.files", "Archivos recientes"));
            removeRecentEntry(RECENT_FILES_PROPERTY, file, false);
            return;
        }

        openFileFromExplorer(file);
    }

    private void openRecentProject(File projectDir) {
        if (projectDir == null || !projectDir.exists() || !projectDir.isDirectory()) {
            showRecentItemMissing("PROJECT_OPEN", projectDir, msg("menu.recent.projects", "Proyectos recientes"));
            removeRecentEntry(RECENT_PROJECTS_PROPERTY, projectDir, true);
            return;
        }

        UserActionMonitor.projectOpened(projectDir.getAbsolutePath());
        setProyectoActual(projectDir);
        maybeApplyDetectedProfileForOpenedProject(projectDir);
    }

    private void showRecentItemMissing(String action, File file, String fallbackContext) {
        String path = file != null ? file.getAbsolutePath() : "(null)";
        UserActionMonitor.errorOccurred(action, "Recent item missing: " + path);

        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(msg("menu.recent.missingTitle", "Elemento no encontrado"));
        alert.setHeaderText(fallbackContext);
        alert.setContentText(msg("menu.recent.missingMessage", "El siguiente elemento no se ha podido encontrar y será eliminado de la lista:") + "\n\n" + path);
        alert.showAndWait();
    }

    private void applyDiagnosticLegendI18n() {
        if (bundle == null) return;

        Tooltip errorTip   = new Tooltip(bundle.getString("legend.tooltip.error"));
        Tooltip warningTip = new Tooltip(bundle.getString("legend.tooltip.warning"));

        final String errorColor   = "-fx-text-fill: #ff3b30; -fx-font-size: 13px; -fx-padding: 0 2 0 4;";
        final String warningColor = "-fx-text-fill: #e6ac00; -fx-font-size: 13px; -fx-padding: 0 2 0 4;";

        if (lblConsoleDotError != null) {
            lblConsoleDotError.setStyle(errorColor);
            lblConsoleDotError.setTooltip(errorTip);
        }
        if (lblConsoleDotWarning != null) {
            lblConsoleDotWarning.setStyle(warningColor);
            lblConsoleDotWarning.setTooltip(warningTip);
        }
        if (lblMonitorDotError != null) {
            lblMonitorDotError.setStyle(errorColor);
            lblMonitorDotError.setTooltip(errorTip);
        }
        if (lblMonitorDotWarning != null) {
            lblMonitorDotWarning.setStyle(warningColor);
            lblMonitorDotWarning.setTooltip(warningTip);
        }

        if (lblConsoleLegendError != null) {
            lblConsoleLegendError.setText(bundle.getString("legend.error"));
            lblConsoleLegendError.setTooltip(errorTip);
        }
        if (lblConsoleLegendWarning != null) {
            lblConsoleLegendWarning.setText(bundle.getString("legend.warning"));
            lblConsoleLegendWarning.setTooltip(warningTip);
        }
        if (lblMonitorLegendError != null) {
            lblMonitorLegendError.setText(bundle.getString("legend.error"));
            lblMonitorLegendError.setTooltip(errorTip);
        }
        if (lblMonitorLegendWarning != null) {
            lblMonitorLegendWarning.setText(bundle.getString("legend.warning"));
            lblMonitorLegendWarning.setTooltip(warningTip);
        }
    }

    /** Página de inicio nativa (sin WebView): textos traducidos, novedades y recientes clicables. */
    private javafx.scene.Node buildHomeView() {
        HomeReleaseNotesService.ReleaseNotes notes = homeReleaseNotesService.load(
            Path.of(System.getProperty("user.dir")),
            msg("home.whatsNew.fallback", "No hay changelog disponible para esta versión.")
        );

        String sourceText = notes.fromChangelog()
            ? msg("home.whatsNew.source.changelog", "Fuente: CHANGELOG.md")
                + (notes.changelogSection() != null && !notes.changelogSection().isBlank() ? " (" + notes.changelogSection() + ")" : "")
            : msg("home.whatsNew.source.fallback", "Fuente: contenido integrado");

        List<String> releaseItems = new ArrayList<>();
        if (notes.items() != null) {
            for (String item : notes.items()) {
                if (item != null && !item.isBlank()) releaseItems.add(item);
            }
        }
        if (releaseItems.isEmpty()) {
            releaseItems.add(msg("home.whatsNew.fallback", "No hay changelog disponible para esta versión."));
        }

        HomeView.Content content = new HomeView.Content(
            msg("home.welcomeTitle", "Bienvenido a Samaruc"),
            msg("home.welcomeText", ""),
            msg("home.shortcutsTitle", "Atajos"),
            List.of(
                msg("home.shortcut.newProject", "Ctrl+Shift+N - Nuevo proyecto"),
                msg("home.shortcut.openProject", "Ctrl+Shift+O - Abrir proyecto"),
                msg("home.shortcut.findFile", "Ctrl+F - Buscar en archivo"),
                msg("home.shortcut.findProject", "Ctrl+H / Ctrl+Shift+F - Buscar en proyecto")
            ),
            msg("home.whatsNewTitle", "Novedades de la versión"),
            msg("home.versionTitle", "Versión:") + " " + notes.version(),
            releaseItems,
            sourceText,
            msg("home.recentProjectsTitle", "Proyectos recientes"),
            homeRecentEntries(RECENT_PROJECTS_PROPERTY, true),
            msg("home.recentFilesTitle", "Archivos recientes"),
            homeRecentEntries(RECENT_FILES_PROPERTY, false),
            msg("menu.recent.empty", "Vacío"),
            msg("home.toolchainsTitle", "Toolchains recomendadas"),
            List.of(
                new HomeView.Link(msg("home.toolchain.z88dk", "Z88DK"), "https://www.z88dk.org/site/download"),
                new HomeView.Link(msg("home.toolchain.gbdk", "GBDK-2020"), "https://gbdk.org/")
            ),
            msg("home.noShowAgain", "No mostrar esta página al arrancar"),
            configModel.isShowHomeOnStartup()
        );

        return HomeView.build(content, new HomeView.Actions() {
            @Override
            public void openProject(File projectDir) {
                openRecentProject(projectDir);
            }

            @Override
            public void openFile(File file) {
                openRecentFile(file);
            }

            @Override
            public void openUrl(String url) {
                openInSystemBrowser(url);
            }

            @Override
            public void setShowOnStartup(boolean show) {
                configModel.setShowHomeOnStartup(show);
                persistSessionState(); // Forzar guardado inmediato
                AppLogger.logConsole("HOME", msgFmt("main.log.homePreference", "Preferencia de inicio actualizada: {0}", String.valueOf(show)));
            }
        });
    }

    /** Hasta 5 recientes que siguen existiendo. */
    private List<File> homeRecentEntries(String propertyKey, boolean directoryOnly) {
        List<File> result = new ArrayList<>();
        List<File> entries = loadRecentEntries(propertyKey, directoryOnly);
        if (entries == null) return result;
        for (File file : entries) {
            if (file == null || !file.exists()) continue;
            result.add(file);
            if (result.size() >= 5) break;
        }
        return result;
    }

    private String getHomeTabTitle() {
        try {
            return bundle != null ? bundle.getString("tab.home") : "Home";
        } catch (Exception ex) {
            return "Home";
        }
    }

    private void refreshHomeTabLanguage() {
        if (tabPane == null) return;

        for (Tab tab : tabPane.getTabs()) {
            if (!HOME_TAB_ID.equals(tab.getId())) continue;
            try {
                tab.setContent(buildHomeView());
                tab.setText(getHomeTabTitle());
            } catch (Exception ex) {
                AppLogger.error("MainController", "Error en refreshHomeTabLanguage", ex);
            }
            return;
        }
    }

    private void applyEditorAppearanceToOpenTabs() {
        applyEditorThemeToOpenTabs();
    }

    /**
     * Mapea un id de modo al valor de apariencia legacy usado por
     * {@code applyApplicationAppearance} para elegir la hoja del shell:
     * los modos de base clara usan {@code app.css} (classic) y el resto
     * {@code app-dark.css}.
     */
    private String themeToShellAppearance(String themeId) {
        EditorTheme theme = themeService.getThemeOrDefault(themeId);
        return theme != null && !theme.isDarkBase()
            ? ConfigModel.EDITOR_APPEARANCE_CLASSIC
            : ConfigModel.EDITOR_APPEARANCE_MODERN_DARK;
    }

    private void applyEditorThemeToOpenTabs(String themeId) {
        EditorTheme theme = themeService.getThemeOrDefault(themeId);
        String generatedCss = ThemeCssGenerator.generateCss(theme, configModel.getEditorZoom());
        applyGeneratedCssToPane(tabPane, generatedCss);
        applyGeneratedCssToPane(secondaryTabPane, generatedCss);
    }

    private void applyGeneratedCssToPane(TabPane pane, String generatedCss) {
        if (pane == null) return;
        for (Tab tab : pane.getTabs()) {
            CodeArea codeArea = fxUtils.getCodeArea(tab);
            if (codeArea != null) {
                fxUtils.applyGeneratedEditorTheme(codeArea, generatedCss);
            }
        }
    }

    private void applyEditorThemeToOpenTabs() {
        String activeThemeId = themeService.resolveActiveThemeId(configModel);
        applyEditorThemeToOpenTabs(activeThemeId);
    }

    private void applyApplicationAppearance(Scene scene, String appearance) {
        AppTheme.apply(scene, appearance);
    }



    /** Abre la URL en el navegador del sistema, en segundo plano; los fallos salen en la consola. */
    private void openInSystemBrowser(String url) {
        SystemBrowser.open(url, ex -> AppLogger.logConsole("HOME",
            msgFmt("main.log.urlError", "Error al abrir la URL externa {0}: {1}", url, String.valueOf(ex.getMessage()))));
    }

    private void updateCompileStatusUI() {
        if (lblCompileStatus == null || bundle == null) return;

        boolean running = buildController.isCompilationRunning();
        String textKey;
        String cssClass;

        if (running) {
            textKey = "status.compile.running";
            cssClass = "compile-status-running";
        } else if (lastCompilationHasErrors) {
            textKey = "status.compile.error";
            cssClass = "compile-status-error";
        } else if (lastCompilationHasWarnings) {
            textKey = "status.compile.warning";
            cssClass = "compile-status-warning";
        } else {
            textKey = "status.compile.idle";
            cssClass = "compile-status-idle";
        }

        lblCompileStatus.setText(bundle.getString(textKey));
        lblCompileStatus.getStyleClass().removeAll(
            "compile-status-idle",
            "compile-status-running",
            "compile-status-error",
            "compile-status-warning"
        );
        lblCompileStatus.getStyleClass().add(cssClass);

        if (progressCompile != null) {
            progressCompile.setVisible(running);
            progressCompile.setManaged(running);
        }
    }

    // ---------------------------------------------------------------------
    // Paleta de comandos (Ctrl+Shift+P) y apertura rápida (Ctrl+P)
    // ---------------------------------------------------------------------

    private void showCommandPalette() {
        Stage stage = getStage();
        if (stage == null || tabPane == null) return;

        List<CommandPalette.Entry> commands = new ArrayList<>();
        String h = msg("palette.hint", null);

        commands.add(new CommandPalette.Entry(msg("menu.file.newFromTemplate", "Nuevo archivo desde plantilla"), h, () -> onNuevoArchivoDesdePlantilla(null)));
        commands.add(new CommandPalette.Entry(msg("button.new", "Nuevo"), h, () -> onNewTab(null)));
        commands.add(new CommandPalette.Entry(msg("button.open", "Abrir"), h, () -> onOpenFile(null)));
        commands.add(new CommandPalette.Entry(msg("button.save", "Guardar"), h, () -> onSaveFile(null)));
        commands.add(new CommandPalette.Entry(msg("button.saveAll", "Guardar todo"), h, () -> onSaveAllFiles(null)));
        commands.add(new CommandPalette.Entry(msg("button.saveAs", "Guardar como"), h, () -> onSaveAsFile(null)));
        commands.add(new CommandPalette.Entry(msg("button.close", "Cerrar"), h, () -> onCloseFile(null)));
        commands.add(new CommandPalette.Entry(msg("button.newProject", "Nuevo Proyecto"), h, () -> onNuevoProyecto(null)));
        commands.add(new CommandPalette.Entry(msg("button.openProject", "Abrir Proyecto"), h, () -> onAbrirProyecto(null)));

        commands.add(new CommandPalette.Entry(msg("button.undo", "Deshacer"), h, () -> onUndo(null)));
        commands.add(new CommandPalette.Entry(msg("button.redo", "Rehacer"), h, () -> onRedo(null)));
        commands.add(new CommandPalette.Entry(msg("button.cut", "Cortar"), h, () -> onCut(null)));
        commands.add(new CommandPalette.Entry(msg("button.copy", "Copiar"), h, () -> onCopy(null)));
        commands.add(new CommandPalette.Entry(msg("button.paste", "Pegar"), h, () -> onPaste(null)));
        commands.add(new CommandPalette.Entry(msg("menu.goto.line", "Ir a la linea"), h, () -> onGoToLine(null)));
        commands.add(new CommandPalette.Entry(msg("menu.find.file", "Buscar en archivo"), h, () -> onFindInFile(null)));
        commands.add(new CommandPalette.Entry(msg("menu.find.project", "Buscar en proyecto"), h, () -> onFindInProject(null)));
        commands.add(new CommandPalette.Entry(msg("menu.goto.definition", "Ir a definición"), h, () -> onGoToDefinition(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.goToSymbol", "Ir a símbolo del archivo..."), h, () -> onGoToSymbol(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.goToBracket", "Ir al corchete pareja"), h, () -> onGoToBracket(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.navigateBack", "Ir atrás"), h, () -> onNavigateBack(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.navigateForward", "Ir adelante"), h, () -> onNavigateForward(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.jumpNextWord", "Ir a la siguiente aparición de la palabra"), h, () -> onJumpNextWord(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.jumpPreviousWord", "Ir a la aparición anterior de la palabra"), h, () -> onJumpPreviousWord(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.selectNextOccurrence", "Añadir siguiente ocurrencia"), h, () -> onSelectNextOccurrence(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.selectAllOccurrences", "Seleccionar todas las ocurrencias"), h, () -> onSelectAllOccurrences(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.bookmarks.toggle", "Poner/quitar marcador"), h, () -> onToggleBookmark(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.bookmarks.next", "Siguiente marcador"), h, () -> onNextBookmark(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.bookmarks.previous", "Marcador anterior"), h, () -> onPreviousBookmark(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.toggleComment", "Comentar/descomentar líneas"), h, () -> onToggleComment(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.expandSelection", "Ampliar selección"), h, () -> onExpandSelection(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.shrinkSelection", "Reducir selección"), h, () -> onShrinkSelection(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.transform.upper", "A mayúsculas"), h, () -> onUpperCase(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.transform.lower", "A minúsculas"), h, () -> onLowerCase(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.transform.sort", "Ordenar líneas"), h, () -> onSortLines(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.transform.sortDesc", "Ordenar líneas (descendente)"), h, () -> onSortLinesDescending(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.transform.join", "Unir líneas"), h, () -> onJoinLines(null)));
        commands.add(new CommandPalette.Entry(msg("menu.edit.transform.trim", "Quitar espacios al final de las líneas"), h, () -> onTrimTrailingWhitespace(null)));
        commands.add(new CommandPalette.Entry(msg("button.compile", "Compilar"), h, () -> onCompilar(null)));
        commands.add(new CommandPalette.Entry(msg("button.compileAndRun", "Compilar y ejecutar"), h, () -> onCompilarYEjecutar(null)));
        commands.add(new CommandPalette.Entry(msg("button.run", "Ejecutar"), h, () -> onEjecutar(null)));
        commands.add(new CommandPalette.Entry(msg("menu.tools.tileEditor", "Editor de Sprites"), h, () -> onOpenTileEditor(null)));
        commands.add(new CommandPalette.Entry(msg("menu.tools.tilemapEditor", "Editor de Mapas de Tiles"), h, () -> onOpenTilemapEditor(null)));
        commands.add(new CommandPalette.Entry(msg("menu.tools.zxScreenEditor", "Editor de Pantalla ZX"), h, () -> onOpenZxScreenEditor(null)));
        commands.add(new CommandPalette.Entry(msg("menu.tools.pngToC", "Convertir PNG a C"), h, () -> onOpenPngToCConverter(null)));
        commands.add(new CommandPalette.Entry(msg("menu.tools.githubRepos", "Repositorios de GitHub"), h, () -> onOpenGitHubRepoBrowser(null)));
        commands.add(new CommandPalette.Entry(msg("menu.recent.files", "Archivos recientes"), h, this::showRecentFilesInPalette));
        commands.add(new CommandPalette.Entry(msg("menu.help.manual", "Manual"), h, () -> onOpenManual()));
        commands.add(new CommandPalette.Entry(msg("menu.help.keyboardShortcuts", "Atajos de teclado"), h, () -> onOpenKeyboardShortcuts()));
        commands.add(new CommandPalette.Entry(msg("menu.help.basicManual", "Manual de BASIC"), h, () -> onOpenBasicManual()));
        commands.add(new CommandPalette.Entry(msg("menu.help.gbdkDocs", "Documentación GBDK"), h, () -> onOpenGbdkDocs()));
        commands.add(new CommandPalette.Entry(msg("menu.help.z88dkDocs", "Documentación Z88DK"), h, () -> onOpenZ88dkDocs()));
        commands.add(new CommandPalette.Entry(msg("menu.help.cc65Docs", "Documentación CC65"), h, () -> onOpenCc65Docs()));
        commands.add(new CommandPalette.Entry(msg("menu.help.openMsxDocs", "Documentación openMSX"), h, () -> onOpenOpenMsxDocs()));
        commands.add(new CommandPalette.Entry(msg("menu.help.mesenDocs", "Documentación Mesen"), h, () -> onOpenMesenDocs()));
        commands.add(new CommandPalette.Entry(msg("menu.config", "Configuración"), h, () -> onOpenConfig(null)));

        String prompt = msg("palette.commands.prompt", "Escriba un comando...");
        CommandPalette.show(stage, activePaletteStylesheets(), prompt, commands);
    }

    private void showQuickOpen() {
        Stage stage = getStage();
        if (stage == null) return;

        if (currentProjectDir == null || !currentProjectDir.isDirectory()) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle(msg("palette.noProject.title", "Sin proyecto"));
            alert.setHeaderText(null);
            alert.setContentText(msg("palette.noProject.content", "Abre o crea un proyecto antes de usar la apertura rápida."));
            alert.showAndWait();
            return;
        }

        List<CommandPalette.Entry> files = new ArrayList<>();
        try (java.util.stream.Stream<java.nio.file.Path> stream = java.nio.file.Files.walk(currentProjectDir.toPath())) {
            stream.filter(java.nio.file.Files::isRegularFile)
                .filter(p -> isQuickOpenCandidate(p))
                .sorted()
                .forEach(p -> {
                    String rel = currentProjectDir.toPath().relativize(p).toString();
                    File f = p.toFile();
                    files.add(new CommandPalette.Entry(rel, null, () -> openFileFromExplorer(f, true)));
                });
        } catch (java.io.IOException ignored) {
        }

        String prompt = msg("palette.open.prompt", "Abrir archivo...");
        CommandPalette.show(stage, activePaletteStylesheets(), prompt, files);
    }

    private void showRecentFilesInPalette() {
        Stage stage = getStage();
        if (stage == null) return;
        String emptyLabel = msg("menu.recent.empty", "Vacío");
        List<File> recents = loadRecentEntries(RECENT_FILES_PROPERTY, false);
        List<CommandPalette.Entry> entries = new ArrayList<>();
        if (recents == null || recents.isEmpty()) {
            entries.add(new CommandPalette.Entry(emptyLabel, null, () -> { }));
        } else {
            for (File f : recents) {
                File target = f;
                entries.add(new CommandPalette.Entry(formatRecentEntryLabel(target), target.getParent(), () -> openRecentFile(target)));
            }
        }
        String prompt = msg("palette.recent.prompt", "Archivos recientes");
        CommandPalette.show(stage, activePaletteStylesheets(), prompt, entries);
    }

    private static boolean isQuickOpenCandidate(java.nio.file.Path p) {
        String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.startsWith(".")) return false;
        if (name.endsWith(".c") || name.endsWith(".h") || name.endsWith(".asm")
            || name.endsWith(".s") || name.endsWith(".md") || name.endsWith(".markdown")
            || name.endsWith(".txt") || name.equals("makefile") || name.endsWith(".mk")
            || name.endsWith(".cfg") || name.endsWith(".bas")) {
            return !name.equals("dependency-reduced-pom.xml");
        }
        return false;
    }

    private java.util.List<String> activePaletteStylesheets() {
        java.util.List<String> sheets = new ArrayList<>();
        Scene scene = tabPane != null ? tabPane.getScene() : null;
        if (scene != null) {
            for (String s : scene.getStylesheets()) {
                if (AppTheme.isThemeStylesheet(s)) {
                    sheets.add(s);
                }
            }
        }
        if (sheets.isEmpty()) {
            String appearance = configModel != null ? configModel.getEditorAppearance() : null;
            AppTheme.stylesheet(appearance).ifPresent(sheets::add);
        }
        return sheets;
    }

    private void registerGlobalShortcuts(Scene scene) {
        if (scene == null) return;

        scene.getAccelerators().put(ACCEL_COMMAND_PALETTE, this::showCommandPalette);
        scene.getAccelerators().put(ACCEL_QUICK_OPEN, this::showQuickOpen);

        scene.getAccelerators().put(ACCEL_NEW, () -> onNewTab(null));
        scene.getAccelerators().put(ACCEL_OPEN, () -> onOpenFile(null));
        scene.getAccelerators().put(ACCEL_NEW_PROJECT, () -> onNuevoProyecto(null));
        scene.getAccelerators().put(ACCEL_OPEN_PROJECT, () -> onAbrirProyecto(null));
        scene.getAccelerators().put(ACCEL_SAVE, () -> onSaveFile(null));
        scene.getAccelerators().put(ACCEL_SAVE_ALL, () -> onSaveAllFiles(null));
        scene.getAccelerators().put(ACCEL_CLOSE, () -> onCloseFile(null));

        scene.getAccelerators().put(ACCEL_UNDO, () -> onUndo(null));
        scene.getAccelerators().put(ACCEL_REDO, () -> onRedo(null));
        scene.getAccelerators().put(ACCEL_CUT, () -> onCut(null));
        scene.getAccelerators().put(ACCEL_COPY, () -> onCopy(null));
        scene.getAccelerators().put(ACCEL_PASTE, () -> onPaste(null));
        scene.getAccelerators().put(ACCEL_SELECT_ALL, () -> onSelectAll(null));
        scene.getAccelerators().put(ACCEL_GOTO_LINE, () -> onGoToLine(null));

        scene.getAccelerators().put(ACCEL_FIND_FILE, () -> onFindInFile(null));
        scene.getAccelerators().put(ACCEL_FIND_PROJECT, () -> onFindInProject(null));
        scene.getAccelerators().put(ACCEL_FIND_PROJECT_ALT, () -> onFindInProject(null));

        scene.getAccelerators().put(ACCEL_MOVE_UP, () -> editOptionsController.moveLinesUp(tabPane));
        scene.getAccelerators().put(ACCEL_MOVE_DOWN, () -> editOptionsController.moveLinesDown(tabPane));
        scene.getAccelerators().put(ACCEL_TOGGLE_COMMENT, () -> onToggleComment(null));
        scene.getAccelerators().put(ACCEL_TOGGLE_COMMENT_ES, () -> onToggleComment(null));
        scene.getAccelerators().put(ACCEL_TOGGLE_COMMENT_NUMPAD, () -> onToggleComment(null));
        scene.getAccelerators().put(ACCEL_AUTO_COMPLETE, () -> editOptionsController.showAutoComplete(tabPane));
        scene.getAccelerators().put(ACCEL_FORMAT_CODE, () -> onFormatCode(null));
        scene.getAccelerators().put(ACCEL_WORD_WRAP, this::toggleWordWrap);
        scene.getAccelerators().put(ACCEL_ZOOM_IN, () -> changeEditorZoom(10));
        scene.getAccelerators().put(ACCEL_ZOOM_OUT, () -> changeEditorZoom(-10));
        scene.getAccelerators().put(ACCEL_ZOOM_RESET, this::resetEditorZoom);
        scene.getAccelerators().put(ACCEL_RENAME_SYMBOL, () -> onRenameSymbol(null));
        scene.getAccelerators().put(ACCEL_FOLD, () -> onFoldBlock(null));
        scene.getAccelerators().put(ACCEL_UNFOLD, () -> onUnfoldBlock(null));

        scene.getAccelerators().put(ACCEL_BUILD, () -> onCompilar(null));
        scene.getAccelerators().put(ACCEL_RUN, () -> onEjecutar(null));
        scene.getAccelerators().put(ACCEL_DEBUG, () -> debugController().start());
        scene.getAccelerators().put(ACCEL_DEBUG_STOP, () -> debugController().stop());
        scene.getAccelerators().put(ACCEL_DEBUG_CONTINUE, () -> debugController().resume());
        scene.getAccelerators().put(ACCEL_BREAKPOINT, () -> debugController().toggleBreakpointAtCaret());
        scene.getAccelerators().put(ACCEL_STEP_OVER, () -> debugController().stepOver());
        scene.getAccelerators().put(ACCEL_STEP_IN, () -> debugController().stepIn());
        scene.getAccelerators().put(ACCEL_STEP_OUT, () -> debugController().stepOut());
    }

    private void applyMenuAccelerators() {
        if (menuItemNuevoProyecto != null) menuItemNuevoProyecto.setAccelerator(ACCEL_NEW_PROJECT);
        if (menuItemAbrirProyecto != null) menuItemAbrirProyecto.setAccelerator(ACCEL_OPEN_PROJECT);
        if (menuItemNuevo       != null) menuItemNuevo.setAccelerator(ACCEL_NEW);
        if (menuItemAbrir       != null) menuItemAbrir.setAccelerator(ACCEL_OPEN);
        if (menuItemGuardar     != null) menuItemGuardar.setAccelerator(ACCEL_SAVE);
        if (menuItemGuardarTodo != null) menuItemGuardarTodo.setAccelerator(ACCEL_SAVE_ALL);
        if (menuItemCerrar      != null) menuItemCerrar.setAccelerator(ACCEL_CLOSE);
        if (menuItemDeshacer    != null) menuItemDeshacer.setAccelerator(ACCEL_UNDO);
        if (menuItemRehacer     != null) menuItemRehacer.setAccelerator(ACCEL_REDO);
        if (menuItemCortar      != null) menuItemCortar.setAccelerator(ACCEL_CUT);
        if (menuItemCopiar      != null) menuItemCopiar.setAccelerator(ACCEL_COPY);
        if (menuItemPegar       != null) menuItemPegar.setAccelerator(ACCEL_PASTE);
        if (menuItemGoToLine    != null) menuItemGoToLine.setAccelerator(ACCEL_GOTO_LINE);
        if (menuItemGoToSymbol != null) menuItemGoToSymbol.setAccelerator(ACCEL_GOTO_SYMBOL);
        if (menuItemGoToBracket != null) menuItemGoToBracket.setAccelerator(ACCEL_GOTO_BRACKET);
        if (menuItemNavigateBack != null) menuItemNavigateBack.setAccelerator(ACCEL_NAV_BACK);
        if (menuItemNavigateForward != null) menuItemNavigateForward.setAccelerator(ACCEL_NAV_FORWARD);
        if (menuItemJumpNextWord != null) menuItemJumpNextWord.setAccelerator(ACCEL_JUMP_NEXT_WORD);
        if (menuItemJumpPreviousWord != null) menuItemJumpPreviousWord.setAccelerator(ACCEL_JUMP_PREV_WORD);
        if (menuItemSelectNextOccurrence != null) menuItemSelectNextOccurrence.setAccelerator(ACCEL_NEXT_OCCURRENCE);
        if (menuItemSelectAllOccurrences != null) menuItemSelectAllOccurrences.setAccelerator(ACCEL_ALL_OCCURRENCES);
        if (menuItemToggleBookmark != null) menuItemToggleBookmark.setAccelerator(ACCEL_TOGGLE_BOOKMARK);
        if (menuItemNextBookmark != null) menuItemNextBookmark.setAccelerator(ACCEL_NEXT_BOOKMARK);
        if (menuItemPreviousBookmark != null) menuItemPreviousBookmark.setAccelerator(ACCEL_PREV_BOOKMARK);
        if (menuItemToggleComment != null) menuItemToggleComment.setAccelerator(ACCEL_TOGGLE_COMMENT);
        if (menuItemExpandSelection != null) menuItemExpandSelection.setAccelerator(ACCEL_EXPAND_SELECTION);
        if (menuItemShrinkSelection != null) menuItemShrinkSelection.setAccelerator(ACCEL_SHRINK_SELECTION);
        if (menuItemUpperCase != null) menuItemUpperCase.setAccelerator(ACCEL_UPPER_CASE);
        if (menuItemLowerCase != null) menuItemLowerCase.setAccelerator(ACCEL_LOWER_CASE);
        if (menuItemJoinLines != null) menuItemJoinLines.setAccelerator(ACCEL_JOIN_LINES);
        if (menuItemFind        != null) menuItemFind.setAccelerator(ACCEL_FIND_FILE);
        if (menuItemFindProject != null) menuItemFindProject.setAccelerator(ACCEL_FIND_PROJECT);
        if (viewWordWrapItem    != null) viewWordWrapItem.setAccelerator(ACCEL_WORD_WRAP);
        if (viewZoomInItem      != null) viewZoomInItem.setAccelerator(ACCEL_ZOOM_IN);
        if (viewZoomOutItem     != null) viewZoomOutItem.setAccelerator(ACCEL_ZOOM_OUT);
        if (viewZoomResetItem   != null) viewZoomResetItem.setAccelerator(ACCEL_ZOOM_RESET);
        if (menuItemCompilar    != null) menuItemCompilar.setAccelerator(ACCEL_BUILD);
        if (menuItemEjecutar    != null) menuItemEjecutar.setAccelerator(ACCEL_RUN);
        if (menuItemDebugStart  != null) menuItemDebugStart.setAccelerator(ACCEL_DEBUG);
        if (menuItemDebugStop   != null) menuItemDebugStop.setAccelerator(ACCEL_DEBUG_STOP);
        if (menuItemToggleBreakpoint != null) menuItemToggleBreakpoint.setAccelerator(ACCEL_BREAKPOINT);
    }

    private void applyShortcutTooltips() {
        if (bundle == null) return;

        if (btnNuevoProyecto != null) btnNuevoProyecto.setTooltip(new Tooltip(bundle.getString("button.newProject") + " (Ctrl+Shift+N)"));
        if (btnAbrirProyecto != null) btnAbrirProyecto.setTooltip(new Tooltip(bundle.getString("button.openProject") + " (Ctrl+Shift+O)"));
        if (btnNuevo       != null) btnNuevo.setTooltip(new Tooltip(bundle.getString("button.new") + " (Ctrl+N)"));
        if (btnSave        != null) btnSave.setTooltip(new Tooltip(bundle.getString("button.save") + " (Ctrl+S)"));
        if (btnClose       != null) btnClose.setTooltip(new Tooltip(bundle.getString("button.close") + " (Ctrl+W)"));
        if (btnUndo        != null) btnUndo.setTooltip(new Tooltip(bundle.getString("button.undo") + " (Ctrl+Z)"));
        if (btnRedo        != null) btnRedo.setTooltip(new Tooltip(bundle.getString("button.redo") + " (Ctrl+Y)"));
        if (btnCut         != null) btnCut.setTooltip(new Tooltip(bundle.getString("button.cut") + " (Ctrl+X)"));
        if (btnCopy        != null) btnCopy.setTooltip(new Tooltip(bundle.getString("button.copy") + " (Ctrl+C)"));
        if (btnPaste       != null) btnPaste.setTooltip(new Tooltip(bundle.getString("button.paste") + " (Ctrl+V)"));
        if (btnFind        != null) btnFind.setTooltip(new Tooltip(bundle.getString("tooltip.find.file") + " (Ctrl+F)"));
        if (btnFindProject != null) btnFindProject.setTooltip(new Tooltip(bundle.getString("tooltip.find.project")));
        if (btnCompilar    != null) btnCompilar.setTooltip(new Tooltip(bundle.getString("button.compile") + " (F5)"));
        if (btnEjecutar    != null) btnEjecutar.setTooltip(new Tooltip(bundle.getString("button.run") + " (F6)"));
    }

    /**
     * Maneja el clic en el label de estado de compilación para navegar al primer error
     */
    private void onCompileStatusLabelClicked() {
        // Solo navegar si hay errores
        if (!lastCompilationHasErrors) return;
        
        // Obtener archivo actual
        Tab selectedTab = fxUtils.getSelectedTab(tabPane);
        if (selectedTab == null) return;
        
        File currentFile = tabFileMap.get(selectedTab);
        if (currentFile == null) return;
        
        // Buscar diagnostics para el archivo actual
        CompileLineDiagnostics diags = compileDiagnosticsByFile.get(toFileKey(currentFile));
        if (diags == null || diags.errors.isEmpty()) return;
        
        // Encontrar la primera línea con error
        int firstErrorLine = diags.errors.stream()
            .mapToInt(Integer::intValue)
            .min()
            .orElse(-1);
        
        if (firstErrorLine > 0) {
            editOptionsController.goToLine(tabPane, firstErrorLine);
        }
    }

    /**
     * Obtiene el Stage principal de la aplicación
     * @return Stage principal
     */
    private Stage getStage() { return (Stage) tabPane.getScene().getWindow(); }
}
