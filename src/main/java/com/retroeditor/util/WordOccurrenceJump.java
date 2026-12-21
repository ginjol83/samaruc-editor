package com.retroeditor.util;

import java.util.List;
import java.util.Optional;

import org.fxmisc.richtext.CodeArea;

import com.retroeditor.service.MultiRangeEditService;
import com.retroeditor.service.MultiRangeEditService.Range;

/**
 * Ctrl+F3 / Ctrl+Shift+F3: salta a la siguiente o anterior aparicion de la
 * palabra del cursor (o del texto seleccionado, si cabe en una linea) y la
 * selecciona, sin abrir el buscador. Da la vuelta al llegar al final.
 */
public final class WordOccurrenceJump {

    private WordOccurrenceJump() {
    }

    /** @return si encontro otra aparicion */
    public static boolean jump(CodeArea area, boolean backwards) {
        if (area == null) return false;
        String text = area.getText();
        Range current;
        boolean wholeWord;
        if (area.getSelection().getLength() > 0) {
            String selected = area.getSelectedText();
            if (selected.indexOf('\n') >= 0) return false;
            current = new Range(area.getSelection().getStart(), area.getSelection().getEnd());
            // Si lo seleccionado es una palabra entera (p. ej. tras el salto anterior),
            // se sigue buscando como palabra: "x" no debe caer dentro de "xs".
            wholeWord = MultiRangeEditService.wordAt(text, current.start())
                .filter(current::equals).isPresent();
        } else {
            Optional<Range> word = MultiRangeEditService.wordAt(text, area.getCaretPosition());
            if (word.isEmpty()) return false;
            current = word.get();
            wholeWord = true;
        }
        String needle = text.substring(current.start(), current.end());
        Optional<Range> target = backwards
            ? MultiRangeEditService.previousOccurrence(text, needle, current, wholeWord)
            : MultiRangeEditService.nextOccurrence(text, needle, current, List.of(current), wholeWord);
        if (target.isEmpty()) return false;
        area.selectRange(target.get().start(), target.get().end());
        area.requestFollowCaret();
        return true;
    }
}
