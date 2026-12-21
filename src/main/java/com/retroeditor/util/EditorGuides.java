package com.retroeditor.util;

import java.util.Optional;

import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;

import com.retroeditor.service.IndentGuideService;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;

/**
 * Capa transparente encima del editor que dibuja la regla de columna
 * (p. ej. a 80 caracteres, o a 32 para el ancho de pantalla del Spectrum) y
 * las guias verticales de sangria. No recibe el raton.
 */
public final class EditorGuides {

    private static final String PROPERTY = "samaruc.editorGuides";
    // La capa no hereda la hoja de estilos del editor (va en el CodeArea): un gris
    // semitransparente se ve igual de discreto en el tema oscuro y en el clasico.
    private static final Color RULER_COLOR = Color.rgb(128, 128, 128, 0.45);
    private static final Color GUIDE_COLOR = Color.rgb(128, 128, 128, 0.25);

    /** Que se dibuja: columna de la regla (0 = sin regla) y guias de sangria. */
    public record Settings(int rulerColumn, boolean indentGuides) {
        public static final Settings NONE = new Settings(0, false);

        boolean isEmpty() {
            return rulerColumn <= 0 && !indentGuides;
        }
    }

    private final CodeArea area;
    private final Pane overlay = new Pane();
    private Settings settings = Settings.NONE;
    private boolean refreshPending;

    private EditorGuides(CodeArea area) {
        this.area = area;
        overlay.setMouseTransparent(true);
        overlay.setManaged(true);
        overlay.getStyleClass().add("editor-guides");
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(overlay.widthProperty());
        clip.heightProperty().bind(overlay.heightProperty());
        overlay.setClip(clip);

        area.estimatedScrollXProperty().addListener((obs, a, b) -> scheduleRefresh());
        area.estimatedScrollYProperty().addListener((obs, a, b) -> scheduleRefresh());
        area.widthProperty().addListener((obs, a, b) -> scheduleRefresh());
        area.heightProperty().addListener((obs, a, b) -> scheduleRefresh());
        area.styleProperty().addListener((obs, a, b) -> scheduleRefresh());
        area.plainTextChanges().subscribe(change -> scheduleRefresh());
        area.sceneProperty().addListener((obs, a, b) -> scheduleRefresh());
    }

    /**
     * Pone la capa de guias sobre {@code scrollPane} y devuelve el nodo que hay
     * que colocar en su lugar en el layout.
     */
    public static Node wrap(VirtualizedScrollPane<CodeArea> scrollPane, Settings settings) {
        CodeArea area = scrollPane.getContent();
        EditorGuides guides = new EditorGuides(area);
        area.getProperties().put(PROPERTY, guides);
        guides.setSettings(settings);
        StackPane stack = new StackPane(scrollPane, guides.overlay);
        stack.getStyleClass().add("editor-guides-stack");
        return stack;
    }

    public static Optional<EditorGuides> of(CodeArea area) {
        if (area == null) return Optional.empty();
        Object stored = area.getProperties().get(PROPERTY);
        return stored instanceof EditorGuides guides ? Optional.of(guides) : Optional.empty();
    }

    public Settings getSettings() {
        return settings;
    }

    public void setSettings(Settings settings) {
        this.settings = settings != null ? settings : Settings.NONE;
        scheduleRefresh();
    }

    private void scheduleRefresh() {
        if (refreshPending) return;
        refreshPending = true;
        // Tras la pasada de layout, cuando los parrafos visibles ya tienen posicion.
        Platform.runLater(() -> {
            refreshPending = false;
            refresh();
        });
    }

