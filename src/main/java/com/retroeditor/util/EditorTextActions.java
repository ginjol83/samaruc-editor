package com.retroeditor.util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.MultiChangeBuilder;

import com.retroeditor.service.MultiRangeEditService.Range;
import com.retroeditor.service.SelectionExpandService;
import com.retroeditor.service.TextTransformService;
import com.retroeditor.service.TextTransformService.Edit;

import javafx.scene.control.IndexRange;

/**
 * Acciones de texto del menu Editar sobre un {@link CodeArea}: mayusculas y
 * minusculas, ordenar y unir lineas, ampliar/reducir la seleccion y la
 * limpieza opcional al guardar. La logica esta en {@link TextTransformService}
 * y {@link SelectionExpandService}; aqui solo se aplica al editor, cada accion
 * como un solo paso de deshacer.
 */
public final class EditorTextActions {

    private static final String EXPAND_HISTORY = "samaruc.expandHistory";

    private EditorTextActions() {
    }

    public static boolean upperCase(CodeArea area) {
        return area != null && apply(area, TextTransformService.changeCase(
            area.getText(), area.getSelection().getStart(), area.getSelection().getEnd(), true));
    }

    public static boolean lowerCase(CodeArea area) {
        return area != null && apply(area, TextTransformService.changeCase(
            area.getText(), area.getSelection().getStart(), area.getSelection().getEnd(), false));
    }

    public static boolean sortLines(CodeArea area, boolean descending) {
        return area != null && apply(area, TextTransformService.sortLines(
            area.getText(), area.getSelection().getStart(), area.getSelection().getEnd(), descending));
    }

    public static boolean joinLines(CodeArea area) {
        return area != null && apply(area, TextTransformService.joinLines(
            area.getText(), area.getSelection().getStart(), area.getSelection().getEnd()));
    }

    private static boolean apply(CodeArea area, Optional<Edit> edit) {
        if (edit.isEmpty()) return false;
        Edit e = edit.get();
        FoldingCodeArea.expandAllFolds(area);
        area.getUndoManager().preventMerge();
        area.replaceText(e.start(), e.end(), e.replacement());
        area.getUndoManager().preventMerge();
        area.selectRange(e.selectionStart(), e.selectionEnd());
        area.requestFollowCaret();
        return true;
    }

    // ------------------------------------------------------------ ampliar / reducir

    /** Amplia la seleccion al siguiente bloque (palabra, cadena, parentesis, linea...). */
    public static boolean expandSelection(CodeArea area) {
        if (area == null) return false;
        IndexRange current = area.getSelection();
        Optional<Range> next = SelectionExpandService.expand(area.getText(), current.getStart(), current.getEnd());
        if (next.isEmpty()) return false;
        Deque<Range> history = history(area, current);
        history.push(new Range(current.getStart(), current.getEnd()));
        Range range = next.get();
        area.selectRange(range.start(), range.end());
        area.getProperties().put(EXPAND_HISTORY + ".last", range);
        area.requestFollowCaret();
        return true;
    }

    /** Vuelve a la seleccion de antes del ultimo "ampliar". */
    public static boolean shrinkSelection(CodeArea area) {
        if (area == null) return false;
        Deque<Range> history = history(area, area.getSelection());
        if (history.isEmpty()) return false;
        Range previous = history.pop();
        int length = area.getLength();
        area.selectRange(Math.min(previous.start(), length), Math.min(previous.end(), length));
        area.getProperties().put(EXPAND_HISTORY + ".last", new Range(
            Math.min(previous.start(), length), Math.min(previous.end(), length)));
        area.requestFollowCaret();
        return true;
    }

    /**
     * Historial de "ampliar"; se descarta si la seleccion ya no es la que dejo
     * la ultima ampliacion (el usuario la cambio a mano o edito el texto).
     */
    @SuppressWarnings("unchecked")
    private static Deque<Range> history(CodeArea area, IndexRange current) {
        Object stored = area.getProperties().get(EXPAND_HISTORY);
        Object last = area.getProperties().get(EXPAND_HISTORY + ".last");
        Deque<Range> history = stored instanceof Deque<?> deque ? (Deque<Range>) deque : new ArrayDeque<>();
        boolean stillOurs = last instanceof Range range
            && range.start() == current.getStart() && range.end() == current.getEnd();
        if (!stillOurs) history.clear();
        area.getProperties().put(EXPAND_HISTORY, history);
        return history;
    }

    // ------------------------------------------------------------ al guardar

    /**
     * Limpieza opcional antes de guardar: quita los espacios del final de las
     * lineas y/o asegura un salto de linea final. Se hace en el propio editor,
     * en un solo paso de deshacer, sin mover el cursor de su sitio en el codigo.
     *
     * @return si cambio el texto
     */
    public static boolean cleanUpForSave(CodeArea area, boolean trimTrailingWhitespace, boolean finalNewline) {
        if (area == null || (!trimTrailingWhitespace && !finalNewline)) return false;
        String text = area.getText();
        String cleaned = text;
        if (trimTrailingWhitespace) cleaned = TextTransformService.trimTrailingWhitespace(cleaned);
        if (finalNewline) cleaned = TextTransformService.ensureFinalNewline(cleaned);
        if (cleaned.equals(text)) return false;

        int caret = area.getCaretPosition();
        int newCaret = trimTrailingWhitespace ? TextTransformService.offsetAfterTrim(text, caret) : caret;
        // Todo en un solo cambio (un paso de deshacer), de abajo arriba para que ningun
        // cambio mueva las posiciones de los siguientes. El salto final va en el mismo
        // cambio que los espacios de la ultima linea: dos cambios en la misma posicion
        // se pisan.
        MultiChangeBuilder<?, ?, ?> change = area.createMultiChange();
        boolean any = false;
        boolean addNewline = finalNewline && !text.isEmpty() && !text.endsWith("\n");
        int lastParagraph = area.getParagraphs().size() - 1;
        for (int p = lastParagraph; p >= 0; p--) {
            String line = area.getParagraph(p).getText();
            int end = line.length();
            int contentEnd = end;
            if (trimTrailingWhitespace) {
                while (contentEnd > 0 && (line.charAt(contentEnd - 1) == ' ' || line.charAt(contentEnd - 1) == '\t')) {
                    contentEnd--;
                }
            }
            String replacement = p == lastParagraph && addNewline ? "\n" : "";
            if (contentEnd < end || !replacement.isEmpty()) {
                change.replaceText(area.getAbsolutePosition(p, contentEnd), area.getAbsolutePosition(p, end), replacement);
                any = true;
            }
            if (!trimTrailingWhitespace) break;
        }
        if (!any) return false;
        area.getUndoManager().preventMerge();
        change.commit();
        area.getUndoManager().preventMerge();
        area.moveTo(Math.min(newCaret, area.getLength()));
        return true;
    }
}
