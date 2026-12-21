package com.retroeditor.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.fxmisc.richtext.CaretNode;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.Selection;
import org.fxmisc.richtext.SelectionImpl;
import org.fxmisc.richtext.model.TwoDimensional.Bias;

import com.retroeditor.service.MultiRangeEditService;
import com.retroeditor.service.MultiRangeEditService.Range;

/**
 * Varias selecciones a la vez en un editor:
 * <ul>
 *   <li><b>Ocurrencias</b>: Alt+J anade la siguiente aparicion del texto
 *       seleccionado (o de la palabra del cursor) y Ctrl+Shift+L, todas.</li>
 *   <li><b>Columna</b>: Alt+arrastrar con el raton o Ctrl+Alt+Shift+flechas
 *       seleccionan un rectangulo, una seleccion por linea.</li>
 * </ul>
 * Lo primero que se escribe (o se borra, o se pega) sustituye todas las
 * selecciones de una vez, en un solo paso de deshacer; despues quedan cursores
 * normales de {@link MultiCursorManager}. Copiar junta los textos con saltos
 * de linea. Escape, un clic o cualquier otro cambio vuelven a una sola seleccion.
 */
public final class MultiSelection {

    private static final String KEY = "samaruc.multiSelection";

    private final CodeArea area;
    private final List<Selection<Collection<String>, String, Collection<String>>> extraSelections = new ArrayList<>();
    private final List<CaretNode> extraCarets = new ArrayList<>();
    /** Rangos extra (la seleccion principal es la del area). */
    private final List<Range> extras = new ArrayList<>();
    private String needle;
    private boolean wholeWord;
    private Range lastAdded;
    /** Esquina fija de la seleccion en columna: {linea, columna}; null fuera de ese modo. */
    private int[] columnAnchor;
    private int[] columnCursor;
    private boolean updating;
    private boolean swallowTyped;
    private int sequence;

    private MultiSelection(CodeArea area) {
        this.area = area;
    }

    /** Instala las selecciones multiples en {@code area} (una sola vez). */
    public static MultiSelection install(CodeArea area) {
        if (area == null) return null;
        Object stored = area.getProperties().get(KEY);
        if (stored instanceof MultiSelection existing) return existing;
        MultiSelection selection = new MultiSelection(area);
        area.getProperties().put(KEY, selection);
        selection.attach();
        return selection;
    }

    /** Las selecciones multiples de {@code area}, si estan instaladas. */
    public static Optional<MultiSelection> of(CodeArea area) {
        Object stored = area != null ? area.getProperties().get(KEY) : null;
        return stored instanceof MultiSelection s ? Optional.of(s) : Optional.empty();
    }

    /** Hay mas de una seleccion activa. */
    public boolean isActive() {
        return !extras.isEmpty() || columnAnchor != null;
    }

    /** Todas las selecciones (la principal primero). */
    public List<Range> ranges() {
        List<Range> all = new ArrayList<>();
        var primary = area.getSelection();
        all.add(new Range(primary.getStart(), primary.getEnd()));
        all.addAll(extras);
        return all;
    }

    // ---------------------------------------------------------------- ocurrencias

    /** Alt+J: anade la siguiente aparicion (o selecciona la palabra del cursor). */
    public void selectNextOccurrence() {
        if (!prepareNeedle()) return;
        Range from = lastAdded != null ? lastAdded : primaryRange();
        MultiRangeEditService.nextOccurrence(area.getText(), needle, from, ranges(), wholeWord)
                .ifPresent(range -> {
                    addExtra(range);
                    lastAdded = range;
                    area.showParagraphInViewport(paragraphOf(range.start()));
                });
    }

    /** Ctrl+Shift+L: selecciona todas las apariciones. */
    public void selectAllOccurrences() {
        if (!prepareNeedle()) return;
        List<Range> taken = ranges();
        for (Range range : MultiRangeEditService.allOccurrences(area.getText(), needle, wholeWord)) {
            boolean overlaps = taken.stream().anyMatch(t -> t.start() < range.end() && range.start() < t.end()
                    || t.equals(range));
            if (!overlaps) {
                addExtra(range);
                taken.add(range);
            }
        }
    }

