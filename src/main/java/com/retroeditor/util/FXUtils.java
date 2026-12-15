package com.retroeditor.util;

import com.retroeditor.service.AppLogger;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.fxmisc.richtext.CodeArea;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.model.StyleSpan;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;
import org.fxmisc.richtext.model.TwoDimensional;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.model.EditorTheme;
import com.retroeditor.service.ExternalFileChangeService;
import com.retroeditor.service.SymbolBreadcrumbService;
import com.retroeditor.service.UserActionMonitor;
import com.retroeditor.service.syntax.SyntaxHighlighter;
import com.retroeditor.service.atari.basic.AtariBasicVariant;
import com.retroeditor.service.basic.BasicDialect;
import com.retroeditor.view.UIElements;

import javafx.geometry.Side;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

public class FXUtils {

    public static final String TAB_PROP_BASE_TITLE = "editor.baseTitle";
    public static final String TAB_PROP_FILE_ICON = "editor.fileIcon";
    public static final String TAB_PROP_BASIC_DIALECT = "editor.basicDialect";
    private static final String TAB_PROP_BASE_TEXT = "editor.baseText";
    private static final String TAB_PROP_CODE_AREA = "editor.codeArea";
    private static final String TAB_PROP_MARKDOWN_WEBVIEW = "editor.markdownWebView";
    private static final String TAB_PROP_MARKDOWN_PREVIEW = "editor.markdownPreviewVisible";
    private static final String TAB_PROP_DISK_FINGERPRINT = "editor.diskFingerprint";
    private static final String TAB_PROP_MINIMAP = "editor.minimap";
    private static final String TAB_PROP_PREVIEW = "editor.preview";
    private static final String TAB_PROP_CONTEXT_MENU = "editor.tabContextMenu";
    private static final String EDITOR_STYLESHEET_MODERN = "/css/c-syntax.css";
    private static final String EDITOR_STYLESHEET_CLASSIC = "/css/c-syntax-classic.css";

    private enum ProjectTemplate {
        EMPTY,
        SPECTRUM,
        SPECTRUM_SCREEN,
        SPECTRUM_BASIC,
        SPECTRUM_ASM,
        GAMEBOY,
        GAMEBOY_SPRITE,
        GAMEBOY_ASM,
        GITHUB,
        CPC,
        SMS,
        GAME_GEAR,
        MSX,
        NES,
        GCC,
        GCC_CALC,
        CC65,
        CC65_C64,
        ATARI_BASIC,
        ATARI_ASM,
        GENERIC,
        ASM,
        MAKEFILE
    }

    private static class ProjectCreationOptions {
        private final ProjectTemplate template;
        private final boolean createReadme;
        private final boolean createGitignore;
        private final AtariBasicVariant atariBasicVariant;

        private ProjectCreationOptions(ProjectTemplate template, boolean createReadme, boolean createGitignore) {
            this(template, createReadme, createGitignore, AtariBasicVariant.ATARI_BASIC);
        }

        private ProjectCreationOptions(ProjectTemplate template, boolean createReadme, boolean createGitignore,
                                       AtariBasicVariant atariBasicVariant) {
            this.template = template;
            this.createReadme = createReadme;
            this.createGitignore = createGitignore;
            this.atariBasicVariant = atariBasicVariant != null ? atariBasicVariant : AtariBasicVariant.ATARI_BASIC;
        }
    }

    private boolean lastProjectCreationCancelled = false;
    private ProjectTemplate lastCreatedProjectTemplate = null;
    private AtariBasicVariant lastCreatedAtariBasicVariant = AtariBasicVariant.ATARI_BASIC;
    private boolean lastCreateReadmeSelected = true;
    private boolean lastCreateGitignoreSelected = true;
    private String projectReadmeLanguage = "en";
    private String editorAppearance = ConfigModel.EDITOR_APPEARANCE_MODERN_DARK;
    private java.util.function.BiConsumer<String, CodeArea> doubleClickHandler;
    private java.util.function.Consumer<CodeArea> editorThemeApplier;
    private Label cursorStatusLabel;
    private com.retroeditor.model.ConfigModel configModel;
    private java.util.function.Supplier<EditorTheme> editorThemeSupplier;

    public void setEditorThemeSupplier(java.util.function.Supplier<EditorTheme> supplier) {
        this.editorThemeSupplier = supplier;
    }

    public void setCursorStatusLabel(Label label) {
        this.cursorStatusLabel = label;
    }

    public void setConfigModel(com.retroeditor.model.ConfigModel configModel) {
        this.configModel = configModel;
    }

    public void setTabPreview(Tab tab, boolean preview) {
        if (tab == null) return;
        tab.getProperties().put(TAB_PROP_PREVIEW, preview);
        boolean hasStyle = tab.getStyleClass().contains("tab-preview");
        if (preview && !hasStyle) {
            tab.getStyleClass().add("tab-preview");
        } else if (!preview && hasStyle) {
            tab.getStyleClass().remove("tab-preview");
        }
    }

    public boolean isTabPreview(Tab tab) {
        return tab != null && Boolean.TRUE.equals(tab.getProperties().get(TAB_PROP_PREVIEW));
    }

    private boolean isShowMinimap() {
        if (configModel == null) return true;
        try {
            return configModel.isShowMinimap();
        } catch (Exception ex) {
            return true;
        }
    }

    public void applyMinimapVisibility(TabPane pane) {
        if (pane == null) return;
        boolean visible = isShowMinimap();
        for (Tab tab : pane.getTabs()) {
            Object stored = tab.getProperties().get(TAB_PROP_MINIMAP);
            if (!(stored instanceof CodeMinimapPane minimap)) continue;
            minimap.setManaged(visible);
            minimap.setVisible(visible);
            if (visible) minimap.scheduleDraw();
        }
    }

    public void updateMinimapTheme(Tab tab, EditorTheme theme) {
        if (tab == null) return;
        Object stored = tab.getProperties().get(TAB_PROP_MINIMAP);
        if (stored instanceof CodeMinimapPane minimap) {
            minimap.setEditorTheme(theme);
        }
    }

    public void refreshMinimapThemes(TabPane... panes) {
        EditorTheme theme = editorThemeSupplier != null ? editorThemeSupplier.get() : null;
        if (panes == null) return;
        for (TabPane pane : panes) {
            if (pane == null) continue;
            for (Tab tab : pane.getTabs()) {
                updateMinimapTheme(tab, theme);
            }
        }
    }

    public interface TabContextActions {
        void close(Tab tab);
        void closeOthers(Tab tab);
        void closeRight(Tab tab);
        void copyPath(Tab tab);
        void reveal(Tab tab);
    }

    public record TabContextLabels(String close, String closeOthers, String closeRight,
                                   String copyPath, String reveal) {
    }

    public void installTabContextMenu(TabPane pane, TabContextActions actions,
                                      java.util.function.Supplier<TabContextLabels> labels) {
        if (pane == null || actions == null || labels == null) return;
        if (Boolean.TRUE.equals(pane.getProperties().get(TAB_PROP_CONTEXT_MENU))) return;
        pane.getProperties().put(TAB_PROP_CONTEXT_MENU, Boolean.TRUE);

        pane.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (!event.isSecondaryButtonDown()) return;
            Tab tab = tabUnderCursor(pane, event);
            if (tab == null || !tab.isClosable() || !pane.getTabs().contains(tab)) return;

            TabContextLabels text = labels.get();
            if (text == null) return;
            MenuItem close = new MenuItem(text.close());
            close.setOnAction(e -> actions.close(tab));
            MenuItem closeOthers = new MenuItem(text.closeOthers());
            closeOthers.setOnAction(e -> actions.closeOthers(tab));
            MenuItem closeRight = new MenuItem(text.closeRight());
            closeRight.setOnAction(e -> actions.closeRight(tab));
            MenuItem copyPath = new MenuItem(text.copyPath());
            copyPath.setOnAction(e -> actions.copyPath(tab));
            MenuItem reveal = new MenuItem(text.reveal());
            reveal.setOnAction(e -> actions.reveal(tab));

            ContextMenu menu = new ContextMenu(close, closeOthers, closeRight,
                    new javafx.scene.control.SeparatorMenuItem(), copyPath, reveal);
            closeRight.setDisable(pane.getTabs().indexOf(tab) >= pane.getTabs().size() - 1);
            menu.show(pane, event.getScreenX(), event.getScreenY());
            event.consume();
        });
    }

    private static Tab tabUnderCursor(TabPane pane, MouseEvent event) {
        Node target = event.getTarget() instanceof Node node ? node : null;
        Node header = null;
        for (Node node = target; node != null && node != pane; node = node.getParent()) {
            if (node.getStyleClass().contains("tab") && isInTabHeader(pane, node)) {
                header = node;
                break;
            }
        }
        if (header == null) return null;
        List<Node> headers = new ArrayList<>();
        for (Node node : pane.lookupAll(".tab")) {
            if (isInTabHeader(pane, node)) headers.add(node);
        }
        int index = headers.indexOf(header);
        return index >= 0 && index < pane.getTabs().size() ? pane.getTabs().get(index) : null;
    }

    private static boolean isInTabHeader(TabPane pane, Node node) {
        for (Node current = node; current != null && current != pane; current = current.getParent()) {
            if (current.getStyleClass().contains("tab-header-area")) return true;
        }
        return false;
    }

    private boolean isShowLineNumbers() {
        if (configModel == null) {
            return true;
        }
        try {
            return configModel.isShowLineNumbers();
        } catch (Exception ex) {
            return true;
        }
    }

    private void applyLineNumbers(CodeArea codeArea) {
        LineNumberGutter.apply(codeArea, isShowLineNumbers());
    }

    private boolean isWordWrap() {
        if (configModel == null) {
            return false;
        }
        try {
            return configModel.isWordWrap();
        } catch (Exception ex) {
            return false;
        }
    }

    private void applyWordWrap(CodeArea codeArea) {
        codeArea.setWrapText(isWordWrap());
    }

    public void applyWordWrap(TabPane pane) {
        if (pane == null) return;
        for (Tab tab : pane.getTabs()) {
            Object stored = tab.getProperties().get(TAB_PROP_CODE_AREA);
            if (!(stored instanceof CodeArea codeArea)) continue;
            EditorViewport.preserve(codeArea, () -> applyWordWrap(codeArea));
            Object minimap = tab.getProperties().get(TAB_PROP_MINIMAP);
            if (minimap instanceof CodeMinimapPane minimapPane) {
                minimapPane.scheduleDraw();
            }
        }
    }

    /** Refresca la posición del cursor en la barra de estado a partir de la pestaña activa. */
    public void updateCursorStatus(TabPane tabPane) {
        if (cursorStatusLabel == null || tabPane == null) return;
        CodeArea area = getCurrentCodeArea(tabPane);
        if (area == null) {
            cursorStatusLabel.setText("");
            return;
        }
        StringBuilder sb = new StringBuilder()
                .append("Ln ").append(area.getCurrentParagraph() + 1)
                .append(", Col ").append(area.getCaretColumn() + 1);
        if (area.getSelection().getLength() > 0) {
            sb.append(", Sel ").append(area.getSelection().getLength());
        }
        cursorStatusLabel.setText(sb.toString());
    }

    public void setDoubleClickHandler(java.util.function.BiConsumer<String, CodeArea> handler) {
        this.doubleClickHandler = handler;
    }

    /**
     * Permite a MainController proporcionar el CSS del modo activo sin que
     * FXUtils dependa de ThemeService/ThemeCssGenerator: al crear cada
     * {@code CodeArea} se invoca al applier, que resuelve el modo activo y
     * aplica la hoja generada. Si no hay applier se usa la hoja estática.
     */
    public void setEditorThemeApplier(java.util.function.Consumer<CodeArea> applier) {
        this.editorThemeApplier = applier;
    }

    private void applyEditorThemeToNewCodeArea(CodeArea codeArea) {
        if (codeArea == null) return;
        if (editorThemeApplier != null) {
            editorThemeApplier.accept(codeArea);
        } else {
            applyEditorAppearance(codeArea);
        }
    }

    private void attachCodeAreaDoubleClickHandler(CodeArea codeArea) {
        codeArea.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getClickCount() == 2
                    && event.isPrimaryButtonDown()
                    && !event.isShiftDown()
                    && selectWhitespaceUnderCursor(codeArea, event.getX(), event.getY())) {
                event.consume();
            }
        });
        codeArea.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                if (selectWhitespaceUnderCursor(codeArea, event.getX(), event.getY())) {
                    event.consume();
                    return;
                }
                if (doubleClickHandler == null) return;
                String selection = codeArea.getSelectedText();
                if (selection == null || selection.isBlank()) {
                    return;
                }
                String text = codeArea.getText();
                int caret = codeArea.getCaretPosition();
                int end = caret;
                while (end < text.length() && isWordCharStatic(text.charAt(end))) {
                    end++;
                }
                int idx = end;
                boolean isFuncCall = false;
                while (idx < text.length()) {
                    char c = text.charAt(idx);
                    if (c == '(') {
                        isFuncCall = true;
                        break;
                    }
                    if (!Character.isWhitespace(c)) break;
                    idx++;
                }
                if (isFuncCall) {
                    String symbol = extractWordAtCaretStatic(text, caret);
                    if (symbol != null && !symbol.isBlank()) {
                        doubleClickHandler.accept(symbol, codeArea);
                        event.consume();
                    }
                }
            }
        });
    }

    private static boolean selectWhitespaceUnderCursor(CodeArea codeArea, double x, double y) {
        var hit = codeArea.hit(x, y);
        if (hit.getCharacterIndex().isEmpty()) return false;
        int charIndex = hit.getCharacterIndex().getAsInt();
        String text = codeArea.getText();
        if (charIndex < 0 || charIndex >= text.length()) return false;
        if (!Character.isWhitespace(text.charAt(charIndex))) return false;
        var position = codeArea.offsetToPosition(charIndex, TwoDimensional.Bias.Forward);
        int paragraph = position.getMajor();
        int[] range = FoldingCodeArea.whitespaceRunAt(codeArea.getText(paragraph), position.getMinor());
        if (range == null) return false;
        codeArea.selectRange(paragraph, range[0], paragraph, range[1]);
        return true;
    }

    private static boolean isWordCharStatic(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static String extractWordAtCaretStatic(String text, int caret) {
        if (text == null || text.isEmpty() || caret < 0 || caret > text.length()) return null;
        int start = caret;
        while (start > 0 && isWordCharStatic(text.charAt(start - 1))) {
            start--;
        }
        int end = caret;
        while (end < text.length() && isWordCharStatic(text.charAt(end))) {
            end++;
        }
        if (start >= end) return null;
        return text.substring(start, end);
    }

    public boolean wasLastProjectCreationCancelled() {
        return lastProjectCreationCancelled;
    }

    public boolean wasLastCreatedProjectGameBoyTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.GAMEBOY
            || lastCreatedProjectTemplate == ProjectTemplate.GAMEBOY_SPRITE
            || lastCreatedProjectTemplate == ProjectTemplate.GAMEBOY_ASM;
    }

    public boolean wasLastCreatedProjectSpectrumTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.SPECTRUM
            || lastCreatedProjectTemplate == ProjectTemplate.SPECTRUM_SCREEN;
    }

    public boolean wasLastCreatedProjectCpcTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.CPC;
    }

    public boolean wasLastCreatedProjectSmsTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.SMS;
    }

    public boolean wasLastCreatedProjectGameGearTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.GAME_GEAR;
    }

    public boolean wasLastCreatedProjectMsxTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.MSX;
    }

    public boolean wasLastCreatedProjectNesTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.NES;
    }

    public boolean wasLastCreatedProjectCc65Template() {
        return lastCreatedProjectTemplate == ProjectTemplate.CC65;
    }

    public boolean wasLastCreatedProjectCc65C64Template() {
        return lastCreatedProjectTemplate == ProjectTemplate.CC65_C64;
    }

    /** True si el usuario eligió "Atari BASIC" en el asistente. */
    public boolean wasLastCreatedProjectAtariBasicTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.ATARI_BASIC;
    }

    /** True si el usuario eligió "Atari 8 bits ASM" en el asistente. */
    public boolean wasLastCreatedProjectAtariAsmTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.ATARI_ASM;
    }

    /** True si el usuario eligió "ZX Spectrum BASIC" en el asistente. */
    public boolean wasLastCreatedProjectSpectrumBasicTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.SPECTRUM_BASIC;
    }

    /** True si el usuario eligió "ZX Spectrum ASM" en el asistente. */
    public boolean wasLastCreatedProjectSpectrumAsmTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.SPECTRUM_ASM;
    }

    /** Variante XL/XE elegida al crear el ultimo proyecto Atari BASIC. */
    public AtariBasicVariant getLastCreatedAtariBasicVariant() {
        return lastCreatedAtariBasicVariant != null ? lastCreatedAtariBasicVariant : AtariBasicVariant.ATARI_BASIC;
    }

    /** True si el usuario eligió "Desde repositorio GitHub..." en el asistente. */
    public boolean wasLastCreatedProjectGitHubTemplate() {
        return lastCreatedProjectTemplate == ProjectTemplate.GITHUB;
    }

    /**
     * Obtiene un nombre de archivo predeterminado para guardar en funciÃ³n del tÃ­tulo de la pestaÃ±a.
     * @param tab PestaÃ±a actual.
     * @return Nombre de archivo sugerido.
     */
    public String getDefaultFileName(Tab tab) {
        if (tab == null) return "";

        Object baseTitle = tab.getProperties().get(TAB_PROP_BASE_TITLE);
        if (baseTitle instanceof String && !((String) baseTitle).isBlank()) {
            return (String) baseTitle;
        }

        String title = tab.getText();
        return title != null && title.endsWith("*") ? title.substring(0, title.length() - 1) : title;
    }

    /**
     * Cierra una pestaÃ±a especÃ­fica en el TabPane.
     * @param tab PestaÃ±a a cerrar.
     * @param tabPane TabPane que contiene la pestaÃ±a.
     */
    public void closeTab(Tab tab, TabPane tabPane)   { tabPane.getTabs().remove(tab); }
    
    /**
     * Obtiene la pestaÃ±a actualmente seleccionada en el TabPane.
     * @param tabPane TabPane que contiene las pestaÃ±as.
     * @return PestaÃ±a actualmente seleccionada.
     */
    public Tab getSelectedTab(TabPane tabPane)       { return tabPane.getSelectionModel().getSelectedItem(); }

