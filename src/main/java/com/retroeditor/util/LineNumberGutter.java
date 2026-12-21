package com.retroeditor.util;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import org.fxmisc.richtext.CodeArea;
import org.reactfx.collection.LiveList;
import org.reactfx.value.Val;

/**
 * Instala el gutter de numeros de linea de los editores.
 *
 * <p>El ancho del gutter se reserva para un minimo fijo de digitos, de modo que
 * el texto no cambia de posicion horizontal cuando el programa crece y pasa de
 * dos a tres cifras (o de tres a cuatro). Ese ancho se mide con la fuente real
 * del numero y el numero se alinea a la derecha sin rellenarlo con espacios:
 * en una fuente proporcional un espacio es mas estrecho que una cifra, y cada
 * linea acababa con un margen de ancho distinto que desplazaba el codigo.
 * Las marcas de diagnostico de compilacion se mantienen aunque los numeros
 * esten ocultos.</p>
 */
public final class LineNumberGutter {

    /** Digitos reservados como minimo para evitar saltos de alineacion. */
    public static final int MIN_DIGITS = 4;

    private static final String ARGS_KEY = "samaruc.gutter.args";
    private static final String DEBUG_KEY = "samaruc.gutter.debug";

    /**
     * Marcas del depurador en el margen (lineas desde 1).
     *
     * @param hasBreakpoint si la linea tiene breakpoint
     * @param executionLine linea donde esta parado el programa, o 0
     * @param onToggle      clic en el margen de una linea
     */
    public record DebugMarkers(IntPredicate hasBreakpoint, IntSupplier executionLine, IntConsumer onToggle) {
    }

    private record Args(boolean showLineNumbers, Set<Integer> errors, Set<Integer> warnings) {
    }

    /** Activa las marcas del depurador en {@code area} (null las quita) y repinta el margen. */
    public static void setDebugMarkers(CodeArea area, DebugMarkers markers) {
        if (area == null) return;
        if (markers == null) area.getProperties().remove(DEBUG_KEY);
        else area.getProperties().put(DEBUG_KEY, markers);
        refresh(area);
    }

    /** Repinta el margen con los ultimos argumentos (tras cambiar breakpoints o la linea en ejecucion). */
    public static void refresh(CodeArea area) {
        if (area == null) return;
        Object stored = area.getProperties().get(ARGS_KEY);
        Args args = stored instanceof Args a ? a : new Args(true, Set.of(), Set.of());
        apply(area, args.showLineNumbers(), args.errors(), args.warnings());
    }

    private LineNumberGutter() {
    }

    /**
     * Aplica el gutter sin marcas de diagnostico.
     *
     * @param area editor sobre el que actuar; puede ser {@code null}
     * @param showLineNumbers {@code true} para mostrar los numeros de linea
     */
    public static void apply(CodeArea area, boolean showLineNumbers) {
        apply(area, showLineNumbers, Collections.emptySet(), Collections.emptySet());
    }