    /** Vuelve a dibujar las guias segun lo que se ve ahora en el editor. */
    void refresh() {
        overlay.getChildren().clear();
        if (settings.isEmpty() || area.getScene() == null || area.getParagraphs().isEmpty()) return;
        Metrics metrics = metrics();
        if (metrics == null) return;
        Point2D origin = overlay.localToScreen(0, 0);
        if (origin == null) return;
        double height = overlay.getHeight();
        double leftLimit = metrics.textStartX() - origin.getX();

        if (settings.indentGuides()) drawIndentGuides(metrics, origin, leftLimit);
        if (settings.rulerColumn() > 0) {
            double x = metrics.columnX(settings.rulerColumn()) - origin.getX();
            if (x >= leftLimit) {
                Line ruler = new Line(x, 0, x, height);
                ruler.getStyleClass().add("editor-column-ruler");
                ruler.setStroke(RULER_COLOR);
                overlay.getChildren().add(ruler);
            }
        }
    }

    private void drawIndentGuides(Metrics metrics, Point2D origin, double leftLimit) {
        int visible = area.getVisibleParagraphs().size();
        if (visible == 0) return;
        int first = area.visibleParToAllParIndex(0);
        int last = area.visibleParToAllParIndex(visible - 1);
        int[] levels = IndentGuideService.guideLevels(
            p -> area.getParagraph(p).getText(), area.getParagraphs().size(), first, last);

        for (int v = 0; v < visible; v++) {
            int paragraph = area.visibleParToAllParIndex(v);
            int levelsHere = levels[paragraph - first];
            if (levelsHere <= 0) continue;
            Optional<Bounds> bounds = area.getParagraphBoundsOnScreen(paragraph);
            if (bounds.isEmpty()) continue;
            double top = bounds.get().getMinY() - origin.getY();
            double bottom = bounds.get().getMaxY() - origin.getY();
            for (int level = 0; level < levelsHere; level++) {
                double x = metrics.columnX(level * IndentGuideService.INDENT_SIZE) - origin.getX() + 0.5;
                if (x < leftLimit) continue;
                Line guide = new Line(x, top, x, bottom);
                guide.getStyleClass().add("editor-indent-guide");
                guide.setStroke(GUIDE_COLOR);
                overlay.getChildren().add(guide);
            }
        }
    }

    /** Posicion en pantalla de la columna 0 y ancho de un caracter (fuente monoespaciada). */
    private record Metrics(double column0X, double charWidth, double textStartX) {
        double columnX(int column) {
            return column0X + column * charWidth;
        }
    }

    private Metrics metrics() {
        int visible = area.getVisibleParagraphs().size();
        for (int v = 0; v < visible; v++) {
            int paragraph = area.visibleParToAllParIndex(v);
            String text = area.getParagraph(paragraph).getText();
            int tab = text.indexOf('\t');
            int usable = tab < 0 ? text.length() : tab;
            if (usable == 0) continue;
            int lineStart = area.getAbsolutePosition(paragraph, 0);
            Optional<Bounds> first = area.getCharacterBoundsOnScreen(lineStart, lineStart + 1);
            if (first.isEmpty() || first.get().getWidth() <= 0) continue;
            // La caja de cada caracter trae un margen a cada lado: el ancho real es la
            // distancia entre cajas consecutivas, y el borde del texto, el centro del margen.
            double advance = first.get().getWidth();
            if (usable > 1) {
                Optional<Bounds> lastChar = area.getCharacterBoundsOnScreen(lineStart + usable - 1, lineStart + usable);
                if (lastChar.isPresent()
                        // Con ajuste de linea el ultimo caracter puede estar en otra fila.
                        && Math.abs(lastChar.get().getMinY() - first.get().getMinY()) < 1) {
                    advance = (lastChar.get().getMinX() - first.get().getMinX()) / (usable - 1);
                }
            }
            if (advance <= 0) continue;
            double column0 = first.get().getMinX() + (first.get().getWidth() - advance) / 2;
            return new Metrics(column0, advance, textStartX(column0));
        }
        return null;
    }

    /** Borde izquierdo del texto en pantalla: lo que quede a la izquierda es el margen de numeros. */
    private double textStartX(double column0X) {
        double scrollX = area.getEstimatedScrollX();
        return column0X + scrollX;
    }
}