    /** Fija el texto a buscar; con el cursor en una palabra, la selecciona primero. */
    private boolean prepareNeedle() {
        columnAnchor = null;
        if (needle != null && !extras.isEmpty()) return true;
        var selection = area.getSelection();
        if (selection.getLength() == 0) {
            Optional<Range> word = MultiRangeEditService.wordAt(area.getText(), area.getCaretPosition());
            if (word.isEmpty()) return false;
            runUpdating(() -> area.selectRange(word.get().start(), word.get().end()));
            needle = area.getSelectedText();
            wholeWord = true;
            lastAdded = null;
            // La primera pulsacion solo selecciona la palabra, como en VS Code.
            return false;
        }
        String selected = area.getSelectedText();
        if (selected.isEmpty() || selected.indexOf('\n') >= 0) return false;
        if (!selected.equals(needle)) {
            needle = selected;
            wholeWord = false;
            lastAdded = null;
        }
        return true;
    }

    // ---------------------------------------------------------------- columna

    private void startColumn(int line, int column) {
        clear();
        columnAnchor = new int[] {line, column};
        columnCursor = new int[] {line, column};
    }

    private void updateColumn(int line, int column) {
        if (columnAnchor == null) return;
        int lastLine = area.getParagraphs().size() - 1;
        columnCursor = new int[] {Math.max(0, Math.min(line, lastLine)), Math.max(0, column)};
        List<Range> block = MultiRangeEditService.columnRanges(
                columnAnchor[0], columnCursor[0], columnAnchor[1], columnCursor[1],
                p -> area.getAbsolutePosition(p, 0), area::getParagraphLength);
        int cursorLine = columnCursor[0];
        int top = Math.min(columnAnchor[0], cursorLine);
        runUpdating(() -> {
            removeExtras();
            Range primary = block.get(cursorLine - top);
            int length = area.getParagraphLength(cursorLine);
            int lineStart = area.getAbsolutePosition(cursorLine, 0);
            int anchorOffset = lineStart + Math.min(columnAnchor[1], length);
            int caretOffset = lineStart + Math.min(columnCursor[1], length);
            if (primary.length() == 0) area.moveTo(caretOffset);
            else area.selectRange(anchorOffset, caretOffset);
            for (int i = 0; i < block.size(); i++) {
                if (i != cursorLine - top) addExtraRaw(block.get(i));
            }
        });
    }

    /** Columna (en caracteres) bajo el punto {@code x, y} del area, aunque pase del final de la linea. */
    private int[] lineAndColumnAt(double x, double y) {
        int offset = area.hit(x, y).getInsertionIndex();
        var position = area.offsetToPosition(offset, Bias.Forward);
        int line = position.getMajor();
        int column = position.getMinor();
        Optional<double[]> metrics = textMetrics();
        Point2D screen = area.localToScreen(x, y);
        if (metrics.isPresent() && screen != null) {
            double left = metrics.get()[0];
            double width = metrics.get()[1];
            column = Math.max(0, (int) Math.round((screen.getX() - left) / width));
        }
        return new int[] {line, column};
    }

    /** {x de la columna 0 en pantalla, ancho de un caracter}, medidos en una linea visible. */
    private Optional<double[]> textMetrics() {
        int first = Math.max(0, area.firstVisibleParToAllParIndex());
        int last = Math.min(area.getParagraphs().size() - 1, area.lastVisibleParToAllParIndex());
        for (int p = first; p <= last; p++) {
            if (area.getParagraphLength(p) == 0) continue;
            int start = area.getAbsolutePosition(p, 0);
            Optional<Bounds> bounds = area.getCharacterBoundsOnScreen(start, start + 1);
            if (bounds.isPresent() && bounds.get().getWidth() > 0) {
                return Optional.of(new double[] {bounds.get().getMinX(), bounds.get().getWidth()});
            }
        }
        return Optional.empty();
    }

    // ---------------------------------------------------------------- edicion

    /** Sustituye cada seleccion por {@code text} y deja un cursor detras de cada una. */
    void replaceAll(String text) {
        List<Range> ranges = ranges();
        List<String> replacements = new ArrayList<>();
        for (int i = 0; i < ranges.size(); i++) replacements.add(text);
        apply(ranges, replacements);
    }

    private void delete(boolean forward) {
        List<Range> expanded = MultiRangeEditService.deletionRanges(ranges(), forward, area.getLength());
        List<Range> ranges = new ArrayList<>();
        List<String> replacements = new ArrayList<>();
        List<Range> kept = new ArrayList<>();
        for (Range r : expanded) {
            boolean overlaps = kept.stream().anyMatch(k -> k.start() < r.end() && r.start() < k.end());
            if (overlaps) continue;
            kept.add(r);
            ranges.add(r);
            replacements.add("");
        }
        apply(ranges, replacements);
    }

