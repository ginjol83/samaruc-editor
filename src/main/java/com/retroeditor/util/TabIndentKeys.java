package com.retroeditor.util;

import static javafx.scene.input.KeyCode.TAB;
import static javafx.scene.input.KeyCombination.SHIFT_DOWN;
import static org.fxmisc.wellbehaved.event.EventPattern.keyPressed;

import javafx.scene.control.IndexRange;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.TwoDimensional.Bias;
import org.fxmisc.wellbehaved.event.InputMap;
import org.fxmisc.wellbehaved.event.Nodes;

import com.retroeditor.service.IndentationService;

/**
 * Tab y Shift+Tab del editor, como en un IDE:
 * <ul>
 *   <li>Tab sin seleccion (o dentro de una linea) inserta espacios hasta la
 *       siguiente columna multiplo de {@link IndentationService#TAB_SIZE}.</li>
 *   <li>Tab con varias lineas seleccionadas las sangra; Shift+Tab les quita
 *       un nivel (o a la linea del cursor si no hay seleccion multilinea).</li>
 * </ul>
 *
 * <p>Sustituye al comportamiento por defecto de RichTextFX, que inserta un
 * {@code \t}. Se instala como input map de la propia area, asi que los filtros
 * de teclado (saltos de snippet, multicursor) siguen teniendo prioridad.</p>
 */
public final class TabIndentKeys {

    private static final String INSTALLED_KEY = "samaruc.tabIndentKeys";

    private TabIndentKeys() {
    }

    public static void install(CodeArea area) {
        if (area == null || Boolean.TRUE.equals(area.getProperties().get(INSTALLED_KEY))) return;
        area.getProperties().put(INSTALLED_KEY, Boolean.TRUE);
        Nodes.addInputMap(area, InputMap.sequence(
                InputMap.consume(keyPressed(TAB), e -> indent(area)),
                InputMap.consume(keyPressed(TAB, SHIFT_DOWN), e -> outdent(area))));
    }

    static void indent(CodeArea area) {
        if (!area.isEditable()) return;
        int[] lines = selectedLines(area);
        if (lines != null) {
            replaceLines(area, lines[0], lines[1], true);
            return;
        }
        IndexRange selection = area.getSelection();
        int paragraph = area.offsetToPosition(selection.getStart(), Bias.Forward).getMajor();
        int lineStart = area.getAbsolutePosition(paragraph, 0);
        String before = area.getText(lineStart, selection.getStart());
        area.replaceText(selection.getStart(), selection.getEnd(), IndentationService.spacesForTab(before));
        area.requestFollowCaret();
    }

    static void outdent(CodeArea area) {
        if (!area.isEditable()) return;
        int[] lines = selectedLines(area);
        if (lines != null) {
            replaceLines(area, lines[0], lines[1], false);
            return;
        }
        int paragraph = area.getCurrentParagraph();
        int removed = IndentationService.outdentLength(area.getParagraph(paragraph).getText());
        if (removed == 0) return;
        int lineStart = area.getAbsolutePosition(paragraph, 0);
        int caretColumn = area.getCaretColumn();
        area.deleteText(lineStart, lineStart + removed);
        area.moveTo(lineStart + Math.max(0, caretColumn - removed));
        area.requestFollowCaret();
    }

    /**
     * Primera y ultima linea de una seleccion que abarca varias lineas, o
     * {@code null}. Una seleccion que acaba en la columna 0 no incluye esa linea.
     */
    private static int[] selectedLines(CodeArea area) {
        IndexRange selection = area.getSelection();
        if (selection.getLength() == 0) return null;
        var start = area.offsetToPosition(selection.getStart(), Bias.Forward);
        var end = area.offsetToPosition(selection.getEnd(), Bias.Backward);
        int first = start.getMajor();
        int last = end.getMajor();
        if (last > first && end.getMinor() == 0) last--;
        return last > first ? new int[] {first, last} : null;
    }

    private static void replaceLines(CodeArea area, int first, int last, boolean indent) {
        int from = area.getAbsolutePosition(first, 0);
        int to = area.getAbsolutePosition(last, area.getParagraphLength(last));
        String block = area.getText(from, to);
        String replaced = indent
                ? IndentationService.indentLines(block)
                : IndentationService.outdentLines(block);
        if (!replaced.equals(block)) {
            area.replaceText(from, to, replaced);
        }
        area.selectRange(from, from + replaced.length());
        area.requestFollowCaret();
    }
}
