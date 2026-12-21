package com.retroeditor.util;

import static javafx.scene.input.KeyCode.BACK_SPACE;
import static javafx.scene.input.KeyCode.ENTER;
import static javafx.scene.input.KeyCode.HOME;
import static javafx.scene.input.KeyCode.TAB;
import static javafx.scene.input.KeyCombination.SHIFT_DOWN;
import static org.fxmisc.wellbehaved.event.EventPattern.keyPressed;

import java.util.function.Supplier;

import javafx.scene.control.IndexRange;
import javafx.scene.input.KeyEvent;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.TwoDimensional.Bias;
import org.fxmisc.wellbehaved.event.InputMap;
import org.fxmisc.wellbehaved.event.Nodes;

import com.retroeditor.service.IndentationService;

/**
 * Tab, Shift+Tab, Enter, Retroceso e Inicio del editor, como en un IDE:
 * <ul>
 *   <li>Retroceso dentro de la sangria borra hasta la parada de tabulacion
 *       anterior (4 espacios) en vez de un solo espacio.</li>
 *   <li>Retroceso entre una pareja vacia, como {@code (|)} o {@code "|"}, borra
 *       las dos mitades.</li>
 *   <li>Inicio alterna entre el primer caracter no blanco de la linea y la
 *       columna 0; con Shift selecciona hasta alli.</li>
 *   <li>Enter mantiene la sangria y la aumenta tras abrir un bloque (ver
 *       {@link IndentationService#newline}); una llave de cierre escrita al
 *       principio de la linea le quita un nivel.</li>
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
        install(area, () -> null);
    }

    /**
     * @param fileName nombre del fichero de la pestana (puede cambiar al
     *                 guardar como); decide las reglas de ensamblador
     */
    public static void install(CodeArea area, Supplier<String> fileName) {
        if (area == null || Boolean.TRUE.equals(area.getProperties().get(INSTALLED_KEY))) return;
        area.getProperties().put(INSTALLED_KEY, Boolean.TRUE);
        Nodes.addInputMap(area, InputMap.sequence(
                InputMap.consume(keyPressed(TAB), e -> indent(area)),
                InputMap.consume(keyPressed(TAB, SHIFT_DOWN), e -> outdent(area)),
                InputMap.consume(keyPressed(ENTER), e -> newline(area, fileName.get())),
                InputMap.consumeWhen(keyPressed(BACK_SPACE), () -> isInsideEmptyPair(area),
                        e -> deleteEmptyPair(area)),
                InputMap.consumeWhen(keyPressed(BACK_SPACE), () -> indentBackspaceLength(area) > 0,
                        e -> backspaceIndent(area)),
                InputMap.consume(keyPressed(HOME), e -> smartHome(area, false)),
                InputMap.consume(keyPressed(HOME, SHIFT_DOWN), e -> smartHome(area, true))));
        // KEY_TYPED y no KEY_PRESSED: en teclados como el espanol la llave sale con AltGr.
        area.addEventFilter(KeyEvent.KEY_TYPED, event -> {
            if (!event.isConsumed() && "}".equals(event.getCharacter())) outdentBeforeClosingBrace(area);
        });
    }

    static void newline(CodeArea area, String fileName) {
        if (!area.isEditable()) return;
        IndexRange selection = area.getSelection();
        int startParagraph = area.offsetToPosition(selection.getStart(), Bias.Forward).getMajor();
        int endParagraph = area.offsetToPosition(selection.getEnd(), Bias.Forward).getMajor();
        int lineStart = area.getAbsolutePosition(startParagraph, 0);
        int lineEnd = area.getAbsolutePosition(endParagraph, area.getParagraphLength(endParagraph));
        IndentationService.NewlineEdit edit = IndentationService.newline(
                area.getText(lineStart, selection.getStart()),
                area.getText(selection.getEnd(), lineEnd),
                IndentationService.isAssembly(fileName));
        int from = selection.getStart() - edit.deleteBefore();
        area.replaceText(from, selection.getEnd() + edit.deleteAfter(), edit.insert());
        area.moveTo(from + edit.caret());
        area.requestFollowCaret();
    }

    private static boolean isInsideEmptyPair(CodeArea area) {
        if (!area.isEditable() || area.getSelection().getLength() > 0) return false;
        int caret = area.getCaretPosition();
        if (caret <= 0 || caret >= area.getLength()) return false;
        String around = area.getText(caret - 1, caret + 1);
        return IndentationService.isEmptyPair(around.charAt(0), around.charAt(1));
    }

    static void deleteEmptyPair(CodeArea area) {
        int caret = area.getCaretPosition();
        area.deleteText(caret - 1, caret + 1);
        area.requestFollowCaret();
    }

    private static int indentBackspaceLength(CodeArea area) {
        if (!area.isEditable() || area.getSelection().getLength() > 0) return 0;
        int caret = area.getCaretPosition();
        int lineStart = area.getAbsolutePosition(area.getCurrentParagraph(), 0);
        return IndentationService.backspaceLength(area.getText(lineStart, caret));
    }

    static void backspaceIndent(CodeArea area) {
        int length = indentBackspaceLength(area);
        if (length == 0) return;
        int caret = area.getCaretPosition();
        area.deleteText(caret - length, caret);
        area.requestFollowCaret();
    }

    static void smartHome(CodeArea area, boolean select) {
        int paragraph = area.getCurrentParagraph();
        int column = IndentationService.smartHomeColumn(
                area.getParagraph(paragraph).getText(), area.getCaretColumn());
        int target = area.getAbsolutePosition(paragraph, column);
        if (select) {
            area.selectRange(area.getAnchor(), target);
        } else {
            area.moveTo(target);
        }
        area.requestFollowCaret();
    }

    private static void outdentBeforeClosingBrace(CodeArea area) {
        if (!area.isEditable() || area.getSelection().getLength() > 0) return;
        int caret = area.getCaretPosition();
        int lineStart = area.getAbsolutePosition(area.getCurrentParagraph(), 0);
        String before = area.getText(lineStart, caret);
        int remove = IndentationService.closingBraceOutdent(before);
        if (remove > 0) {
            // Quita la sangria del final (junto al cursor); la llave se escribe despues.
            area.deleteText(caret - remove, caret);
        }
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