    private void paste() {
        Clipboard clipboard = Clipboard.getSystemClipboard();
        if (!clipboard.hasString()) return;
        String text = clipboard.getString().replace("\r\n", "\n");
        List<Range> ranges = ranges();
        String[] lines = text.split("\n", -1);
        if (lines.length > 1 && lines[lines.length - 1].isEmpty()) {
            lines = java.util.Arrays.copyOf(lines, lines.length - 1);
        }
        List<String> replacements = new ArrayList<>();
        List<Integer> order = MultiRangeEditService.sortedIndexes(ranges);
        for (int i = 0; i < ranges.size(); i++) replacements.add(text);
        if (lines.length == ranges.size()) {
            // Una linea del portapapeles para cada seleccion, en orden.
            for (int k = 0; k < order.size(); k++) replacements.set(order.get(k), lines[k]);
        }
        apply(ranges, replacements);
    }

    private void copy(boolean cut) {
        List<Range> ranges = ranges();
        StringBuilder sb = new StringBuilder();
        for (int index : MultiRangeEditService.sortedIndexes(ranges)) {
            Range r = ranges.get(index);
            if (sb.length() > 0) sb.append('\n');
            sb.append(area.getText(r.start(), r.end()));
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(sb.toString());
        Clipboard.getSystemClipboard().setContent(content);
        if (cut) delete(false);
    }

    /**
     * Aplica las sustituciones con un solo cambio del texto (un solo paso de
     * deshacer) y convierte las selecciones en cursores.
     */
    private void apply(List<Range> ranges, List<String> replacements) {
        if (ranges.isEmpty()) return;
        List<Integer> order = MultiRangeEditService.sortedIndexes(ranges);
        int min = ranges.get(order.get(0)).start();
        int max = ranges.stream().mapToInt(Range::end).max().orElse(min);
        String original = area.getText(min, max);
        StringBuilder sb = new StringBuilder();
        int cursor = min;
        for (int index : order) {
            Range r = ranges.get(index);
            sb.append(original, cursor - min, r.start() - min).append(replacements.get(index));
            cursor = r.end();
        }
        sb.append(original, cursor - min, max - min);
        List<Integer> carets = MultiRangeEditService.caretsAfterReplace(ranges, replacements);
        int primaryCaret = carets.get(order.indexOf(0));

        runUpdating(() -> {
            clear();
            // Un paso de deshacer propio: que no se junte con lo escrito antes ni despues.
            area.getUndoManager().preventMerge();
            area.replaceText(min, max, sb.toString());
            area.getUndoManager().preventMerge();
            area.moveTo(primaryCaret);
            for (int caret : carets) {
                if (caret != primaryCaret) MultiCursorManager.addCursorAt(area, caret);
            }
            area.requestFollowCaret();
        });
    }

    // ---------------------------------------------------------------- estado

    /** Vuelve a una sola seleccion (la principal se conserva). */
    public void clear() {
        removeExtras();
        needle = null;
        lastAdded = null;
        columnAnchor = null;
        columnCursor = null;
    }

    private Range primaryRange() {
        var selection = area.getSelection();
        return new Range(selection.getStart(), selection.getEnd());
    }

    private void addExtra(Range range) {
        runUpdating(() -> addExtraRaw(range));
    }

    private void addExtraRaw(Range range) {
        extras.add(range);
        if (range.length() > 0) {
            var selection = new SelectionImpl<>("multi-selection-" + (++sequence), area, range.start(), range.end());
            if (area.addSelection(selection)) extraSelections.add(selection);
        } else {
            CaretNode caret = new CaretNode("multi-selection-caret-" + (++sequence), area, range.start());
            caret.getStyleClass().add("multi-caret");
            if (area.addCaret(caret)) extraCarets.add(caret);
        }
    }

    private void removeExtras() {
        for (var selection : extraSelections) {
            area.removeSelection(selection);
            selection.dispose();
        }
        for (CaretNode caret : extraCarets) {
            area.removeCaret(caret);
            caret.dispose();
        }
        extraSelections.clear();
        extraCarets.clear();
        extras.clear();
    }

    private void runUpdating(Runnable action) {
        boolean previous = updating;
        updating = true;
        try {
            action.run();
        } finally {
            updating = previous;
        }
    }

    private int paragraphOf(int offset) {
        return area.offsetToPosition(offset, Bias.Forward).getMajor();
    }

    // ---------------------------------------------------------------- eventos

    private void attach() {
        area.selectionProperty().addListener((obs, oldSel, newSel) -> {
            if (!updating && isActive()) clear();
        });
        area.plainTextChanges().subscribe(change -> {
            if (!updating && isActive()) clear();
        });

        area.addEventFilter(KeyEvent.KEY_PRESSED, this::onKeyPressed);
        area.addEventFilter(KeyEvent.KEY_TYPED, this::onKeyTyped);
        area.addEventFilter(KeyEvent.KEY_RELEASED, event -> swallowTyped = false);

        area.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() != MouseButton.PRIMARY || !event.isAltDown()
                    || event.isControlDown() || event.isShiftDown()) {
                return;
            }
            int[] at = lineAndColumnAt(event.getX(), event.getY());
            area.requestFocus();
            startColumn(at[0], at[1]);
            updateColumn(at[0], at[1]);
            event.consume();
        });
        area.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (columnAnchor == null || !event.isPrimaryButtonDown()) return;
            int[] at = lineAndColumnAt(event.getX(), event.getY());
            updateColumn(at[0], at[1]);
            event.consume();
        });
        area.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            if (columnAnchor != null && extras.isEmpty() && area.getSelection().getLength() == 0) {
                // Alt+clic sin arrastrar: un cursor normal.
                columnAnchor = null;
                columnCursor = null;
            }
        });
    }

    private void onKeyPressed(KeyEvent event) {
        KeyCode code = event.getCode();
        boolean ctrl = event.isControlDown() || event.isMetaDown();

        if (ctrl && event.isAltDown() && event.isShiftDown()
                && (code == KeyCode.UP || code == KeyCode.DOWN || code == KeyCode.LEFT || code == KeyCode.RIGHT)) {
            moveColumnCursor(code);
            event.consume();
            return;
        }
        if (!isActive()) return;

        if (code == KeyCode.ESCAPE) {
            clear();
            event.consume();
        } else if (ctrl && !event.isAltDown() && code == KeyCode.C) {
            copy(false);
            event.consume();
        } else if (ctrl && !event.isAltDown() && code == KeyCode.X) {
            copy(true);
            event.consume();
        } else if (ctrl && !event.isAltDown() && code == KeyCode.V) {
            paste();
            event.consume();
        } else if (code == KeyCode.BACK_SPACE || code == KeyCode.DELETE) {
            delete(code == KeyCode.DELETE);
            event.consume();
        } else if (code == KeyCode.ENTER) {
            replaceAll("\n");
            event.consume();
        } else if (!ctrl && !event.isAltDown() && (code == KeyCode.LEFT || code == KeyCode.RIGHT
                || code == KeyCode.UP || code == KeyCode.DOWN || code == KeyCode.HOME || code == KeyCode.END)) {
            collapse(code == KeyCode.LEFT || code == KeyCode.HOME);
            event.consume();
        } else if (isTypedText(event)) {
            replaceAll(event.getText());
            swallowTyped = true;
            event.consume();
        } else if (code == KeyCode.TAB || (ctrl && !event.isAltDown() && code == KeyCode.A)) {
            clear();
        }
    }

    private void onKeyTyped(KeyEvent event) {
        if (swallowTyped) {
            event.consume();
            return;
        }
        if (!isActive() || event.isConsumed()) return;
        String character = event.getCharacter();
        if (character == null || character.isEmpty() || Character.isISOControl(character.charAt(0))) return;
        // Caracteres con AltGr (llaves, corchetes en teclado espanol): no traen texto en KEY_PRESSED.
        replaceAll(character);
        event.consume();
    }

    private static boolean isTypedText(KeyEvent event) {
        String text = event.getText();
        if (text == null || text.isEmpty() || Character.isISOControl(text.charAt(0))) return false;
        boolean ctrl = event.isControlDown() || event.isMetaDown();
        return !ctrl && !event.isAltDown();
    }

    /** Flechas sobre varias selecciones: cada una se convierte en un cursor en su inicio o su final. */
    private void collapse(boolean toStart) {
        List<Range> ranges = ranges();
        int primary = toStart ? ranges.get(0).start() : ranges.get(0).end();
        runUpdating(() -> {
            clear();
            area.moveTo(primary);
            for (int i = 1; i < ranges.size(); i++) {
                Range r = ranges.get(i);
                MultiCursorManager.addCursorAt(area, toStart ? r.start() : r.end());
            }
        });
    }

    private void moveColumnCursor(KeyCode code) {
        if (columnAnchor == null) {
            var position = area.offsetToPosition(area.getCaretPosition(), Bias.Forward);
            startColumn(position.getMajor(), position.getMinor());
        }
        int line = columnCursor[0];
        int column = columnCursor[1];
        switch (code) {
            case UP -> line--;
            case DOWN -> line++;
            case LEFT -> column--;
            default -> column++;
        }
        updateColumn(Math.max(0, line), Math.max(0, column));
        area.requestFollowCaret();
    }
}