/**
     * Añade una nueva pestaña con un CodeArea y resaltado de sintaxis.
     * @param title Título de la pestaña.
     * @param content Contenido inicial del CodeArea.
     * @param syntaxHighlighter Resaltador de sintaxis a utilizar.
     * @param tabPane TabPane donde se añadirá la nueva pestaña.
     * @return La nueva pestaña creada.
     */

    /**
     * Resaltado de la pestaña respetando su dialecto BASIC resuelto
     * ({@link #TAB_PROP_BASIC_DIALECT}); si no hay dialecto fijado, se delega en
     * el comportamiento clásico por extensión.
     */
    private StyleSpans<Collection<String>> highlightingFor(SyntaxHighlighter sh, Tab tab, String text, String title) {
        Object prop = tab.getProperties().get(TAB_PROP_BASIC_DIALECT);
        if (prop instanceof BasicDialect dialect) {
            return sh.computeHighlighting(text, title, dialect);
        }
        return sh.computeHighlighting(text, title);
    }

    /**
     * Evita que el viewport salte al principio cuando el editor pierde el foco
     * o cuando un cambio de estilos fuerza un nuevo layout. Se guarda la ultima
     * posicion visible mientras el area tiene el foco y se restaura al salir y
     * al volver.
     */
    private void attachViewportPreservation(CodeArea codeArea) {
        if (codeArea == null) return;
        final AtomicReference<EditorViewport.Snapshot> lastViewport = new AtomicReference<>();
        codeArea.estimatedScrollYProperty().addListener((obs, oldY, newY) -> {
            if (codeArea.isFocused()) {
                lastViewport.set(EditorViewport.capture(codeArea));
            }
        });
        codeArea.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                if (lastViewport.get() == null) {
                    lastViewport.set(EditorViewport.capture(codeArea));
                }
                return;
            }
            EditorViewport.Snapshot previous = lastViewport.get();
            if (previous == null || previous.getCaretPosition() != codeArea.getCaretPosition()) {
                lastViewport.set(EditorViewport.capture(codeArea));
                return;
            }
            // RichTextFX puede recolocar el viewport al principio al recuperar el
            // foco. Solo restauramos en ese caso: si la posicion visible sigue
            // siendo la nuestra, no hay nada que corregir y evitamos saltos.
            if (codeArea.firstVisibleParToAllParIndex() == 0 && previous.getFirstVisibleParagraph() > 0) {
                Platform.runLater(() -> {
                    if (codeArea.isFocused()
                            && codeArea.getCaretPosition() == previous.getCaretPosition()
                            && codeArea.firstVisibleParToAllParIndex() == 0) {
                        EditorViewport.restore(codeArea, previous);
                    }
                });
            } else {
                lastViewport.set(EditorViewport.capture(codeArea));
            }
        });
    }

    public Tab addTab(String title, String content, SyntaxHighlighter syntaxHighlighter, TabPane tabPane) {
        return addTab(title, content, syntaxHighlighter, tabPane, false);
    }

    public Tab addTab(String title, String content, SyntaxHighlighter syntaxHighlighter,
                      TabPane tabPane, boolean preview) {
        CodeArea codeArea = new FoldingCodeArea();
        VirtualizedScrollPane<CodeArea> editorScrollPane = new VirtualizedScrollPane<>(codeArea);
        CodeMinimapPane minimap = new CodeMinimapPane(codeArea);
        minimap.setEditorTheme(editorThemeSupplier != null ? editorThemeSupplier.get() : null);
        BorderPane editorLayout = new BorderPane();
        editorLayout.setCenter(editorScrollPane);
        editorLayout.setRight(minimap);
        String initialText = content != null ? content : "";

        // Habilita la funciÃ³n de numeraciÃ³n de lÃ­neas para los pÃ¡rrafos.
        applyLineNumbers(codeArea);
        applyWordWrap(codeArea);
        codeArea.replaceText(initialText);

        // Aplica el resaltado inicial de sintaxis (respeta el dialecto BASIC de la pestaña)
        final Tab tab = new Tab(title, editorLayout);
        StyleSpans<Collection<String>> initialSpans = highlightingFor(syntaxHighlighter, tab, initialText, title);
        codeArea.setStyleSpans(0, initialSpans);

        tab.getProperties().put(TAB_PROP_BASE_TITLE, title != null ? title : "");
        tab.getProperties().put(TAB_PROP_BASE_TEXT, initialText);
        tab.getProperties().put(TAB_PROP_CODE_AREA, codeArea);
        tab.getProperties().put(TAB_PROP_MINIMAP, minimap);
        setTabPreview(tab, preview);
        applyFileTypeIcon(tab, title);
        recordDiskFingerprint(tab, initialText);

        // Barra de migas de pan (breadcrumbs) sobre el editor
        HBox breadcrumbBar = buildBreadcrumbBar();
        editorLayout.setTop(breadcrumbBar);
        Tooltip breadcrumbTip = new Tooltip();

        // Truncado con elipsis: si la ruta no cabe en la barra, cada chip recibe un
        // ancho proporcional a su pref. Se recalcula al repintar y al redimensionar.
        Runnable applyBreadcrumbOverflow = () -> {
            double barWidth = breadcrumbBar.getWidth();
            if (barWidth <= 0) return;
            List<Label> chips = new ArrayList<>();
            double fixed = 0;
            int childCount = breadcrumbBar.getChildren().size();
            double spacing = breadcrumbBar.getSpacing() * Math.max(childCount - 1, 0);
            double barContent = barWidth - breadcrumbBar.getInsets().getLeft()
                    - breadcrumbBar.getInsets().getRight() - spacing;
            for (Node node : breadcrumbBar.getChildren()) {
                if (!(node instanceof Label label)) continue;
                if (label.getStyleClass().contains("breadcrumb-sep")
                        || label.getStyleClass().contains("breadcrumb-sibling")) {
                    fixed += label.prefWidth(-1);
                } else {
                    chips.add(label);
                }
            }
            double prefSum = 0;
            for (Label chip : chips) prefSum += chip.prefWidth(-1);
            double budget = barContent - fixed;
            if (budget >= prefSum || prefSum <= 0) {
                for (Label chip : chips) chip.setMaxWidth(Double.MAX_VALUE);
            } else {
                for (Label chip : chips) {
                    double share = budget * (chip.prefWidth(-1) / prefSum);
                    chip.setMaxWidth(Math.max(40, share));
                }
            }
        };
        breadcrumbBar.widthProperty().addListener((obs, oldWidth, newWidth) -> applyBreadcrumbOverflow.run());

        final CodeArea area = codeArea;
        final AtomicReference<StyleSpans<Collection<String>>> baseSpans = new AtomicReference<>(initialSpans);
        final AtomicInteger baseLength = new AtomicInteger(initialText.length());
        final String[] lastHighlightWord = {null};
        final int[] lastHighlightPair = {-1, -1};

        // Indice de ambitos (migas de pan): se recalcula al cambiar el texto y solo
        // se resuelve la ruta del cursor al moverse por el fichero.
        final SymbolBreadcrumbService breadcrumbService = new SymbolBreadcrumbService();
        final java.util.concurrent.atomic.AtomicReference<SymbolBreadcrumbService.BreadcrumbIndex> breadcrumbIndex = new java.util.concurrent.atomic.AtomicReference<>();
        final java.util.concurrent.atomic.AtomicReference<String> lastBreadcrumbKey = new java.util.concurrent.atomic.AtomicReference<>();
        Runnable renderBreadcrumb = () -> {
            try {
                SymbolBreadcrumbService.BreadcrumbIndex index = breadcrumbIndex.get();
                if (index == null) return;
                int caretLine = area.getCurrentParagraph() + 1;
                List<SymbolBreadcrumbService.BreadcrumbItem> items = index.pathAt(caretLine);
                StringBuilder key = new StringBuilder();
                for (SymbolBreadcrumbService.BreadcrumbItem item : items) {
                    key.append(item.getName()).append('#').append(item.getLine()).append('>');
                }
                String keyText = key.toString();
                if (keyText.equals(lastBreadcrumbKey.get())) return;
                lastBreadcrumbKey.set(keyText);

                List<List<SymbolBreadcrumbService.BreadcrumbItem>> siblingGroups = index.siblingsAt(caretLine);
                StringBuilder path = new StringBuilder();
                for (SymbolBreadcrumbService.BreadcrumbItem item : items) {
                    if (path.length() > 0) path.append(" › ");
                    path.append(item.getName());
                }
                breadcrumbTip.setText(path.toString());

                final java.util.function.IntConsumer jumpTo = line -> {
                    int paragraph = Math.min(Math.max(line - 1, 0), area.getParagraphs().size() - 1);
                    int off = area.position(paragraph, 0).toOffset();
                    area.moveTo(Math.min(off, area.getLength()));
                    area.requestFollowCaret();
                    area.requestFocus();
                };

                breadcrumbBar.getChildren().clear();
                for (int i = 0; i < items.size(); i++) {
                    SymbolBreadcrumbService.BreadcrumbItem item = items.get(i);
                    Label chip = new Label(item.getName());
                    chip.getStyleClass().add(i == 0 ? "breadcrumb-file" : "breadcrumb-item");
                    chip.setTooltip(breadcrumbTip);
                    chip.setMinWidth(0);
                    chip.setTextOverrun(OverrunStyle.ELLIPSIS);
                    chip.setCursor(Cursor.HAND);
                    final int line = item.getLine();
                    chip.setOnMouseClicked(e -> jumpTo.accept(line));
                    breadcrumbBar.getChildren().add(chip);

                    List<SymbolBreadcrumbService.BreadcrumbItem> siblings =
                            i < siblingGroups.size() ? siblingGroups.get(i) : List.of();
                    if (siblings.size() >= 2) {
                        Label chevron = new Label("▾");
                        chevron.getStyleClass().add("breadcrumb-sibling");
                        chevron.setCursor(Cursor.HAND);
                        chevron.setOnMouseClicked(e -> {
                            e.consume();
                            ContextMenu menu = new ContextMenu();
                            for (SymbolBreadcrumbService.BreadcrumbItem sibling : siblings) {
                                MenuItem entry = new MenuItem(sibling.getName());
                                final int siblingLine = sibling.getLine();
                                entry.setOnAction(ev -> jumpTo.accept(siblingLine));
                                menu.getItems().add(entry);
                            }
                            menu.show(chevron, Side.BOTTOM, 0, 0);
                        });
                        breadcrumbBar.getChildren().add(chevron);
                    }
                    if (i < items.size() - 1) {
                        Label sep = new Label("›");
                        sep.getStyleClass().add("breadcrumb-sep");
                        breadcrumbBar.getChildren().add(sep);
                    }
                }
                applyBreadcrumbOverflow.run();
            } catch (Exception ex) {
                AppLogger.error("FXUtils", "Error en addTab", ex);
            }
        };
        Runnable refreshBreadcrumbIndex = () -> {
            breadcrumbIndex.set(breadcrumbService.analyze(area.getText(), baseTitleOf(tab)));
            lastBreadcrumbKey.set(null); // el texto cambio: repintar aunque la ruta no
            renderBreadcrumb.run();
        };

        Runnable refreshExtras = () -> {
            try {
                if (area.getText().length() != baseLength.get()) return;
                int cp = area.getCaretPosition();
                String text = area.getText();
                int[] pair = findMatchingBracket(text, cp);
                String word = extractWordAtCaretStatic(text, cp);
                boolean sameWord = word == null ? lastHighlightWord[0] == null : word.equals(lastHighlightWord[0]);
                boolean samePair = pair == null
                        ? (lastHighlightPair[0] == -1 && lastHighlightPair[1] == -1)
                        : (pair[0] == lastHighlightPair[0] && pair[1] == lastHighlightPair[1]);
                if (sameWord && samePair) return;
                lastHighlightWord[0] = word;
                lastHighlightPair[0] = pair != null ? pair[0] : -1;
                lastHighlightPair[1] = pair != null ? pair[1] : -1;

                List<TextStyleRange> extras = new ArrayList<>();
                if (pair != null) {
                    extras.add(new TextStyleRange(pair[0], pair[1], List.of("bracket-match")));
                }
                if (word != null && word.length() >= 2) {
                    int wi = text.indexOf(word);
                    while (wi >= 0) {
                        extras.add(new TextStyleRange(wi, wi + word.length(), List.of("word-occurrence")));
                        wi = text.indexOf(word, wi + word.length());
                    }
                }
                StyleSpans<Collection<String>> combined = applyExtraStyles(baseSpans.get(), extras);
                EditorViewport.preserve(area, () -> area.setStyleSpans(0, combined));
            } catch (Exception ex) {
                AppLogger.error("FXUtils", "Error en addTab", ex);
            }
        };

        Runnable refreshBaseAndExtras = () -> {
            EditorViewport.Snapshot viewport = EditorViewport.capture(area);
            try {
                StyleSpans<Collection<String>> base = highlightingFor(syntaxHighlighter, tab, area.getText(), title);
                baseSpans.set(base);
                baseLength.set(area.getText().length());
                lastHighlightWord[0] = null;
                lastHighlightPair[0] = -1;
                lastHighlightPair[1] = -1;

                int maxP = area.getParagraphs().size();
                for (int p = 0; p < maxP; p++) {
                    area.setParagraphStyle(p, EditorLineHighlight.withoutDiagnostics(area, p));
                }

                var diags = com.retroeditor.service.StaticAnalysisService.analyzeCode(area.getText());
                for (var d : diags) {
                    if (d.isError()) {
                        int pIdx = d.line() - 1;
                        if (pIdx >= 0 && pIdx < maxP) {
                            area.setParagraphStyle(pIdx, EditorLineHighlight.withStyle(
                                EditorLineHighlight.withoutDiagnostics(area, pIdx), "compile-error-line"));
                        }
                    }
                }
                EditorLineHighlight.ensure(area, area.getCurrentParagraph());
                refreshBreadcrumbIndex.run();
                refreshExtras.run();
            } catch (Exception ex) {
                AppLogger.error("FXUtils", "Error en addTab", ex);
            } finally {
                EditorViewport.restore(area, viewport);
            }
        };

        // Reduce el tiempo de ejecuciÃ³n de las ediciones posteriores para evitar actualizaciones de estilo demasiado frecuentes
        codeArea.multiPlainChanges()
                .successionEnds(Duration.ofMillis(250))
                .subscribe(ignore -> refreshBaseAndExtras.run());

        final int[] lastHighlightedParagraph = {codeArea.getCurrentParagraph()};
        codeArea.caretPositionProperty().addListener((obs, oldPos, newPos) -> {
            int paragraph = codeArea.getCurrentParagraph();
            if (paragraph != lastHighlightedParagraph[0]) {
                EditorLineHighlight.move(codeArea, lastHighlightedParagraph[0], paragraph);
                lastHighlightedParagraph[0] = paragraph;
            } else {
                EditorLineHighlight.ensure(codeArea, paragraph);
            }
            refreshExtras.run();
            renderBreadcrumb.run();
            updateCursorStatus(tabPane, tab);
        });

        attachViewportPreservation(codeArea);

        codeArea.textProperty().addListener((obs, oldText, newText) -> {
            updateTabDirtyIndicator(tab, codeArea);
            if (isTabPreview(tab)) setTabPreview(tab, false);
        });

        applyEditorThemeToNewCodeArea(codeArea);
        attachCodeAreaDoubleClickHandler(codeArea);
        MultiCursorManager.attach(codeArea);
        attachProfessionalEditingKeys(codeArea);

        refreshBreadcrumbIndex.run();
        EditorLineHighlight.ensure(area, lastHighlightedParagraph[0]);
        updateCursorStatus(tabPane, tab);

        tabPane.getTabs().add(tab);
        tabPane.getSelectionModel().select(tab);
        applyMinimapVisibility(tabPane);

        return tab;
    }

    /**
     * Aplica el icono de tipo de archivo a una pestaña de editor, guardándolo
     * como propiedad para que el indicador git pueda combinarlo sin borrarlo.
     * El graphic de la pestaña es un contenedor {@code HBox} que el marcador git
     * reutiliza para insertar el punto de cambios sin destruir el icono.
     */
    public void applyFileTypeIcon(Tab tab, String fileName) {
        if (tab == null) return;
        org.kordamp.ikonli.javafx.FontIcon icon = FileTypeIcons.iconForFileName(fileName);
        javafx.scene.layout.HBox container = new javafx.scene.layout.HBox(3, icon);
        container.getStyleClass().add("file-icon-container");
        tab.getProperties().put(TAB_PROP_FILE_ICON, container);
        tab.setGraphic(container);
    }

    /** Icono de tipo de archivo de una pestaña (contenedor HBox) si lo tiene. */
    public javafx.scene.layout.HBox getFileIconContainer(Tab tab) {
        if (tab == null) return null;
        Object stored = tab.getProperties().get(TAB_PROP_FILE_ICON);
        return stored instanceof javafx.scene.layout.HBox box ? box : null;
    }

    public Tab addMarkdownTab(String title, String content, SyntaxHighlighter syntaxHighlighter, TabPane tabPane) {
        return addMarkdownTab(title, content, syntaxHighlighter, tabPane, false);
    }

    public Tab addMarkdownTab(String title, String content, SyntaxHighlighter syntaxHighlighter,
                              TabPane tabPane, boolean preview) {
        CodeArea codeArea = new FoldingCodeArea();
        VirtualizedScrollPane<CodeArea> editorScrollPane = new VirtualizedScrollPane<>(codeArea);
        WebView previewView = new WebView();
        String initialText = content != null ? content : "";
        Tab tab = new Tab(title);

        applyLineNumbers(codeArea);
        applyWordWrap(codeArea);
        codeArea.replaceText(initialText);
        final int[] lastMarkdownParagraph = {codeArea.getCurrentParagraph()};
        EditorLineHighlight.ensure(codeArea, lastMarkdownParagraph[0]);
        applyEditorThemeToNewCodeArea(codeArea);
        attachCodeAreaDoubleClickHandler(codeArea);
        attachViewportPreservation(codeArea);
        MultiCursorManager.attach(codeArea);
        codeArea.setStyleSpans(0, highlightingFor(syntaxHighlighter, tab, initialText, title));
        codeArea.multiPlainChanges()
            .successionEnds(Duration.ofMillis(250))
            .subscribe(ignore -> {
                try {
                    EditorViewport.preserve(codeArea, () ->
                        codeArea.setStyleSpans(0, highlightingFor(syntaxHighlighter, tab, codeArea.getText(), title)));
                    updateMarkdownPreview(previewView, codeArea.getText(), title);
                } catch (Exception ex) {
                    AppLogger.error("FXUtils", "Error en addMarkdownTab", ex);
                }
            });

        updateMarkdownPreview(previewView, initialText, title);

        StackPane center = new StackPane(editorScrollPane, previewView);
        previewView.setVisible(false);
        previewView.setManaged(false);

        ToggleButton codeToggle = new ToggleButton("CÃ³digo");
        ToggleButton previewToggle = new ToggleButton("Vista previa");
        ToggleGroup group = new ToggleGroup();
        codeToggle.setToggleGroup(group);
        previewToggle.setToggleGroup(group);
        codeToggle.setSelected(true);

        BorderPane root = new BorderPane();
        codeToggle.setOnAction(e -> setMarkdownPreviewVisible(tab, editorScrollPane, previewView, false));
        previewToggle.setOnAction(e -> setMarkdownPreviewVisible(tab, editorScrollPane, previewView, true));

        root.setTop(new javafx.scene.control.ToolBar(codeToggle, previewToggle));
        root.setCenter(center);
        tab.setContent(root);
        tab.getProperties().put(TAB_PROP_BASE_TITLE, title != null ? title : "");
        tab.getProperties().put(TAB_PROP_BASE_TEXT, initialText);
        tab.getProperties().put(TAB_PROP_CODE_AREA, codeArea);
        tab.getProperties().put(TAB_PROP_MARKDOWN_WEBVIEW, previewView);
        tab.getProperties().put(TAB_PROP_MARKDOWN_PREVIEW, Boolean.FALSE);
        setTabPreview(tab, preview);
        applyFileTypeIcon(tab, title);
        recordDiskFingerprint(tab, initialText);

        codeArea.textProperty().addListener((obs, oldText, newText) -> {
            updateTabDirtyIndicator(tab, codeArea);
            if (isTabPreview(tab)) setTabPreview(tab, false);
        });
        codeArea.caretPositionProperty().addListener((obs, oldPos, newPos) -> {
            int paragraph = codeArea.getCurrentParagraph();
            if (paragraph != lastMarkdownParagraph[0]) {
                EditorLineHighlight.move(codeArea, lastMarkdownParagraph[0], paragraph);
                lastMarkdownParagraph[0] = paragraph;
            }
            if (cursorStatusLabel != null && tabPane.getSelectionModel().getSelectedItem() == tab) {
                updateCursorStatus(tabPane);
            }
        });

        tabPane.getTabs().add(tab);
        tabPane.getSelectionModel().select(tab);
        return tab;
    }

    public Tab addToolTab(String title, Node node, TabPane tabPane) {
        Tab tab = new Tab(title != null ? title : "");
        tab.setContent(node);
        tab.setClosable(true);
        tab.getProperties().put(TAB_PROP_BASE_TITLE, title != null ? title : "");
        tabPane.getTabs().add(tab);
        tabPane.getSelectionModel().select(tab);
        return tab;
    }

    public void setEditorAppearance(String appearance) {
        if (ConfigModel.EDITOR_APPEARANCE_CLASSIC.equalsIgnoreCase(appearance)) {
            editorAppearance = ConfigModel.EDITOR_APPEARANCE_CLASSIC;
        } else {
            editorAppearance = ConfigModel.EDITOR_APPEARANCE_MODERN_DARK;
        }
    }

    public void applyEditorAppearance(CodeArea codeArea) {
        if (codeArea == null) return;
        String modernCss = resolveStylesheet(EDITOR_STYLESHEET_MODERN);
        String classicCss = resolveStylesheet(EDITOR_STYLESHEET_CLASSIC);

        if (modernCss != null) {
            codeArea.getStylesheets().remove(modernCss);
        }
        if (classicCss != null) {
            codeArea.getStylesheets().remove(classicCss);
        }

        String activeCssPath = ConfigModel.EDITOR_APPEARANCE_CLASSIC.equals(editorAppearance)
            ? EDITOR_STYLESHEET_CLASSIC
            : EDITOR_STYLESHEET_MODERN;
        String activeCss = resolveStylesheet(activeCssPath);
        if (activeCss != null && !codeArea.getStylesheets().contains(activeCss)) {
            codeArea.getStylesheets().add(activeCss);
        }
    }

    private String resolveStylesheet(String resourcePath) {
        try {
            java.net.URL resource = getClass().getResource(resourcePath);
            return resource != null ? resource.toExternalForm() : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static final String TAB_PROP_GENERATED_CSS = "editor.generatedCss";

    public void applyGeneratedEditorCss(CodeArea codeArea, String cssUrl) {
        if (codeArea == null) return;
        Object previous = codeArea.getProperties().get(TAB_PROP_GENERATED_CSS);
        if (previous instanceof String) {
            codeArea.getStylesheets().remove((String) previous);
        }
        if (cssUrl != null && !codeArea.getStylesheets().contains(cssUrl)) {
            codeArea.getStylesheets().add(cssUrl);
            codeArea.getProperties().put(TAB_PROP_GENERATED_CSS, cssUrl);
        }
    }

    public void applyGeneratedEditorTheme(CodeArea codeArea, String cssSource) {
        if (codeArea == null) return;
        applyGeneratedEditorCss(codeArea, dataCssUrl(cssSource));
    }

    /**
     * Convierte texto CSS en una URL {@code data:text/css}. Los espacios se
     * codifican como {@code %20} (nunca {@code +}): el decodificador de
     * {@code DataURI} de JavaFX trata {@code +} como un signo más literal, por
     * lo que {@code URLEncoder} por sí solo produce hojas que el parser CSS
     * rechaza y el tema no llega a aplicarse.
     *
     * @return la URL data, o {@code null} si la entrada es nula/vacía
     */
    public static String dataCssUrl(String cssSource) {
        if (cssSource == null || cssSource.isBlank()) return null;
        try {
            String encoded = java.net.URLEncoder.encode(cssSource, StandardCharsets.UTF_8).replace("+", "%20");
            return "data:text/css;charset=utf-8," + encoded;
        } catch (Exception ex) {
            return null;
        }
    }

    public void markTabSaved(Tab tab, String baseTitle, String savedText) {
        if (tab == null) return;

        String normalizedTitle = baseTitle != null ? baseTitle : "";
        String normalizedText = savedText != null ? savedText : "";

        tab.getProperties().put(TAB_PROP_BASE_TITLE, normalizedTitle);
        tab.getProperties().put(TAB_PROP_BASE_TEXT, normalizedText);
        recordDiskFingerprint(tab, normalizedText);
        tab.setText(normalizedTitle);
        Object preview = tab.getProperties().get(TAB_PROP_MARKDOWN_WEBVIEW);
        Object codeArea = tab.getProperties().get(TAB_PROP_CODE_AREA);
        if (preview instanceof WebView && codeArea instanceof CodeArea) {
            updateMarkdownPreview((WebView) preview, normalizedText, normalizedTitle);
        }
    }

    /**
     * Registra en la pestaña la huella del contenido tal como se leyó/guardó por
     * última vez. Sobre esa huella se detectan cambios externos en disco.
     */
    public void recordDiskFingerprint(Tab tab, String content) {
        if (tab == null) return;
        tab.getProperties().put(TAB_PROP_DISK_FINGERPRINT, ExternalFileChangeService.fingerprint(content));
    }

    /**
     * Huella del último contenido sincronizado de la pestaña, o {@code null} si
     * la pestaña no es de editor (no se puede detectar cambios externos).
     */
    public String getDiskFingerprint(Tab tab) {
        if (tab == null) return null;
        Object value = tab.getProperties().get(TAB_PROP_DISK_FINGERPRINT);
        return value instanceof String ? (String) value : null;
    }

    private void updateTabDirtyIndicator(Tab tab, CodeArea codeArea) {
        if (tab == null || codeArea == null) return;

        Object baseTitleObj = tab.getProperties().get(TAB_PROP_BASE_TITLE);
        String baseTitle = baseTitleObj instanceof String ? (String) baseTitleObj : (tab.getText() != null ? tab.getText() : "");
        if (baseTitle.endsWith("*")) {
            baseTitle = baseTitle.substring(0, baseTitle.length() - 1);
            tab.getProperties().put(TAB_PROP_BASE_TITLE, baseTitle);
        }

        Object baseTextObj = tab.getProperties().get(TAB_PROP_BASE_TEXT);
        String baseText = baseTextObj instanceof String ? (String) baseTextObj : "";
        String currentText = codeArea.getText() != null ? codeArea.getText() : "";

        boolean dirty = !currentText.equals(baseText);
        tab.setText(dirty ? baseTitle + "*" : baseTitle);
    }

    /**
     * AÃ±ade una pestaÃ±a "Home" que carga un recurso HTML en un WebView.
     * @param resourcePath classpath del recurso (ej. "/views/home/home.html")
     */
    public Tab addHomeTab(String resourcePath, TabPane tabPane) {
        return addHomeTab(resourcePath, tabPane, "Home", null);
    }

    /**
     * AÃ±ade una pestaÃ±a Home con tÃ­tulo e id personalizados.
     * @param resourcePath classpath del recurso HTML
     * @param tabPane contenedor de pestaÃ±as
     * @param tabTitle texto de la pestaÃ±a
     * @param tabId id opcional de la pestaÃ±a para localizarla luego
     */
    public Tab addHomeTab(String resourcePath, TabPane tabPane, String tabTitle, String tabId) {
        try {
            WebView   web    = new WebView();
            WebEngine engine = web.getEngine();
            String    url    = getClass().getResource(resourcePath).toExternalForm();

            engine.load(url);

            Tab tab          = new Tab(tabTitle != null ? tabTitle : "Home", web);
            tab.setClosable(true);
            if (tabId != null && !tabId.isEmpty()) tab.setId(tabId);

            tabPane.getTabs().add(0, tab); // aÃ±ade como primera pestaÃ±a
            tabPane.getSelectionModel().select(tab);

            return tab;

        } catch (Exception ex) {
            AppLogger.error("FXUtils", "Error en addHomeTab", ex);
            return null;
        }
    }

    /**
     * AÃ±ade una pestaÃ±a Home con contenido HTML ya renderizado.
     * @param htmlContent html completo
     * @param tabPane contenedor de pestaÃ±as
     * @param tabTitle texto de la pestaÃ±a
     * @param tabId id opcional de la pestaÃ±a para localizarla luego
     */
    public Tab addHomeTabContent(String htmlContent, TabPane tabPane, String tabTitle, String tabId) {
        try {
            WebView   web    = new WebView();
            WebEngine engine = web.getEngine();

            engine.loadContent(htmlContent != null ? htmlContent : "", "text/html");

            Tab tab          = new Tab(tabTitle != null ? tabTitle : "Home", web);
            tab.setClosable(true);
            if (tabId != null && !tabId.isEmpty()) tab.setId(tabId);

            tabPane.getTabs().add(0, tab);
            tabPane.getSelectionModel().select(tab);

            return tab;

        } catch (Exception ex) {
            AppLogger.error("FXUtils", "Error en addHomeTabContent", ex);
            return null;
        }
    }

    /**
     * Obtiene la ventana (Stage) asociada a un TabPane.
     * @param tabPane
     * @return
     */
    public Stage getStage(TabPane tabPane) { return (Stage) tabPane.getScene().getWindow(); }

    /**
     * Obtiene el CodeArea del tab actualmente seleccionado en el TabPane.
     * @param tabPane TabPane que contiene las pestaÃ±as.
     * @return CodeArea del tab seleccionado, o null si no hay tab seleccionado o no es un CodeArea.
     */
    public CodeArea getCurrentCodeArea(TabPane tabPane) {
        Tab tab = getSelectedTab(tabPane);

        if (tab != null) {
            return getCodeArea(tab);
        }

        return null;
    }

    /**
     * Actualiza los textos de la interfaz segÃºn el ResourceBundle proporcionado.
     * @param uiElements
     * @param bundle
     */
    public void refreshLanguage(UIElements uiElements, ResourceBundle bundle) {
    
        if (bundle == null) {
            bundle = ResourceBundle.getBundle("i18n.MessagesBundle", java.util.Locale.forLanguageTag("es"));
        }

        // Null-checks en todos los botones para evitar NPE cuando alguno no existe en el FXML
        if (uiElements.btnCut          != null) uiElements.btnCut.setTooltip           (new Tooltip(bundle.getString("button.cut")));
        if (uiElements.btnOpen         != null) uiElements.btnOpen.setTooltip          (new Tooltip(bundle.getString("button.open")));
        if (uiElements.btnSave         != null) uiElements.btnSave.setTooltip          (new Tooltip(bundle.getString("button.save")));
        if (uiElements.btnUndo         != null) uiElements.btnUndo.setTooltip          (new Tooltip(bundle.getString("button.undo")));
        if (uiElements.btnRedo         != null) uiElements.btnRedo.setTooltip          (new Tooltip(bundle.getString("button.redo")));
        if (uiElements.btnCopy         != null) uiElements.btnCopy.setTooltip          (new Tooltip(bundle.getString("button.copy")));
        if (uiElements.btnNuevo        != null) uiElements.btnNuevo.setTooltip         (new Tooltip(bundle.getString("button.new")));
        if (uiElements.btnClose        != null) uiElements.btnClose.setTooltip         (new Tooltip(bundle.getString("button.close")));
        if (uiElements.btnPaste        != null) uiElements.btnPaste.setTooltip         (new Tooltip(bundle.getString("button.paste")));
        if (uiElements.btnConfig       != null) uiElements.btnConfig.setTooltip        (new Tooltip(bundle.getString("button.config")));
        if (uiElements.btnCompilar     != null) uiElements.btnCompilar.setTooltip      (new Tooltip(bundle.getString("button.compile")));
        if (uiElements.btnCancelarCompilacion != null) uiElements.btnCancelarCompilacion.setTooltip(new Tooltip(bundle.getString("button.cancelCompile")));
        if (uiElements.btnEjecutar     != null) uiElements.btnEjecutar.setTooltip      (new Tooltip(bundle.getString("button.run")));
        if (uiElements.btnNuevoProyecto!= null) uiElements.btnNuevoProyecto.setTooltip (new Tooltip(bundle.getString("button.newProject")));
        if (uiElements.btnAbrirProyecto!= null) uiElements.btnAbrirProyecto.setTooltip (new Tooltip(bundle.getString("button.openProject")));

        if (uiElements.menuArchivo         != null) uiElements.menuArchivo.setText          (bundle.getString("menu.file"));
        if (uiElements.menuEdicion         != null) uiElements.menuEdicion.setText          (bundle.getString("menu.edit"));
        if (uiElements.menuCompilacion     != null) uiElements.menuCompilacion.setText      (bundle.getString("menu.project"));
        if (uiElements.menuItemNuevoProyecto != null) uiElements.menuItemNuevoProyecto.setText(bundle.getString("button.newProject"));
        if (uiElements.menuItemAbrirProyecto != null) uiElements.menuItemAbrirProyecto.setText(bundle.getString("button.openProject"));
        if (uiElements.menuItemNuevo       != null) uiElements.menuItemNuevo.setText        (bundle.getString("button.new"));
        if (uiElements.menuItemAbrir       != null) uiElements.menuItemAbrir.setText        (bundle.getString("button.open"));
        if (uiElements.menuItemSalir       != null) uiElements.menuItemSalir.setText        (bundle.getString("menu.exit"));
        if (uiElements.menuItemConfig      != null) uiElements.menuItemConfig.setText       (bundle.getString("button.config"));
        if (uiElements.menuItemCerrar      != null) uiElements.menuItemCerrar.setText       (bundle.getString("button.close"));
        if (uiElements.menuItemGuardar     != null) uiElements.menuItemGuardar.setText      (bundle.getString("button.save"));
        if (uiElements.menuItemGuardarTodo != null) uiElements.menuItemGuardarTodo.setText  (bundle.getString("button.saveAll"));
        if (uiElements.menuItemCompilar    != null) uiElements.menuItemCompilar.setText     (bundle.getString("button.compile"));
        if (uiElements.menuItemEjecutar    != null) uiElements.menuItemEjecutar.setText     (bundle.getString("button.run"));
        if (uiElements.menuItemGuardarComo != null) uiElements.menuItemGuardarComo.setText  (bundle.getString("button.saveAs"));
        if (uiElements.menuItemFind        != null) uiElements.menuItemFind.setText         (bundle.getString("menu.find.file"));
        if (uiElements.menuItemFindProject != null) uiElements.menuItemFindProject.setText  (bundle.getString("menu.find.project"));
    }

    /**
     * Obtiene el CodeArea contenido en una pestaÃ±a especÃ­fica.
     * @param tab PestaÃ±a de la cual obtener el CodeArea.
     * @return CodeArea contenido en la pestaÃ±a, o null si no es un CodeArea.
     */
    public CodeArea getCodeArea(Tab tab) {
        if (tab == null) return null;

        Object stored = tab.getProperties().get(TAB_PROP_CODE_AREA);
        if (stored instanceof CodeArea) {
            return (CodeArea) stored;
        }

        if (tab.getContent() instanceof CodeArea) { return (CodeArea) tab.getContent(); }

        if (tab.getContent() instanceof VirtualizedScrollPane<?> scrollPane && scrollPane.getContent() instanceof CodeArea) {
            return (CodeArea) scrollPane.getContent();
        }

        if (tab.getContent() instanceof BorderPane) {
            BorderPane borderPane = (BorderPane) tab.getContent();
            if (borderPane.getCenter() instanceof StackPane) {
                StackPane stackPane = (StackPane) borderPane.getCenter();
                for (javafx.scene.Node node : stackPane.getChildren()) {
                    if (node instanceof CodeArea) return (CodeArea) node;
                    if (node instanceof VirtualizedScrollPane<?> scrollPane && scrollPane.getContent() instanceof CodeArea) {
                        return (CodeArea) scrollPane.getContent();
                    }
                }
            }
        }

        return null;
    }

    /**
     * AÃ±ade una nueva pestaÃ±a (tab) al TabPane y la asocia a un archivo en el mapa.
     * @param file Archivo asociado a la pestaÃ±a (puede ser null para nuevo archivo).
     * @param content Contenido inicial del CodeArea.
     * @param tabFileMap Mapa que asocia pestaÃ±as a archivos.
     * @param syntaxHighlighter Resaltador de sintaxis a utilizar.
     * @param tabPane TabPane donde se aÃ±adirÃ¡ la nueva pestaÃ±a.
     * @param newFileCounter Contador para nombrar nuevos archivos sin guardar.
     */
    public void addNewTab(File file, String content, Map<Tab, File> tabFileMap, SyntaxHighlighter syntaxHighlighter, TabPane tabPane, int newFileCounter) {
        String tabName = (file != null) ? file.getName() : ("new" + newFileCounter + ".c");
        addNewTabNamed(file, content, tabName, tabFileMap, syntaxHighlighter, tabPane);
    }

    /**
     * Crea una nueva pestaña sin guardar con un nombre arbitrario (p. ej.
     * "nuevo1.txt" o "nuevo1.tile").
     * @param tabName Nombre base mostrado en la pestaña.
     */
    public void addNewTabNamed(File file, String content, String tabName, Map<Tab, File> tabFileMap, SyntaxHighlighter syntaxHighlighter, TabPane tabPane) {
        String name = (file != null) ? file.getName() : tabName;
        Tab    tab     = isMarkdownFileName(name)
            ? addMarkdownTab(name, content, syntaxHighlighter, tabPane)
            : addTab(name, content, syntaxHighlighter, tabPane);

        tabFileMap.put(tab, file);

        // Limpieza cuando el usuario cierra el tab con la X integrada
        tab.setOnClosed(e -> tabFileMap.remove(tab));
    }

    /**
     * Crea un nuevo proyecto en una carpeta seleccionada por el usuario.
     * @param parentStage La ventana principal (stage) de la aplicaciÃ³n.
     * @return La carpeta del nuevo proyecto, o null si se cancela la operaciÃ³n.
     */
    public File createNewProject(Stage parentStage) {
        return createNewProject(parentStage, null);
    }

    public File createNewProject(Stage parentStage, ResourceBundle bundle, String readmeLanguage) {
        projectReadmeLanguage = normalizeReadmeLanguage(readmeLanguage);
        return createNewProject(parentStage, bundle);
    }

    /**
     * Crea un nuevo proyecto en una carpeta seleccionada por el usuario.
     * @param parentStage La ventana principal (stage) de la aplicaciÃ³n.
     * @param bundle ResourceBundle opcional para i18n.
     * @return La carpeta del nuevo proyecto, o null si se cancela la operaciÃ³n.
     */
    public File createNewProject(Stage parentStage, ResourceBundle bundle) {
        return createNewProject(parentStage, bundle, (File) null);
    }

    public File createNewProject(Stage parentStage, ResourceBundle bundle, File initialDirectory) {
        projectReadmeLanguage = normalizeReadmeLanguage(projectReadmeLanguage);
        lastProjectCreationCancelled = false;
        lastCreatedProjectTemplate = null;
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(msg(bundle, "dialog.project.new.selectFolder.title", "Selecciona carpeta para el nuevo proyecto"));
        setInitialDirectoryIfValid(chooser, initialDirectory);
        File parent = chooser.showDialog(parentStage);

        if (parent != null) {
            // Pregunta al usuario por un nombre de proyecto
            while (true) {
                javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog();

                dialog.setTitle      (msg(bundle, "dialog.project.new.name.title", "Nombre del proyecto"));
                dialog.setHeaderText (msg(bundle, "dialog.project.new.name.header", "Introduce el nombre para el nuevo proyecto"));
                dialog.setContentText(msg(bundle, "dialog.project.new.name.label", "Nombre:"));

                java.util.Optional<String> result = dialog.showAndWait();

                if (!result.isPresent()) {
                    lastProjectCreationCancelled = true;
                    return null; // Usuario cancelÃ³
                }

                String nombre = result.get().trim();

                if (nombre.isEmpty()) {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                    alert.setTitle      (msg(bundle, "dialog.project.new.invalid.title", "Nombre invalido"));
                    alert.setHeaderText (null);
                    alert.setContentText(msg(bundle, "dialog.project.new.invalid.empty", "El nombre del proyecto no puede estar vacio."));
                    alert.showAndWait   ();

                    continue; 
                }

                // Valida que el nombre no contenga separadores de ruta
                if (nombre.contains(java.io.File.separator) || nombre.contains("/")) {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                    alert.setTitle      (msg(bundle, "dialog.project.new.invalid.title", "Nombre invalido"));
                    alert.setHeaderText (null);
                    alert.setContentText(msg(bundle, "dialog.project.new.invalid.separator", "El nombre no puede contener separadores de ruta."));
                    alert.showAndWait   ();
                    continue;
                }

                File nuevoProyecto = new File(parent, nombre);
                ProjectCreationOptions creationOptions = askProjectTemplate(bundle);
                if (creationOptions == null || creationOptions.template == null) {
                    lastProjectCreationCancelled = true;
                    return null;
                }

                // La plantilla GITHUB abre el explorador en vez de crear archivos
                if (creationOptions.template == ProjectTemplate.GITHUB) {
                    lastCreatedProjectTemplate = ProjectTemplate.GITHUB;
                    return null;
                }

                if (nuevoProyecto.exists()) {
                    ButtonType overwrite = new ButtonType(msg(bundle, "dialog.project.new.action.overwrite", "Sobrescribir"), ButtonBar.ButtonData.YES);
                    ButtonType retry     = new ButtonType(msg(bundle, "dialog.project.new.action.retry", "Reintentar")  , ButtonBar.ButtonData.OK_DONE);
                    ButtonType cancel    = new ButtonType(msg(bundle, "dialog.project.new.action.cancel", "Cancelar")    , ButtonBar.ButtonData.CANCEL_CLOSE);
                    Alert      alert     = new Alert( Alert.AlertType.CONFIRMATION,
                                                    msg(bundle, "dialog.project.new.exists.content", "Ya existe una carpeta con ese nombre. Puedes sobrescribirla (se eliminara su contenido) o probar otro nombre."),
                                                    overwrite, 
                                                    retry, 
                                                    cancel);

                    alert.setTitle      (msg(bundle, "dialog.project.new.exists.title", "Ya existe"));
                    alert.setHeaderText (null);

                    Optional<ButtonType> choice = alert.showAndWait();

                    if (!choice.isPresent() || choice.get().getButtonData() == ButtonBar.ButtonData.CANCEL_CLOSE) {
                        lastProjectCreationCancelled = true;
                        return null; // Cancelado
                    }

                    if (choice.get().getButtonData() == ButtonBar.ButtonData.OK_DONE) continue; // Reintentar
                    // Overwrite selected: attempt recursive delete
                    try {
                        Path dir = nuevoProyecto.toPath();

                        Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {

                            @Override
                            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                                Files.delete(file);
                                return FileVisitResult.CONTINUE;
                            }

                            @Override
                            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                                if (exc != null) throw exc;
                                Files.delete(dir);
                                return FileVisitResult.CONTINUE;
                            }

                        });
                    } catch (IOException ex) {

                        ButtonType retryDel  = new ButtonType(msg(bundle, "dialog.project.new.action.retry", "Reintentar"), ButtonBar.ButtonData.OK_DONE);
                        ButtonType cancelDel = new ButtonType(msg(bundle, "dialog.project.new.action.cancel", "Cancelar"),   ButtonBar.ButtonData.CANCEL_CLOSE);
                        Alert err            = new Alert(AlertType.CONFIRMATION,
                                                         msg(bundle, "dialog.project.new.overwriteError.content", "No se pudo eliminar la carpeta existente") + ": " + ex.getMessage(), 
                                                         retryDel, 
                                                         cancelDel);

                        err.setTitle     (msg(bundle, "dialog.project.new.overwriteError.title", "Error al sobrescribir"));
                        err.setHeaderText(null);

                        Optional<ButtonType> choice2 = err.showAndWait();

                        if (!choice2.isPresent() || choice2.get().getButtonData() == ButtonBar.ButtonData.CANCEL_CLOSE) {
                            lastProjectCreationCancelled = true;
                            return null;
                        }

                        continue; // Reintentar eliminaciÃ³n
                    }
                    
                    // En este punto, la carpeta antigua fue eliminada; intentar crear una nueva a continuaciÃ³n en el flujo normal
                }

                try {
                    createProjectFromTemplate(nuevoProyecto, creationOptions);
                    lastCreatedProjectTemplate = creationOptions.template;
                    lastCreatedAtariBasicVariant = creationOptions.atariBasicVariant;
                    lastCreateReadmeSelected = creationOptions.createReadme;
                    lastCreateGitignoreSelected = creationOptions.createGitignore;
                    return nuevoProyecto;
                } catch (IOException ex) {
                    ButtonType retry  = new ButtonType(msg(bundle, "dialog.project.new.action.retry", "Reintentar"), ButtonBar.ButtonData.OK_DONE);
                    ButtonType cancel = new ButtonType(msg(bundle, "dialog.project.new.action.cancel", "Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
                    Alert alert       = new Alert(Alert.AlertType.CONFIRMATION,
                        msg(bundle, "dialog.project.new.createError.content", "No se pudo crear la carpeta del proyecto. Comprueba permisos.") + ": " + ex.getMessage(),
                        retry,
                        cancel);
                    alert.setTitle(msg(bundle, "dialog.project.new.createError.title", "Error"));
                    alert.setHeaderText(null);
                    Optional<ButtonType> choice = alert.showAndWait();
                    if (!choice.isPresent() || choice.get().getButtonData() == ButtonBar.ButtonData.CANCEL_CLOSE) {
                        lastProjectCreationCancelled = true;
                        return null;
                    }
                    // otro intento
                    continue;
                }
            }
        }
        lastProjectCreationCancelled = true;
        lastCreatedProjectTemplate = null;
        return null;
    }

    private ProjectCreationOptions askProjectTemplate(ResourceBundle bundle) {
        java.util.LinkedHashMap<ProjectTemplate, String> labels = new java.util.LinkedHashMap<>();
        labels.put(ProjectTemplate.EMPTY, msg(bundle, "dialog.project.new.template.option.empty", "Proyecto vacio"));
        labels.put(ProjectTemplate.SPECTRUM, msg(bundle, "dialog.project.new.template.option.spectrum", "Spectrum - Basico"));
        labels.put(ProjectTemplate.SPECTRUM_SCREEN, msg(bundle, "dialog.project.new.template.option.spectrumScreen", "Spectrum - Pantalla inicial"));
        labels.put(ProjectTemplate.SPECTRUM_BASIC, msg(bundle, "dialog.project.new.template.option.spectrumBasic", "ZX Spectrum BASIC - Hola Mundo"));
        labels.put(ProjectTemplate.SPECTRUM_ASM, msg(bundle, "dialog.project.new.template.option.spectrumAsm", "ZX Spectrum ASM (Z80) - Hola Mundo"));
        labels.put(ProjectTemplate.GAMEBOY, msg(bundle, "dialog.project.new.template.option.gameboy", "Game Boy - Basico"));
        labels.put(ProjectTemplate.GAMEBOY_SPRITE, msg(bundle, "dialog.project.new.template.option.gameboySprite", "Game Boy - Sprite demo"));
        labels.put(ProjectTemplate.GAMEBOY_ASM, msg(bundle, "dialog.project.new.template.option.gameboyAsm", "Game Boy ASM (SM83) - Hola Mundo"));
        labels.put(ProjectTemplate.CPC, msg(bundle, "dialog.project.new.template.option.cpc", "Amstrad CPC - Basico"));
        labels.put(ProjectTemplate.SMS, msg(bundle, "dialog.project.new.template.option.sms", "Master System - Basico"));
        labels.put(ProjectTemplate.GAME_GEAR, msg(bundle, "dialog.project.new.template.option.gameGear", "Game Gear - Basico"));
        labels.put(ProjectTemplate.MSX, msg(bundle, "dialog.project.new.template.option.msx", "MSX - Basico"));
        labels.put(ProjectTemplate.NES, msg(bundle, "dialog.project.new.template.option.nes", "NES - Basico"));
        labels.put(ProjectTemplate.GCC, msg(bundle, "dialog.project.new.template.option.gcc", "C normal (gcc) - Basico"));
        labels.put(ProjectTemplate.GCC_CALC, msg(bundle, "dialog.project.new.template.option.gccCalc", "C normal (gcc) - Calculadora"));
        labels.put(ProjectTemplate.CC65, msg(bundle, "dialog.project.new.template.option.cc65", "CC65 (Atari XE/XL) - Basico"));
        labels.put(ProjectTemplate.CC65_C64, msg(bundle, "dialog.project.new.template.option.cc65C64", "CC65 (C64) - Basico"));
        labels.put(ProjectTemplate.ATARI_BASIC, msg(bundle, "dialog.project.new.template.option.atariBasic", "Atari BASIC - Hola Mundo"));
        labels.put(ProjectTemplate.ATARI_ASM, msg(bundle, "dialog.project.new.template.option.atariAsm", "Atari 8 bits ASM (6502) - Hola Mundo"));
        labels.put(ProjectTemplate.GENERIC, msg(bundle, "dialog.project.new.template.option.generic", "C generico"));
        labels.put(ProjectTemplate.ASM, msg(bundle, "dialog.project.new.template.option.asm", "Ensamblador (z80 / Game Boy)"));
        labels.put(ProjectTemplate.MAKEFILE, msg(bundle, "dialog.project.new.template.option.makefile", "Makefile / Custom"));

        labels.put(ProjectTemplate.GITHUB, msg(bundle, "dialog.project.new.template.option.github", "Desde repositorio GitHub..."));

        java.util.Map<ProjectTemplate, String> descriptions = new java.util.HashMap<>();
        descriptions.put(ProjectTemplate.EMPTY, msg(bundle, "dialog.project.new.template.description.empty", "Estructura minima en C con src/main.c sin dependencias."));
        descriptions.put(ProjectTemplate.SPECTRUM, msg(bundle, "dialog.project.new.template.description.spectrum", "Plantilla base para Spectrum con conio.h, pantalla limpia y espera de tecla."));
        descriptions.put(ProjectTemplate.SPECTRUM_SCREEN, msg(bundle, "dialog.project.new.template.description.spectrumScreen", "Ejemplo para Spectrum con mensaje de bienvenida y pausa por teclado."));
        descriptions.put(ProjectTemplate.SPECTRUM_BASIC, msg(bundle, "dialog.project.new.template.description.spectrumBasic", "Programa Hola Mundo en BASIC de ZX Spectrum listo para generar un .tap y ejecutar en JSpeccy."));
        descriptions.put(ProjectTemplate.SPECTRUM_ASM, msg(bundle, "dialog.project.new.template.description.spectrumAsm", "Proyecto de ensamblador Z80 para ZX Spectrum con z88dk, listo para generar un .tap y ejecutar en JSpeccy."));
        descriptions.put(ProjectTemplate.GAMEBOY, msg(bundle, "dialog.project.new.template.description.gameboy", "Plantilla base de Game Boy con bucle principal y sincronizacion VBlank."));
        descriptions.put(ProjectTemplate.GAMEBOY_SPRITE, msg(bundle, "dialog.project.new.template.description.gameboySprite", "Demo de Game Boy con sprite cargado y mostrado en pantalla."));
        descriptions.put(ProjectTemplate.GAMEBOY_ASM, msg(bundle, "dialog.project.new.template.description.gameboyAsm", "Proyecto de ensamblador SM83 para Game Boy con GBDK-2020, listo para generar un .gb y ejecutar en Emulicious."));
        descriptions.put(ProjectTemplate.CPC, msg(bundle, "dialog.project.new.template.description.cpc", "Plantilla basica para Amstrad CPC con Z88DK."));
        descriptions.put(ProjectTemplate.SMS, msg(bundle, "dialog.project.new.template.description.sms", "Plantilla basica para Sega Master System con Z88DK."));
        descriptions.put(ProjectTemplate.GAME_GEAR, msg(bundle, "dialog.project.new.template.description.gameGear", "Plantilla basica para Sega Game Gear con Z88DK."));
        descriptions.put(ProjectTemplate.MSX, msg(bundle, "dialog.project.new.template.description.msx", "Plantilla basica para MSX con Z88DK."));
        descriptions.put(ProjectTemplate.NES, msg(bundle, "dialog.project.new.template.description.nes", "Plantilla basica para Nintendo NES con CC65."));
        descriptions.put(ProjectTemplate.GCC, msg(bundle, "dialog.project.new.template.description.gcc", "Plantilla basica de C normal para compilar y ejecutar de forma nativa con GCC."));
        descriptions.put(ProjectTemplate.GCC_CALC, msg(bundle, "dialog.project.new.template.description.gccCalc", "Ejemplo de consola en C normal con bucles y entrada por teclado."));
        descriptions.put(ProjectTemplate.CC65, msg(bundle, "dialog.project.new.template.description.cc65", "Plantilla basica para Atari XE/XL con CC65."));
        descriptions.put(ProjectTemplate.CC65_C64, msg(bundle, "dialog.project.new.template.description.cc65C64", "Plantilla basica para Commodore 64 con CC65."));
        descriptions.put(ProjectTemplate.ATARI_BASIC, msg(bundle, "dialog.project.new.template.description.atariBasic", "Programa Hola Mundo en Atari BASIC listo para ejecutar en Altirra."));
        descriptions.put(ProjectTemplate.ATARI_ASM, msg(bundle, "dialog.project.new.template.description.atariAsm", "Proyecto de ensamblador 6502 para Atari XL/XE con ca65 y ld65, listo para generar un .xex y ejecutar en Altirra."));
        descriptions.put(ProjectTemplate.GENERIC, msg(bundle, "dialog.project.new.template.description.generic", "Plantilla generica en C para cualquier plataforma."));
        descriptions.put(ProjectTemplate.ASM, msg(bundle, "dialog.project.new.template.description.asm", "Plantilla de ensamblador z80 para Game Boy / ZX."));
        descriptions.put(ProjectTemplate.MAKEFILE, msg(bundle, "dialog.project.new.template.description.makefile", "Proyecto basado en Makefile con estructura base."));

        descriptions.put(ProjectTemplate.GITHUB, msg(bundle, "dialog.project.new.template.description.github", "Importa un repositorio de ejemplo desde el catálogo de GitHub."));

        javafx.scene.control.Dialog<ProjectCreationOptions> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle(msg(bundle, "dialog.project.new.template.title", "Plantilla del proyecto"));
        dialog.setHeaderText(msg(bundle, "dialog.project.new.template.header", "Selecciona una plantilla para el proyecto"));

        ButtonType accept = new ButtonType(msg(bundle, "dialog.project.new.template.action.accept", "Aceptar"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(accept, ButtonType.CANCEL);

        javafx.scene.control.ComboBox<ProjectTemplate> combo = new javafx.scene.control.ComboBox<>();
        combo.getItems().addAll(labels.keySet());
        combo.getSelectionModel().select(ProjectTemplate.SPECTRUM);

        combo.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(ProjectTemplate item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : labels.get(item));
            }
        });
        combo.setButtonCell(new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(ProjectTemplate item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : labels.get(item));
            }
        });

        javafx.scene.control.Label descLabel = new javafx.scene.control.Label();
        descLabel.setWrapText(true);
        descLabel.setMaxWidth(420);
        descLabel.setText(descriptions.get(ProjectTemplate.SPECTRUM));

        javafx.scene.control.Label variantLabel = new javafx.scene.control.Label(
            msg(bundle, "dialog.project.new.atari.variant.label", "Variante BASIC:"));
        javafx.scene.control.ComboBox<AtariBasicVariant> variantCombo = new javafx.scene.control.ComboBox<>();
        variantCombo.getItems().addAll(AtariBasicVariant.values());
        variantCombo.getSelectionModel().select(lastCreatedAtariBasicVariant);
        variantCombo.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(AtariBasicVariant item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : atariVariantLabel(bundle, item));
            }
        });
        variantCombo.setButtonCell(new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(AtariBasicVariant item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : atariVariantLabel(bundle, item));
            }
        });
        javafx.scene.layout.HBox variantBox = new javafx.scene.layout.HBox(8, variantLabel, variantCombo);
        variantBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        variantBox.setVisible(false);
        variantBox.setManaged(false);

        combo.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            ProjectTemplate selectedTemplate = newV != null ? newV : ProjectTemplate.SPECTRUM;
            descLabel.setText(descriptions.getOrDefault(selectedTemplate, ""));
            boolean isAtariBasic = selectedTemplate == ProjectTemplate.ATARI_BASIC;
            variantBox.setVisible(isAtariBasic);
            variantBox.setManaged(isAtariBasic);
        });

        javafx.scene.control.Label selectorLabel = new javafx.scene.control.Label(msg(bundle, "dialog.project.new.template.label", "Plantilla:"));
        javafx.scene.control.CheckBox readmeCheck = new javafx.scene.control.CheckBox(
            msg(bundle, "dialog.project.new.template.option.readme", "Crear README.md")
        );
        readmeCheck.setSelected(lastCreateReadmeSelected);

        javafx.scene.control.CheckBox gitignoreCheck = new javafx.scene.control.CheckBox(
            msg(bundle, "dialog.project.new.template.option.gitignore", "Crear .gitignore")
        );
        gitignoreCheck.setSelected(lastCreateGitignoreSelected);

        javafx.scene.layout.VBox content = new javafx.scene.layout.VBox(8, selectorLabel, combo, descLabel, variantBox, readmeCheck, gitignoreCheck);
        content.setPrefWidth(430);
        dialog.getDialogPane().setContent(content);

        dialog.setResultConverter(button -> {
            if (button != accept) return null;
            return new ProjectCreationOptions(
                combo.getValue(),
                readmeCheck.isSelected(),
                gitignoreCheck.isSelected(),
                combo.getValue() == ProjectTemplate.ATARI_BASIC ? variantCombo.getValue() : AtariBasicVariant.ATARI_BASIC
            );
        });

        Optional<ProjectCreationOptions> selected = dialog.showAndWait();
        return selected.orElse(null);
    }

    private void createProjectFromTemplate(File projectDir, ProjectCreationOptions options) throws IOException {
        ProjectTemplate template = options != null ? options.template : ProjectTemplate.EMPTY;
        Path projectPath = projectDir.toPath();
        Path srcPath = projectPath.resolve("src");

        Files.createDirectories(srcPath);
        if (template == ProjectTemplate.ASM || template == ProjectTemplate.ATARI_ASM
                || template == ProjectTemplate.SPECTRUM_ASM || template == ProjectTemplate.GAMEBOY_ASM) {
            Files.writeString(srcPath.resolve("main.asm"), getTemplateMainContent(template));
        } else if (template == ProjectTemplate.MAKEFILE) {
            Files.writeString(srcPath.resolve("main.c"), getTemplateMainContent(template));
            Files.writeString(projectPath.resolve("Makefile"), getMakefileContent());
        } else if (template == ProjectTemplate.ATARI_BASIC
                || template == ProjectTemplate.SPECTRUM_BASIC) {
            Files.writeString(srcPath.resolve("main.bas"), getTemplateMainContent(template));
        } else {
            Files.writeString(srcPath.resolve("main.c"), getTemplateMainContent(template));
        }

        if (options != null && options.createReadme) {
            Files.writeString(projectPath.resolve("README.md"), getReadmeContent(projectDir.getName(), template));
        }

        if (options != null && options.createGitignore) {
            Files.writeString(projectPath.resolve(".gitignore"), getGitignoreContent(template));
        }

        writeWorkspaceConfig(projectPath, template);
    }

    private String getMakefileContent() {
        return String.join("\n",
            "CC = gcc",
            "CFLAGS = -Wall -std=c11",
            "",
            "all: out/main",
            "",
            "out/main: src/main.c",
            "\t@mkdir -p out",
            "\t$(CC) $(CFLAGS) -o out/main src/main.c",
            "",
            "clean:",
            "\trm -rf out",
            ""
        );
    }

    private void writeWorkspaceConfig(Path projectPath, ProjectTemplate template) throws IOException {
        if (projectPath == null) return;

        Path workspaceDir = projectPath.resolve(".samarucws");
        Files.createDirectories(workspaceDir);

        String target = resolveWorkspaceTarget(template);
        String json = String.join("\n",
            "{",
            "  \"samaruc.workspaceVersion\": 1,",
            "  \"samaruc.target\": \"" + target + "\",",
            "  \"files.exclude\": {",
            "    \"**/out\": true",
            "  },",
            "  \"files.associations\": {",
            "    \"*.inc\": \"asm\",",
            "    \"*.z80\": \"asm\",",
            "    \"*.s\": \"asm\",",
            "    \"*.json\": \"json\"",
            "  },",
            "  \"editor.tabSize\": 4,",
            "  \"editor.insertSpaces\": true",
            "}",
            ""
        );

        Files.writeString(workspaceDir.resolve("settings.json"), json, StandardCharsets.UTF_8);
    }

    private String resolveWorkspaceTarget(ProjectTemplate template) {
        if (template == ProjectTemplate.GAMEBOY || template == ProjectTemplate.GAMEBOY_SPRITE
                || template == ProjectTemplate.GAMEBOY_ASM) {
            return "gameboy";
        }
        if (template == ProjectTemplate.SPECTRUM || template == ProjectTemplate.SPECTRUM_SCREEN
                || template == ProjectTemplate.SPECTRUM_BASIC || template == ProjectTemplate.SPECTRUM_ASM) {
            return "spectrum";
        }
        if (template == ProjectTemplate.CPC) {
            return "cpc";
        }
        if (template == ProjectTemplate.SMS) {
            return "sms";
        }
        if (template == ProjectTemplate.GAME_GEAR) {
            return "gamegear";
        }
        if (template == ProjectTemplate.MSX) {
            return "msx";
        }
        if (template == ProjectTemplate.NES) {
            return "nes";
        }
        if (template == ProjectTemplate.GCC || template == ProjectTemplate.GCC_CALC) {
            return "gcc";
        }
        if (template == ProjectTemplate.CC65) {
            return "cc65";
        }
        if (template == ProjectTemplate.CC65_C64) {
            return "c64";
        }
        if (template == ProjectTemplate.ATARI_BASIC || template == ProjectTemplate.ATARI_ASM) {
            return "atari";
        }
        if (template == ProjectTemplate.MAKEFILE) {
            return "make";
        }
        return "generic";
    }

    private String getReadmeContent(String projectName, ProjectTemplate template) {
        String normalizedName = projectName != null && !projectName.isBlank() ? projectName : "Nuevo Proyecto";

        if (template == ProjectTemplate.GAMEBOY || template == ProjectTemplate.GAMEBOY_SPRITE
                || template == ProjectTemplate.GAMEBOY_ASM) {
            return getGameBoyReadmeContent(normalizedName, template);
        }

        if (template == ProjectTemplate.SPECTRUM || template == ProjectTemplate.SPECTRUM_SCREEN) {
            return getSpectrumReadmeContent(normalizedName, template);
        }

        if (template == ProjectTemplate.SPECTRUM_BASIC) {
            return getSpectrumBasicReadmeContent(normalizedName);
        }

        if (template == ProjectTemplate.SPECTRUM_ASM) {
            return getSpectrumAsmReadmeContent(normalizedName);
        }

        if (template == ProjectTemplate.CPC) {
            return getCpcReadmeContent(normalizedName);
        }

        if (template == ProjectTemplate.CC65 || template == ProjectTemplate.CC65_C64) {
            return getCc65ReadmeContent(normalizedName, template);
        }

        if (template == ProjectTemplate.ATARI_BASIC) {
            return getAtariBasicReadmeContent(normalizedName);
        }

        if (template == ProjectTemplate.ATARI_ASM) {
            return getAtariAsmReadmeContent(normalizedName);
        }

        if (template == ProjectTemplate.SMS || template == ProjectTemplate.GAME_GEAR
                || template == ProjectTemplate.MSX || template == ProjectTemplate.NES) {
            return getNewPlatformReadmeContent(normalizedName, template);
        }

        return getGenericReadmeContent(normalizedName);
    }

    private String getNewPlatformReadmeContent(String projectName, ProjectTemplate template) {
        String platform;
        if (template == ProjectTemplate.SMS) {
            platform = "Sega Master System";
        } else if (template == ProjectTemplate.GAME_GEAR) {
            platform = "Sega Game Gear";
        } else if (template == ProjectTemplate.MSX) {
            platform = "MSX";
        } else if (template == ProjectTemplate.NES) {
            platform = "Nintendo NES";
        } else {
            platform = "Retro";
        }

        String compiler = template == ProjectTemplate.NES ? "CC65" : "Z88DK";

        return String.join("\n",
            "# " + projectName,
            "",
            platform + " project created with Samaruc.",
            "",
            "## Build",
            "",
            "Compila desde Samaruc con el compilador integrado (" + compiler + ").",
            "",
            "## Structure",
            "",
            "- `src/main.c` - main source file.",
            "- `README.md` - this file.",
            ""
        );
    }

    private String getSpectrumReadmeContent(String projectName, ProjectTemplate template) {
        if (isSpanishReadme()) {
            return getSpectrumReadmeContentEs(projectName, template);
        }

        String demoNote = template == ProjectTemplate.SPECTRUM_SCREEN
            ? "\nThis project uses the ZX Spectrum splash-screen template."
            : "";

        return String.join("\n",
            "# " + projectName,
            "",
            "ZX Spectrum project created with Samaruc.",
            demoNote,
            "",
            "## Structure",
            "- Main source file: `src/main.c`",
            "- Build output: `out/`",
            "",
            "## Recommended Toolchain",
            "- z88dk (`zcc`)",
            "",
            "## Notes",
            "- If you use a Makefile, try to write artifacts to `out/`.",
            ""
        );
    }

    private String getCpcReadmeContent(String projectName) {
        if (isSpanishReadme()) {
            return getCpcReadmeContentEs(projectName);
        }
        return String.join("\n",
            "# " + projectName,
            "",
            "Amstrad CPC project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.c`",
            "- Build output: `out/`",
            "",
            "## Recommended Toolchain",
            "- z88dk (`zcc +cpc`)",
            "- Emulator: Caprice32",
            "",
            "## Notes",
            "- Use `-subtype=dsk` (or `-subtype=cpr`) so Caprice32 can load the artifact.",
            "- If you use a Makefile, try to write artifacts to `out/`.",
            ""
        );
    }

    private String getCpcReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto Amstrad CPC creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.c`",
            "- Salida de compilaci\u00f3n: `out/`",
            "",
            "## Toolchain recomendada",
            "- z88dk (`zcc +cpc`)",
            "- Emulador: Caprice32",
            "",
            "## Notas",
            "- Usa `-subtype=dsk` (o `-subtype=cpr`) para que Caprice32 pueda cargar el artefacto.",
            "- Si usas Makefile, intenta generar artefactos en `out/`.",
            ""
        );
    }

    private String getGameBoyReadmeContent(String projectName, ProjectTemplate template) {
        if (isSpanishReadme()) {
            return getGameBoyReadmeContentEs(projectName, template);
        }

        String demoNote = template == ProjectTemplate.GAMEBOY_SPRITE
            ? "\nThis project uses the Game Boy sprite demo template."
            : template == ProjectTemplate.GAMEBOY_ASM
                ? "\nThis project uses the Game Boy SM83 assembly template (GBDK-2020)."
                : "";

        return String.join("\n",
            "# " + projectName,
            "",
            "Game Boy project created with Samaruc.",
            demoNote,
            "",
            "## Structure",
            template == ProjectTemplate.GAMEBOY_ASM
                ? "- Main source file: `src/main.asm`"
                : "- Main source file: `src/main.c`",
            "- Build output: `out/`",
            "",
            "## Recommended Toolchain",
            "- GBDK (`lcc`)",
            "",
            "## Notes",
            "- If you use a Makefile, try to write artifacts to `out/`.",
            ""
        );
    }

    private String getCc65ReadmeContent(String projectName, ProjectTemplate template) {
        boolean isC64 = template == ProjectTemplate.CC65_C64;
        if (isSpanishReadme()) {
            return isC64 ? getC64ReadmeContentEs(projectName) : getCc65ReadmeContentEs(projectName);
        }
        return isC64 ? getC64ReadmeContent(projectName) : getCc65ReadmeContent(projectName);
    }

    private String getCc65ReadmeContent(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Atari XE/XL project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.c`",
            "- Build output: `out/`",
            "",
            "## Recommended Toolchain",
            "- CC65 (`cl65 -t atari`)",
            "- Emulator: Altirra",
            "",
            "## Notes",
            "- If you use a Makefile, try to write artifacts to `out/`.",
            ""
        );
    }

    private String getCc65ReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto Atari XE/XL creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.c`",
            "- Salida de compilaci\u00f3n: `out/`",
            "",
            "## Toolchain recomendada",
            "- CC65 (`cl65 -t atari`)",
            "- Emulador: Altirra",
            "",
            "## Notas",
            "- Si usas Makefile, intenta generar artefactos en `out/`.",
            ""
        );
    }

    private String getC64ReadmeContent(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Commodore 64 project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.c`",
            "- Build output: `out/`",
            "",
            "## Recommended Toolchain",
            "- CC65 (`cl65 -t c64`)",
            "- Emulator: VICE (`x64sc`)",
            "",
            "## Notes",
            "- The compiled artifact is a `.prg` that VICE autostarts.",
            "- If you use a Makefile, try to write artifacts to `out/`.",
            ""
        );
    }

    private String getC64ReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto Commodore 64 creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.c`",
            "- Salida de compilaci\u00f3n: `out/`",
            "",
            "## Toolchain recomendada",
            "- CC65 (`cl65 -t c64`)",
            "- Emulador: VICE (`x64sc`)",
            "",
            "## Notas",
            "- El artefacto compilado es un `.prg` que VICE autoejecuta.",
            "- Si usas Makefile, intenta generar artefactos en `out/`.",
            ""
        );
    }

    private String getSpectrumBasicReadmeContent(String projectName) {
        if (isSpanishReadme()) {
            return getSpectrumBasicReadmeContentEs(projectName);
        }
        return String.join("\n",
            "# " + projectName,
            "",
            "ZX Spectrum BASIC project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.bas`",
            "",
            "## Run",
            "- Run from Samaruc: the editor tokenizes the BASIC source into a TAP image and opens it in JSpeccy.",
            ""
        );
    }

    private String getSpectrumBasicReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto de BASIC de ZX Spectrum creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.bas`",
            "",
            "## Ejecucion",
            "- Ejecuta desde Samaruc: el editor tokeniza el BASIC a una imagen TAP y la abre en JSpeccy.",
            ""
        );
    }

    private String getSpectrumAsmReadmeContent(String projectName) {
        if (isSpanishReadme()) {
            return getSpectrumAsmReadmeContentEs(projectName);
        }
        return String.join("\n",
            "# " + projectName,
            "",
            "ZX Spectrum assembly project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.asm`",
            "- Build output: `out/main.tap`",
            "",
            "## Recommended Toolchain",
            "- z88dk (`zcc +zx`, `z80asm`)",
            "- Emulator: JSpeccy",
            "",
            "## Notes",
            "- The source must export `_main`; z88dk links against its CRT and creates a `.tap`.",
            "- `.asm` and `.s` files are assembled with `-startup=0` and `-create-app`.",
            ""
        );
    }

    private String getSpectrumAsmReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto de ensamblador para ZX Spectrum creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.asm`",
            "- Salida de compilacion: `out/main.tap`",
            "",
            "## Toolchain recomendada",
            "- z88dk (`zcc +zx`, `z80asm`)",
            "- Emulador: JSpeccy",
            "",
            "## Notas",
            "- La fuente debe exportar `_main`; z88dk enlaza con su CRT y genera un `.tap`.",
            "- Los archivos `.asm` y `.s` se ensamblan con `-startup=0` y `-create-app`.",
            ""
        );
    }

    private String getAtariBasicReadmeContent(String projectName) {
        if (isSpanishReadme()) {
            return getAtariBasicReadmeContentEs(projectName);
        }
        return String.join("\n",
            "# " + projectName,
            "",
            "Atari BASIC project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.bas`",
            "",
            "## Run",
            "- Run from Samaruc: the editor generates an ATR image and opens it in Altirra.",
            ""
        );
    }

    private String getAtariBasicReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto de Atari BASIC creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.bas`",
            "",
            "## Ejecucion",
            "- Ejecuta desde Samaruc: el editor genera una imagen ATR y la abre en Altirra.",
            ""
        );
    }

    private String getAtariAsmReadmeContent(String projectName) {
        if (isSpanishReadme()) {
            return getAtariAsmReadmeContentEs(projectName);
        }
        return String.join("\n",
            "# " + projectName,
            "",
            "Atari 8-bit assembly project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.asm`",
            "- Build output: `out/main.xex`",
            "",
            "## Recommended Toolchain",
            "- CC65 (`ca65` + `ld65` with `atari-asm-xex.cfg`)",
            "- Emulator: Altirra",
            "",
            "## Notes",
            "- The source must export a `start` symbol; the build creates a `.xex` with RUNAD pointing to it.",
            "- `.asm` and `.s` files are compiled as standalone Atari assembly programs.",
            ""
        );
    }

    private String getAtariAsmReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto de ensamblador para Atari 8 bits creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.asm`",
            "- Salida de compilacion: `out/main.xex`",
            "",
            "## Toolchain recomendada",
            "- CC65 (`ca65` + `ld65` con `atari-asm-xex.cfg`)",
            "- Emulador: Altirra",
            "",
            "## Notas",
            "- La fuente debe exportar el simbolo `start`; la compilacion genera un `.xex` con RUNAD apuntando a el.",
            "- Los archivos `.asm` y `.s` se compilan como programas de ensamblador de Atari independientes.",
            ""
        );
    }

    private String getGenericReadmeContent(String projectName) {
        if (isSpanishReadme()) {
            return getGenericReadmeContentEs(projectName);
        }

        return String.join("\n",
            "# " + projectName,
            "",
            "C project created with Samaruc.",
            "",
            "## Structure",
            "- Main source file: `src/main.c`",
            "- Recommended build output: `out/`",
            "",
            "## Supported Toolchains",
            "- ZX Spectrum (z88dk)",
            "- Game Boy (GBDK)",
            "- Atari XE/XL and Commodore 64 (CC65)",
            "",
            "## Notes",
            "- You can switch platform from the compiler configuration.",
            ""
        );
    }

    private String getSpectrumReadmeContentEs(String projectName, ProjectTemplate template) {
        String demoNote = template == ProjectTemplate.SPECTRUM_SCREEN
            ? "\nEste proyecto usa la plantilla de pantalla inicial para ZX Spectrum."
            : "";

        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto ZX Spectrum creado con Samaruc.",
            demoNote,
            "",
            "## Estructura",
            "- Archivo principal: `src/main.c`",
            "- Salida de compilaciÃ³n: `out/`",
            "",
            "## Toolchain recomendada",
            "- z88dk (`zcc`)",
            "",
            "## Notas",
            "- Si usas Makefile, intenta generar artefactos en `out/`.",
            ""
        );
    }

    private String getGameBoyReadmeContentEs(String projectName, ProjectTemplate template) {
        if (template == ProjectTemplate.GAMEBOY_ASM) {
            return getGameBoyAsmReadmeContentEs(projectName);
        }

        String demoNote = template == ProjectTemplate.GAMEBOY_SPRITE
            ? "\nEste proyecto usa la plantilla de demo con sprite para Game Boy."
            : "";

        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto Game Boy creado con Samaruc.",
            demoNote,
            "",
            "## Estructura",
            "- Archivo principal: `src/main.c`",
            "- Salida de compilaciÃ³n: `out/`",
            "",
            "## Toolchain recomendada",
            "- GBDK (`lcc`)",
            "",
            "## Notas",
            "- Si usas Makefile, intenta generar artefactos en `out/`.",
            ""
        );
    }

    private String getGameBoyAsmReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto de ensamblador de Game Boy creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.asm`",
            "- Salida de compilacion: `out/main.gb`",
            "",
            "## Toolchain recomendada",
            "- GBDK-2020 (`lcc`, `sdasgb`)",
            "- Emulador: Emulicious",
            "",
            "## Notas",
            "- El fuente debe exportar `_main` con `.globl`; GBDK enlaza su CRT y llama a `_main`.",
            "- No uses `.org` en esta plantilla: el CRT y el linker colocan el codigo.",
            ""
        );
    }

    private String getGenericReadmeContentEs(String projectName) {
        return String.join("\n",
            "# " + projectName,
            "",
            "Proyecto C creado con Samaruc.",
            "",
            "## Estructura",
            "- Archivo principal: `src/main.c`",
            "- Salida recomendada: `out/`",
            "",
            "## Toolchains soportadas",
            "- ZX Spectrum (z88dk)",
            "- Game Boy (GBDK)",
            "- Atari XE/XL y Commodore 64 (CC65)",
            "",
            "## Notas",
            "- Puedes cambiar la plataforma desde la configuraciÃ³n del compilador.",
            ""
        );
    }

    private boolean isSpanishReadme() {
        return "es".equalsIgnoreCase(normalizeReadmeLanguage(projectReadmeLanguage));
    }

    private String normalizeReadmeLanguage(String language) {
        if (language == null) return "en";
        String normalized = language.trim().toLowerCase();
        return "es".equals(normalized) ? "es" : "en";
    }

    private String getGitignoreContent(ProjectTemplate template) {
        StringBuilder sb = new StringBuilder();
        appendGitignoreBase(sb);

        if (template == ProjectTemplate.GAMEBOY || template == ProjectTemplate.GAMEBOY_SPRITE
                || template == ProjectTemplate.GAMEBOY_ASM) {
            appendGameBoyGitignore(sb);
        } else if (template == ProjectTemplate.SPECTRUM || template == ProjectTemplate.SPECTRUM_SCREEN
                || template == ProjectTemplate.SPECTRUM_BASIC || template == ProjectTemplate.SPECTRUM_ASM) {
            appendSpectrumGitignore(sb);
        } else if (template == ProjectTemplate.SMS || template == ProjectTemplate.GAME_GEAR) {
            appendSmsGitignore(sb);
        } else if (template == ProjectTemplate.MSX) {
            appendMsxGitignore(sb);
        } else if (template == ProjectTemplate.NES) {
            appendNesGitignore(sb);
        } else if (template == ProjectTemplate.CPC) {
            appendCpcGitignore(sb);
        } else if (template == ProjectTemplate.CC65) {
            appendCc65Gitignore(sb);
        } else if (template == ProjectTemplate.CC65_C64) {
            appendC64Gitignore(sb);
        } else if (template == ProjectTemplate.ATARI_BASIC || template == ProjectTemplate.ATARI_ASM) {
            appendAtariGitignore(sb);
        } else {
            appendGenericPlatformGitignore(sb);
        }

        return sb.toString();
    }

    private void appendGitignoreBase(StringBuilder sb) {
        sb.append("# Build output\n");
        sb.append("out/\n");
        sb.append("build/\n\n");
        sb.append("# Generic binary artifacts\n");
        sb.append("*.o\n");
        sb.append("*.obj\n");
        sb.append("*.bin\n");
        sb.append("*.rom\n");
        sb.append("*.ihx\n");
        sb.append("*.map\n");
        sb.append("*.sym\n");
        sb.append("*.noi\n");
        sb.append("*.lst\n\n");
    }

    private void appendSpectrumGitignore(StringBuilder sb) {
        sb.append("# ZX Spectrum outputs\n");
        sb.append("*.tap\n");
        sb.append("*.tzx\n");
        sb.append("*.sna\n");
        sb.append("*.z80\n");
        sb.append("\n");
    }

    private void appendGameBoyGitignore(StringBuilder sb) {
        sb.append("# Game Boy outputs\n");
        sb.append("*.gb\n");
        sb.append("*.gbc\n");
        sb.append("\n");
    }

    private void appendSmsGitignore(StringBuilder sb) {
        sb.append("# Sega Master System / Game Gear outputs\n");
        sb.append("*.sms\n");
        sb.append("*.gg\n");
        sb.append("\n");
    }

    private void appendMsxGitignore(StringBuilder sb) {
        sb.append("# MSX outputs\n");
        sb.append("*.rom\n");
        sb.append("*.dsk\n");
        sb.append("*.cas\n");
        sb.append("*.bin\n");
        sb.append("\n");
    }

    private void appendNesGitignore(StringBuilder sb) {
        sb.append("# NES / CC65 outputs\n");
        sb.append("*.nes\n");
        sb.append("\n");
    }

    private void appendCpcGitignore(StringBuilder sb) {
        sb.append("# Amstrad CPC / z88dk outputs\n");
        sb.append("*.dsk\n");
        sb.append("*.edsk\n");
        sb.append("*.cdt\n");
        sb.append("*.cpr\n");
        sb.append("*.voc\n");
        sb.append("*.wav\n");
        sb.append("*.sna\n");
        sb.append("*.cpc\n");
        sb.append("\n");
    }

    private void appendCc65Gitignore(StringBuilder sb) {
        sb.append("# CC65 / Atari 8-bit outputs\n");
        sb.append("*.xex\n");
        sb.append("*.atr\n");
        sb.append("*.com\n");
        sb.append("*.exe\n");
        sb.append("\n");
    }

    private void appendC64Gitignore(StringBuilder sb) {
        sb.append("# Commodore 64 / CC65 outputs\n");
        sb.append("*.prg\n");
        sb.append("*.d64\n");
        sb.append("*.t64\n");
        sb.append("*.tap\n");
        sb.append("*.crt\n");
        sb.append("\n");
    }

    private void appendAtariGitignore(StringBuilder sb) {
        sb.append("# Atari 8-bit outputs\n");
        sb.append("*.atr\n");
        sb.append("*.atx\n");
        sb.append("*.xex\n");
        sb.append("\n");
    }

    private void appendGenericPlatformGitignore(StringBuilder sb) {
        sb.append("# Platform-specific outputs (generic template)\n");
        sb.append("*.tap\n");
        sb.append("*.tzx\n");
        sb.append("*.sna\n");
        sb.append("*.z80\n");
        sb.append("*.gb\n");
        sb.append("*.gbc\n");
        sb.append("\n");
    }

    private String loadResourceTemplate(String resourcePath) {
        return loadResourceTemplate(resourcePath, "int main() { return 0; }\n");
    }

    private String loadResourceTemplate(String resourcePath, String fallback) {
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            if (in == null) return fallback;
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return fallback;
        }
    }

    private String getTemplateMainContent(ProjectTemplate template) {
        if (template == ProjectTemplate.EMPTY) {
            return String.join("\n",
                "/* Proyecto C vacio */",
                "",
                "int main(void)",
                "{",
                "    return 0;",
                "}",
                ""
            );
        }

        if (template == ProjectTemplate.GAMEBOY) {
            return String.join("\n",
                "#include <gb/gb.h>",
                "",
                "void main(void)",
                "{",
                "    DISPLAY_ON;",
                "",
                "    while (1) {",
                "        wait_vbl_done();",
                "    }",
                "}",
                ""
            );
        }

        if (template == ProjectTemplate.GAMEBOY_ASM) {
            return loadResourceTemplate("/templates/gb_asm_main.asm",
                "; Plantilla de ensamblador SM83 para Game Boy (GBDK-2020)\n"
                    + "    .module gb_asm_main\n"
                    + "    .area _CODE\n"
                    + "    .globl _main\n"
                    + "_main::\n"
                    + "    di\n"
                    + "loop:\n"
                    + "    halt\n"
                    + "    nop\n"
                    + "    jr loop\n");
        }

        if (template == ProjectTemplate.GAMEBOY_SPRITE) {
            return String.join("\n",
                "#include <gb/gb.h>",
                "",
                "static const unsigned char sprite_data[] = {",
                "    0x3C, 0x3C, 0x42, 0x42, 0xA5, 0xA5, 0x81, 0x81,",
                "    0xA5, 0xA5, 0x99, 0x99, 0x42, 0x42, 0x3C, 0x3C",
                "};",
                "",
                "void main(void)",
                "{",
                "    SPRITES_8x8;",
                "    set_sprite_data(0, 1, sprite_data);",
                "    set_sprite_tile(0, 0);",
                "    move_sprite(0, 84, 72);",
                "    SHOW_SPRITES;",
                "    DISPLAY_ON;",
                "",
                "    while (1) {",
                "        wait_vbl_done();",
                "    }",
                "}",
                ""
            );
        }

        if (template == ProjectTemplate.SPECTRUM_SCREEN) {
            return String.join("\n",
                "#include <conio.h>",
                "",
                "void main()",
                "{",
                "    unsigned char key;",
                "    unsigned char border_color = 1;",
                "",
                "    textcolor(7);",
                "    textbackground(0);",
                "    bordercolor(1);",
                "    clrscr();",
                "",
                "    gotoxy(5, 5);",
                "    cputs(\"*** ZX SPECTRUM ***\");",
                "",
                "    gotoxy(6, 7);",
                "    cputs(\"SAMARUC TEMPLATE\");",
                "",
                "    gotoxy(2, 10);",
                "    cputs(\"CONTROLS:\");",
                "",
                "    gotoxy(2, 11);",
                "    cputs(\"SPACE - Change border\");",
                "",
                "    gotoxy(2, 12);",
                "    cputs(\"ENTER - Exit\");",
                "",
                "    while (1) {",
                "        if (kbhit()) {",
                "            key = getch();",
                "",
                "            if (key == ' ') {",
                "                border_color = (border_color + 1) % 8;",
                "                bordercolor(border_color);",
                "            }",
                "",
                "            if (key == 13) {",
                "                break;",
                "            }",
                "        }",
                "    }",
                "",
                "    clrscr();",
                "    textcolor(7);",
                "    textbackground(2);",
                "    gotoxy(10, 10);",
                "    cputs(\"BYE!\");",
                "    getch();",
                "}",
                ""
            );
        }

        if (template == ProjectTemplate.CPC) {
            return loadResourceTemplate("/templates/cpc_main.c");
        }
        if (template == ProjectTemplate.SMS) {
            return loadResourceTemplate("/templates/sms_main.c");
        }
        if (template == ProjectTemplate.GAME_GEAR) {
            return loadResourceTemplate("/templates/gg_main.c");
        }
        if (template == ProjectTemplate.MSX) {
            return loadResourceTemplate("/templates/msx_main.c");
        }
        if (template == ProjectTemplate.NES) {
            return loadResourceTemplate("/templates/nes_main.c");
        }
        if (template == ProjectTemplate.GCC) {
            return loadResourceTemplate("/templates/native_main.c");
        }
        if (template == ProjectTemplate.GCC_CALC) {
            return loadResourceTemplate("/templates/native_calc.c");
        }
        if (template == ProjectTemplate.CC65) {
            return loadResourceTemplate("/templates/cc65_main.c");
        }
        if (template == ProjectTemplate.CC65_C64) {
            return loadResourceTemplate("/templates/c64_main.c");
        }
        if (template == ProjectTemplate.ATARI_BASIC) {
            return loadResourceTemplate("/templates/atari_basic_main.bas", "10 PRINT \"HOLA MUNDO\"\n20 END\n");
        }
        if (template == ProjectTemplate.SPECTRUM_BASIC) {
            return loadResourceTemplate("/templates/sinclair_basic_main.bas", "10 PRINT \"HOLA MUNDO\"\n20 STOP\n");
        }
        if (template == ProjectTemplate.SPECTRUM_ASM) {
            return loadResourceTemplate("/templates/zx_asm_main.asm");
        }
        if (template == ProjectTemplate.GENERIC || template == ProjectTemplate.MAKEFILE) {
            return loadResourceTemplate("/templates/generic_main.c");
        }
        if (template == ProjectTemplate.ATARI_ASM) {
            return loadResourceTemplate("/templates/atari_asm_main.asm");
        }
        if (template == ProjectTemplate.ASM) {
            return loadResourceTemplate("/templates/asm_main.asm");
        }

        return loadResourceTemplate("/templates/zx_main.c");
    }

    /**
     * Abre un proyecto existente seleccionando una carpeta.
     * @param parentStage La ventana principal (stage) de la aplicaciÃ³n.
     * @return La carpeta del proyecto seleccionado, o null si se cancela la operaciÃ³n.
     */
    public File openExistingProject(Stage parentStage) {
        return openExistingProject(parentStage, null);
    }

    /**
     * Abre un proyecto existente seleccionando una carpeta.
     * @param parentStage La ventana principal (stage) de la aplicaciÃ³n.
     * @param bundle ResourceBundle opcional para i18n.
     * @return La carpeta del proyecto seleccionado, o null si se cancela la operaciÃ³n.
     */
    public File openExistingProject(Stage parentStage, ResourceBundle bundle) {
        return openExistingProject(parentStage, bundle, (File) null);
    }

    public File openExistingProject(Stage parentStage, ResourceBundle bundle, File initialDirectory) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(msg(bundle, "dialog.project.open.selectFolder.title", "Abrir proyecto existente"));
        setInitialDirectoryIfValid(chooser, initialDirectory);
        File carpeta             = chooser.showDialog(parentStage);

        if (carpeta != null && carpeta.isDirectory()) {
            return carpeta;
        }

        return null;
    }

    private String msg(ResourceBundle bundle, String key, String fallback) {
        if (bundle == null) return fallback;
        try {
            return bundle.getString(key);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String atariVariantLabel(ResourceBundle bundle, AtariBasicVariant variant) {
        return switch (variant) {
            case XL -> msg(bundle, "dialog.project.new.atari.variant.xl", "Atari BASIC XL");
            case XE -> msg(bundle, "dialog.project.new.atari.variant.xe", "Atari BASIC XE");
            default -> msg(bundle, "dialog.project.new.atari.variant.standard", "Atari BASIC");
        };
    }

    /**
     * Maneja la acciÃ³n de crear una nueva pestaÃ±a.
     * @param event Evento de acciÃ³n.
     * @param newFileCounter Contador para nombrar nuevos archivos sin guardar.
     * @param tabPane TabPane donde se aÃ±adirÃ¡ la nueva pestaÃ±a.
     * @param tabFileMap Mapa que asocia pestaÃ±as a archivos.
     * @param syntaxHighlighter Resaltador de sintaxis a utilizar.
     */
    public void onNewTab(ActionEvent event, int newFileCounter, TabPane tabPane, Map<Tab, File> tabFileMap, SyntaxHighlighter syntaxHighlighter) {
        String tabName = "nuevo" + newFileCounter + ".c";
        UserActionMonitor.newTabCreated(tabName);
        addNewTab(null, "",  tabFileMap, syntaxHighlighter, tabPane, newFileCounter);
    }

    private void setInitialDirectoryIfValid(DirectoryChooser chooser, File initialDirectory) {
        if (chooser == null || initialDirectory == null || !initialDirectory.exists() || !initialDirectory.isDirectory()) {
            return;
        }

        try {
            chooser.setInitialDirectory(initialDirectory);
        } catch (Exception ignored) {
        }
    }

    public boolean isMarkdownFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) return false;
        String normalized = fileName.toLowerCase();
        return normalized.endsWith(".md") || normalized.endsWith(".markdown");
    }

    private void setMarkdownPreviewVisible(Tab tab, Node editorNode, WebView previewView, boolean previewVisible) {
        if (tab != null) {
            tab.getProperties().put(TAB_PROP_MARKDOWN_PREVIEW, Boolean.valueOf(previewVisible));
        }

        if (editorNode != null) {
            editorNode.setVisible(!previewVisible);
            editorNode.setManaged(!previewVisible);
        }

        if (previewView != null) {
            previewView.setVisible(previewVisible);
            previewView.setManaged(previewVisible);
        }
    }

    private void updateMarkdownPreview(WebView previewView, String markdownText, String title) {
        if (previewView == null) return;

        WebEngine engine = previewView.getEngine();
        engine.loadContent(renderMarkdownToHtml(title, markdownText), "text/html");
    }

    private String renderMarkdownToHtml(String title, String markdownText) {
        String body = markdownToHtml(markdownText != null ? markdownText : "");
        String safeTitle = escapeHtml(title != null && !title.isBlank() ? title : "Markdown");
        return "<!doctype html><html><head><meta charset=\"utf-8\">"
            + "<style>"
            + "body{font-family:Segoe UI,Arial,sans-serif;margin:24px;line-height:1.5;color:#1f2937;background:#fff;}"
            + "h1,h2,h3,h4,h5,h6{margin:1em 0 0.5em;}"
            + "pre{background:#f6f8fa;padding:12px;border-radius:8px;overflow:auto;}"
            + "code{font-family:Consolas,monospace;background:#f6f8fa;padding:0 4px;border-radius:4px;}"
            + "blockquote{border-left:4px solid #d0d7de;margin:0;padding:0 0 0 12px;color:#57606a;}"
            + "ul,ol{margin:0 0 1em 1.5em;}"
            + "a{color:#0969da;text-decoration:none;}"
            + "table{border-collapse:collapse;margin:1em 0;}"
            + "th,td{border:1px solid #d0d7de;padding:6px 10px;}"
            + "hr{border:0;border-top:1px solid #d0d7de;margin:1em 0;}"
            + ".meta{color:#6b7280;font-size:12px;margin-bottom:12px;}"
            + "</style></head><body>"
            + "<div class=\"meta\">" + safeTitle + "</div>"
            + body
            + "</body></html>";
    }

    private String markdownToHtml(String markdownText) {
        String[] lines = (markdownText != null ? markdownText : "").replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        StringBuilder html = new StringBuilder();
        boolean inUl = false;
        boolean inOl = false;
        boolean inCode = false;

        for (String line : lines) {
            String trimmed = line.trim();

            if (trimmed.startsWith("```")) {
                if (inCode) {
                    html.append("</code></pre>");
                    inCode = false;
                } else {
                    closeLists(html, inUl, inOl);
                    inUl = false;
                    inOl = false;
                    html.append("<pre><code>");
                    inCode = true;
                }
                continue;
            }

            if (inCode) {
                html.append(escapeHtml(line)).append("\n");
                continue;
            }

            if (trimmed.isEmpty()) {
                closeLists(html, inUl, inOl);
                inUl = false;
                inOl = false;
                continue;
            }

            if (trimmed.startsWith("#")) {
                closeLists(html, inUl, inOl);
                inUl = false;
                inOl = false;
                int level = 0;
                while (level < trimmed.length() && trimmed.charAt(level) == '#') level++;
                level = Math.min(6, Math.max(1, level));
                String text = trimmed.substring(level).trim();
                html.append("<h").append(level).append(">")
                    .append(renderInlineMarkdown(text))
                    .append("</h").append(level).append(">");
                continue;
            }

            if (trimmed.startsWith(">")) {
                closeLists(html, inUl, inOl);
                inUl = false;
                inOl = false;
                html.append("<blockquote>").append(renderInlineMarkdown(trimmed.substring(1).trim())).append("</blockquote>");
                continue;
            }

            if (trimmed.matches("[-*+]\\s+.+")) {
                if (!inUl) {
                    closeLists(html, inUl, inOl);
                    inOl = false;
                    html.append("<ul>");
                    inUl = true;
                }
                html.append("<li>").append(renderInlineMarkdown(trimmed.substring(2).trim())).append("</li>");
                continue;
            }

            if (trimmed.matches("\\d+\\.\\s+.+")) {
                if (!inOl) {
                    closeLists(html, inUl, inOl);
                    inUl = false;
                    html.append("<ol>");
                    inOl = true;
                }
                int dot = trimmed.indexOf('.');
                html.append("<li>").append(renderInlineMarkdown(trimmed.substring(dot + 1).trim())).append("</li>");
                continue;
            }

            closeLists(html, inUl, inOl);
            inUl = false;
            inOl = false;
            html.append("<p>").append(renderInlineMarkdown(trimmed)).append("</p>");
        }

        if (inCode) {
            html.append("</code></pre>");
        }
        closeLists(html, inUl, inOl);
        return html.toString();
    }

    private void closeLists(StringBuilder html, boolean inUl, boolean inOl) {
        if (inUl) html.append("</ul>");
        if (inOl) html.append("</ol>");
    }

    private String renderInlineMarkdown(String text) {
        if (text == null || text.isEmpty()) return "";

        String escaped = escapeHtml(text);
        escaped = escaped.replaceAll("`([^`]+)`", "<code>$1</code>");
        escaped = escaped.replaceAll("\\*\\*([^*]+)\\*\\*", "<strong>$1</strong>");
        escaped = escaped.replaceAll("(?<!\\*)\\*([^*]+)\\*(?!\\*)", "<em>$1</em>");
        escaped = escaped.replaceAll("(?<!_)_([^_]+)_(?!_)", "<em>$1</em>");
        escaped = escaped.replaceAll("\\[([^\\]]+)\\]\\(([^\\)]+)\\)", "<a href=\"$2\">$1</a>");
        return escaped;
    }

    private String escapeHtml(String value) {
        if (value == null || value.isEmpty()) return "";
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;");
    }

    // ---------------------------------------------------------------------
    // Edición profesional: breadcrumbs, Ln/Col, auto-cierre, atajos de línea
    // ---------------------------------------------------------------------

    private HBox buildBreadcrumbBar() {
        HBox bar = new HBox();
        bar.getStyleClass().add("breadcrumb-bar");
        bar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return bar;
    }

    private static String baseTitleOf(Tab tab) {
        Object t = tab.getProperties().get(TAB_PROP_BASE_TITLE);
        return t instanceof String ? (String) t : (tab.getText() != null ? tab.getText() : "");
    }

    private void updateCursorStatus(TabPane tabPane, Tab tab) {
        if (cursorStatusLabel == null || tabPane == null) return;
        if (tabPane.getSelectionModel().getSelectedItem() != tab) return;
        updateCursorStatus(tabPane);
    }

    /** Aplica los atajos estándar de edición de línea y el auto-cierre de pares. */
    private void attachProfessionalEditingKeys(CodeArea codeArea) {
        codeArea.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            boolean ctrlLike = event.isControlDown() || event.isMetaDown();
            KeyCode code = event.getCode();

            if (ctrlLike && event.isShiftDown() && !event.isAltDown() && code == KeyCode.K) {
                deleteSelectedLines(codeArea);
                event.consume();
                return;
            }
            if (ctrlLike && !event.isShiftDown() && !event.isAltDown() && code == KeyCode.D) {
                duplicateSelectedLines(codeArea);
                event.consume();
                return;
            }
            if (event.isAltDown() && !ctrlLike && (code == KeyCode.UP || code == KeyCode.DOWN)) {
                boolean up = code == KeyCode.UP;
                if (event.isShiftDown()) {
                    duplicateSelectedLines(codeArea);
                } else {
                    moveSelectedLines(codeArea, up);
                }
                event.consume();
                return;
            }
            if (!ctrlLike && !event.isAltDown() && isPlainTypingChar(event)) {
                handleAutoCloseAndSkip(codeArea, event);
            }
        });
    }

    private static boolean isPlainTypingChar(KeyEvent event) {
        String t = event.getText();
        return t != null && t.length() == 1
            && event.getCode() != KeyCode.UNDEFINED
            && !Character.isISOControl(t.charAt(0));
    }

    private void handleAutoCloseAndSkip(CodeArea area, KeyEvent event) {
        char c = event.getText().charAt(0);
        int cp = area.getCaretPosition();
        String text = area.getText();
        if (area.getSelection().getLength() > 0) return;
        if (isOpenBracket(c)) {
            area.insertText(cp, String.valueOf(c) + closingOf(c));
            area.moveTo(cp + 1);
            area.requestFollowCaret();
            event.consume();
        } else if (c == '"') {
            area.insertText(cp, "\"\"");
            area.moveTo(cp + 1);
            area.requestFollowCaret();
            event.consume();
        } else if (c == '\'') {
            char after = cp < text.length() ? text.charAt(cp) : '\0';
            if (!Character.isLetterOrDigit(after)) {
                area.insertText(cp, "''");
                area.moveTo(cp + 1);
                area.requestFollowCaret();
                event.consume();
            }
        } else if (isCloseBracket(c)) {
            if (cp < text.length() && text.charAt(cp) == c) {
                area.moveTo(cp + 1);
                area.requestFollowCaret();
                event.consume();
            }
        }
    }

    private static int[] lineBlockBounds(CodeArea area) {
        int n = area.getParagraphs().size();
        int ss = area.getSelection().getStart();
        int se = area.getSelection().getEnd();
        var sp = area.offsetToPosition(ss, TwoDimensional.Bias.Forward);
        var ep = area.offsetToPosition(se, TwoDimensional.Bias.Forward);
        int firstP = sp.getMajor();
        int lastP = ep.getMajor();
        int start = lineStartOffset(area, firstP);
        int end = lastP + 1 < n ? lineStartOffset(area, lastP + 1) : area.getLength();
        return new int[] { start, end, firstP, lastP };
    }

    private static int lineStartOffset(CodeArea area, int paragraph) {
        int n = area.getParagraphs().size();
        if (n == 0) return 0;
        if (paragraph >= n) return area.getLength();
        if (paragraph < 0) return 0;
        return area.position(paragraph, 0).toOffset();
    }

    private void moveSelectedLines(CodeArea area, boolean up) {
        int[] b = lineBlockBounds(area);
        int start = b[0], end = b[1], firstP = b[2], lastP = b[3];
        int n = area.getParagraphs().size();
        String text = area.getText();
        if (up && firstP > 0) {
            int targetStart = lineStartOffset(area, firstP - 1);
            String targetLine = text.substring(targetStart, start);
            String blockLine = text.substring(start, end);
            area.replaceText(targetStart, end, blockLine + targetLine);
            area.selectRange(targetStart, targetStart + blockLine.length());
            area.moveTo(targetStart);
            area.requestFollowCaret();
        } else if (!up && lastP < n - 1) {
            int targetEnd = lastP + 2 < n ? lineStartOffset(area, lastP + 2) : area.getLength();
            String targetLine = text.substring(end, targetEnd);
            String blockLine = text.substring(start, end);
            area.replaceText(start, targetEnd, targetLine + blockLine);
            int newStart = start + targetLine.length();
            area.selectRange(newStart, newStart + blockLine.length());
            area.moveTo(newStart);
            area.requestFollowCaret();
        }
    }

    void duplicateSelectedLines(CodeArea area) {
        int[] b = lineBlockBounds(area);
        int start = b[0], end = b[1];
        int caret = area.getCaretPosition();
        boolean hadSelection = area.getSelection().getLength() > 0;
        String block = area.getText().substring(start, end);
        boolean endsWithNewline = block.endsWith("\n");
        String insertion = endsWithNewline ? block : "\n" + block;
        int newStart = end + (endsWithNewline ? 0 : 1);
        area.insertText(end, insertion);
        int copyEnd = Math.min(newStart + block.length(), area.getLength());
        int relativeCaret = Math.max(0, Math.min(caret - start, block.length()));
        int newCaret = Math.min(newStart + relativeCaret, area.getLength());
        if (hadSelection && copyEnd > newStart) {
            area.selectRange(newStart, copyEnd);
        } else {
            area.moveTo(newCaret);
        }
        area.requestFollowCaret();
    }

    private void deleteSelectedLines(CodeArea area) {
        int[] b = lineBlockBounds(area);
        int start = b[0], end = b[1], firstP = b[2];
        area.deleteText(start, end);
        int n = area.getParagraphs().size();
        int target = lineStartOffset(area, Math.min(firstP, Math.max(0, n - 1)));
        area.moveTo(Math.min(target, area.getLength()));
        area.requestFollowCaret();
    }

    private StyleSpans<Collection<String>> applyExtraStyles(StyleSpans<Collection<String>> base, List<TextStyleRange> extras) {
        if (extras == null || extras.isEmpty()) return base;
        List<TextStyleRange> sorted = new ArrayList<>(extras);
        sorted.sort((a1, b1) -> Integer.compare(a1.start, b1.start));
        StyleSpansBuilder<Collection<String>> builder = new StyleSpansBuilder<>();
        int pos = 0;
        for (StyleSpan<Collection<String>> span : base) {
            int s = pos;
            int e = pos + span.getLength();
            TreeSet<Integer> cuts = new TreeSet<>();
            cuts.add(s);
            cuts.add(e);
            for (TextStyleRange r : sorted) {
                if (r.end <= s || r.start >= e) continue;
                cuts.add(Math.max(r.start, s));
                cuts.add(Math.min(r.end, e));
            }
            java.util.Iterator<Integer> it = cuts.iterator();
            it.next();
            int prev = s;
            while (it.hasNext()) {
                int cut = it.next();
                if (cut <= prev) continue;
                Set<String> cls = new HashSet<>(span.getStyle());
                for (TextStyleRange r : sorted) {
                    if (r.start <= prev && r.end >= cut) {
                        cls.addAll(r.classes);
                    }
                }
                builder.add(new StyleSpan<>(cls, cut - prev));
                prev = cut;
            }
            pos = e;
        }
        return builder.create();
    }

    private static int[] findMatchingBracket(String text, int caret) {
        if (text == null || text.isEmpty()) return null;
        int n = text.length();
        int idx = -1;
        char at = caret >= 0 && caret < n ? text.charAt(caret) : '\0';
        char prev = caret > 0 && caret - 1 < n ? text.charAt(caret - 1) : '\0';
        if (isOpenBracket(prev) || isCloseBracket(prev)) {
            idx = caret - 1;
        } else if (isOpenBracket(at) || isCloseBracket(at)) {
            idx = caret;
        }
        if (idx < 0) return null;
        char ch = text.charAt(idx);
        if (isOpenBracket(ch)) {
            char close = closingOf(ch);
            int depth = 1;
            for (int i = idx + 1; i < n; i++) {
                char c = text.charAt(i);
                if (c == ch) depth++;
                else if (c == close && --depth == 0) return new int[] { idx, i };
            }
            return null;
        }
        char open = openingOf(ch);
        int depth = 1;
        for (int i = idx - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (c == ch) depth++;
            else if (c == open && --depth == 0) return new int[] { i, idx };
        }
        return null;
    }

    private static boolean isOpenBracket(char c) {
        return c == '(' || c == '[' || c == '{';
    }

    private static boolean isCloseBracket(char c) {
        return c == ')' || c == ']' || c == '}';
    }

    private static char closingOf(char c) {
        switch (c) {
            case '(': return ')';
            case '[': return ']';
            case '{': return '}';
            default: return c;
        }
    }

    private static char openingOf(char c) {
        switch (c) {
            case ')': return '(';
            case ']': return '[';
            case '}': return '{';
            default: return c;
        }
    }

    private static final class TextStyleRange {
        final int start;
        final int end;
        final List<String> classes;

        TextStyleRange(int start, int end, List<String> classes) {
            this.start = start;
            this.end = end;
            this.classes = classes;
        }
    }

    public static class CodeMinimapPane extends javafx.scene.layout.Pane {
        private final CodeArea codeArea;
        private final javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas(90, 600);
        private final javafx.animation.PauseTransition redraw = new javafx.animation.PauseTransition(
                javafx.util.Duration.millis(90));
        private EditorTheme editorTheme;

        public CodeMinimapPane(CodeArea codeArea) {
            this.codeArea = codeArea;
            getStyleClass().add("code-minimap");
            getChildren().add(canvas);
            setMinWidth(90);
            setMaxWidth(90);
            setCursor(Cursor.HAND);
            prefWidthProperty().bind(widthProperty());
            canvas.widthProperty().bind(widthProperty());
            canvas.heightProperty().bind(heightProperty());

            redraw.setOnFinished(e -> drawMinimap());
            codeArea.textProperty().addListener((obs, oldV, newV) -> scheduleDraw());
            codeArea.estimatedScrollYProperty().addListener((obs, oldV, newV) -> scheduleDraw());
            heightProperty().addListener((obs, oldV, newV) -> scheduleDraw());
            widthProperty().addListener((obs, oldV, newV) -> scheduleDraw());

            setOnMousePressed(this::navigate);
            setOnMouseDragged(this::navigate);
            drawMinimap();
        }

        public void setEditorTheme(EditorTheme theme) {
            this.editorTheme = theme;
            scheduleDraw();
        }

        public void scheduleDraw() {
            if (!isVisible() || !isManaged()) return;
            redraw.stop();
            redraw.playFromStart();
        }

        public void drawMinimap() {
            javafx.scene.canvas.GraphicsContext gc = canvas.getGraphicsContext2D();
            double w = getWidth();
            double h = getHeight();
            if (w <= 0 || h <= 0) return;

            var paragraphs = codeArea.getParagraphs();
            int total = paragraphs.size();

            javafx.scene.paint.Color background = color(EditorTheme.KEY_EDITOR_BACKGROUND,
                    javafx.scene.paint.Color.web("#1e1e1e"));
            javafx.scene.paint.Color foreground = color(EditorTheme.KEY_EDITOR_TEXT,
                    javafx.scene.paint.Color.web("#858585"));
            gc.setFill(background);
            gc.fillRect(0, 0, w, h);
            if (total == 0) return;

            double lineHeight = Math.max(2.0, h / Math.max(1, total));
            gc.setFill(withOpacity(foreground, 0.55));
            for (int i = 0; i < total; i++) {
                String text = paragraphs.get(i).getText();
                if (text == null || text.isBlank()) continue;
                double y = i * lineHeight;
                double lineW = Math.min(w - 10, text.length() * 1.5);
                gc.fillRect(5, y, Math.max(4, lineW), Math.max(1.5, lineHeight - 0.5));
            }

            double editorHeight = Math.max(1, codeArea.getHeight());
            double totalHeight = codeArea.totalHeightEstimateProperty().getValue();
            double scrollY = codeArea.estimatedScrollYProperty().getValue();
            double viewRatio = Math.min(1.0, editorHeight / Math.max(totalHeight, editorHeight));
            double thumbHeight = Math.max(12, h * viewRatio);
            double travel = Math.max(1, totalHeight - editorHeight);
            double thumbY = Math.max(0, Math.min(h - thumbHeight,
                    (Double.isFinite(scrollY) ? scrollY : 0.0) / travel * (h - thumbHeight)));

            javafx.scene.paint.Color accent = color(EditorTheme.KEY_CURRENT_LINE,
                    color(EditorTheme.KEY_SELECTION, javafx.scene.paint.Color.web("#3b82f6", 0.35)));
            gc.setFill(withOpacity(accent, 0.22));
            gc.setStroke(withOpacity(accent, 0.75));
            gc.setLineWidth(1.0);
            gc.fillRect(2, thumbY, w - 4, thumbHeight);
            gc.strokeRect(2, thumbY, w - 4, thumbHeight);
        }

        private void navigate(javafx.scene.input.MouseEvent event) {
            double ratio = Math.max(0, Math.min(1.0, event.getY() / Math.max(1, getHeight())));
            int total = Math.max(1, codeArea.getParagraphs().size());
            int paragraph = Math.max(0, Math.min((int) Math.round(ratio * (total - 1)), total - 1));
            codeArea.showParagraphAtTop(paragraph);
            codeArea.moveTo(paragraph, 0);
            scheduleDraw();
        }

        private javafx.scene.paint.Color color(String key, javafx.scene.paint.Color fallback) {
            if (editorTheme == null) return fallback;
            String value = editorTheme.getColor(key);
            if (value == null || value.isBlank()) return fallback;
            try {
                return javafx.scene.paint.Color.web(value);
            } catch (Exception ex) {
                return fallback;
            }
        }

        private javafx.scene.paint.Color withOpacity(javafx.scene.paint.Color color, double opacity) {
            return new javafx.scene.paint.Color(color.getRed(), color.getGreen(), color.getBlue(), opacity);
        }
    }
}