    /**
     * Aplica el gutter respetando las lineas con errores o avisos.
     *
     * @param area editor sobre el que actuar; puede ser {@code null}
     * @param showLineNumbers {@code true} para mostrar los numeros de linea
     * @param errorLines lineas (base 1) con errores de compilacion
     * @param warningLines lineas (base 1) con avisos de compilacion
     */
    public static void apply(CodeArea area, boolean showLineNumbers,
                             Set<Integer> errorLines, Set<Integer> warningLines) {
        if (area == null) {
            return;
        }

        Set<Integer> errors = errorLines != null ? errorLines : Collections.emptySet();
        Set<Integer> warnings = warningLines != null ? warningLines : Collections.emptySet();
        area.getProperties().put(ARGS_KEY, new Args(showLineNumbers, Set.copyOf(errors), Set.copyOf(warnings)));
        Object storedDebug = area.getProperties().get(DEBUG_KEY);
        DebugMarkers debug = storedDebug instanceof DebugMarkers d ? d : null;
        com.retroeditor.service.LineBookmarks bookmarks = EditorBookmarks.of(area)
                .filter(b -> !b.isEmpty()).orElse(null);
        boolean hasMarkers = !errors.isEmpty() || !warnings.isEmpty() || debug != null || bookmarks != null;

        if (!showLineNumbers && !hasMarkers) {
            area.setParagraphGraphicFactory(null);
            return;
        }

        IntFunction<Node> lineNumbers = showLineNumbers
                ? lineNumberFactory(area)
                : null;

        if (!hasMarkers) {
            area.setParagraphGraphicFactory(lineNumbers);
            return;
        }

        Set<Integer> safeErrors = new HashSet<>(errors);
        Set<Integer> safeWarnings = new HashSet<>(warnings);

        area.setParagraphGraphicFactory(paragraphIndex -> {
            Node lineNumberNode = lineNumbers != null ? lineNumbers.apply(paragraphIndex) : null;
            int line = paragraphIndex + 1;

            Label marker = new Label(" ");
            marker.getStyleClass().add("diag-gutter-marker");

            if (safeErrors.contains(line)) {
                marker.setText("\u25CF");
                marker.getStyleClass().add("diag-gutter-marker-error");
            } else if (safeWarnings.contains(line)) {
                marker.setText("\u25CF");
                marker.getStyleClass().add("diag-gutter-marker-warning");
            }
            DiagnosticMessages.messageFor(area, line)
                    .ifPresent(message -> marker.setTooltip(DiagnosticMessages.tooltip(message)));

            if (debug == null && lineNumberNode == null && bookmarks == null) {
                return marker;
            }

            HBox gutter = new HBox(4);
            gutter.setAlignment(Pos.CENTER_RIGHT);
            if (debug != null) {
                // Formas (no texto): ".code-area .text" del tema pinta el texto de cualquier etiqueta.
                Region breakpoint = new Region();
                breakpoint.getStyleClass().add("debug-gutter-marker");
                if (debug.executionLine().getAsInt() == line) {
                    breakpoint.getStyleClass().add("debug-gutter-execution");
                } else if (debug.hasBreakpoint().test(line)) {
                    breakpoint.getStyleClass().add("debug-gutter-breakpoint");
                }
                gutter.getChildren().add(breakpoint);
                gutter.setOnMouseClicked(event -> {
                    debug.onToggle().accept(line);
                    event.consume();
                });
                gutter.setCursor(javafx.scene.Cursor.HAND);
            }
            if (bookmarks != null) {
                // Hueco en todas las lineas para que el texto no se mueva.
                Region bookmark = new Region();
                bookmark.getStyleClass().add("bookmark-gutter-marker");
                if (bookmarks.contains(paragraphIndex)) {
                    bookmark.getStyleClass().add("bookmark-gutter-set");
                }
                gutter.getChildren().add(bookmark);
            }
            gutter.getChildren().add(marker);
            if (lineNumberNode != null) {
                gutter.getChildren().add(lineNumberNode);
            }
            return gutter;
        });
    }

    /**
     * Cifras que ocupa el gutter para un documento de {@code paragraphs} lineas:
     * las del ultimo numero, con un minimo de {@link #MIN_DIGITS}.
     */
    static int gutterDigits(int paragraphs) {
        int digits = Integer.toString(Math.max(1, paragraphs)).length();
        return Math.max(digits, MIN_DIGITS);
    }

    private static IntFunction<Node> lineNumberFactory(CodeArea area) {
        Val<Integer> paragraphCount = LiveList.sizeOf(area.getParagraphs());
        return paragraphIndex -> {
            Label lineNo = new Label(Integer.toString(paragraphIndex + 1));
            lineNo.getStyleClass().add("lineno");
            lineNo.setAlignment(Pos.TOP_RIGHT);
            // Todas las lineas reservan el mismo ancho (el de N cifras en la fuente
            // aplicada por CSS), asi el texto de todas empieza en la misma columna.
            Val<Double> width = Val.combine(
                    paragraphCount, lineNo.fontProperty(), lineNo.paddingProperty(),
                    (count, font, padding) -> digitsWidth(gutterDigits(count), font) + horizontal(padding));
            lineNo.minWidthProperty().bind(width.conditionOnShowing(lineNo));
            return lineNo;
        };
    }

    private static double digitsWidth(int digits, Font font) {
        Text probe = new Text("0".repeat(digits));
        if (font != null) probe.setFont(font);
        return Math.ceil(probe.getLayoutBounds().getWidth());
    }

    private static double horizontal(Insets padding) {
        return padding == null ? 0 : padding.getLeft() + padding.getRight();
    }
}
