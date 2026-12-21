package com.retroeditor.util;

import java.util.Collection;
import java.util.Optional;
import java.util.OptionalInt;

import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.TwoDimensional.Bias;

import com.retroeditor.service.LineBookmarks;

/**
 * Marcadores de linea de un editor: Ctrl+F2 pone o quita el de la linea del
 * cursor; Alt+F2 y Alt+Shift+F2 van al siguiente y al anterior. Se dibujan en
 * el margen ({@link LineNumberGutter}) y siguen a su linea cuando se insertan
 * o borran lineas por encima. Quien los guarda entre sesiones se entera de los
 * cambios con {@link #setOnChange}.
 */
public final class EditorBookmarks {

    private static final String KEY = "samaruc.bookmarks";
    private static final String ON_CHANGE_KEY = "samaruc.bookmarks.onChange";

    private EditorBookmarks() {
    }

    /** Marcadores de {@code area}, si tiene. */
    public static Optional<LineBookmarks> of(CodeArea area) {
        Object stored = area != null ? area.getProperties().get(KEY) : null;
        return stored instanceof LineBookmarks bookmarks ? Optional.of(bookmarks) : Optional.empty();
    }

    /** Pone o quita el marcador de la linea del cursor. */
    public static void toggleAtCaret(CodeArea area) {
        if (area == null) return;
        bookmarks(area).toggle(area.getCurrentParagraph());
        LineNumberGutter.refresh(area);
        fireChanged(area);
    }

    /**
     * Pone los marcadores guardados de un fichero recien abierto. Se ignoran
     * las lineas que ya no existen (el fichero pudo cambiar fuera de Samaruc).
     */
    public static void restore(CodeArea area, Collection<Integer> lines) {
        if (area == null || lines == null || lines.isEmpty()) return;
        LineBookmarks bookmarks = bookmarks(area);
        int lineCount = area.getParagraphs().size();
        boolean any = false;
        for (Integer line : lines) {
            if (line != null && line >= 0 && line < lineCount && !bookmarks.contains(line)) {
                bookmarks.toggle(line);
                any = true;
            }
        }
        if (any) LineNumberGutter.refresh(area);
    }

    /** {@code listener} se ejecuta cada vez que cambian los marcadores de {@code area}. */
    public static void setOnChange(CodeArea area, Runnable listener) {
        if (area == null) return;
        if (listener == null) {
            area.getProperties().remove(ON_CHANGE_KEY);
        } else {
            area.getProperties().put(ON_CHANGE_KEY, listener);
        }
    }

    private static void fireChanged(CodeArea area) {
        if (area.getProperties().get(ON_CHANGE_KEY) instanceof Runnable listener) {
            listener.run();
        }
    }

    /** Va al siguiente marcador (o al anterior con {@code backwards}), dando la vuelta. */
    public static void goToNext(CodeArea area, boolean backwards) {
        if (area == null) return;
        of(area).ifPresent(bookmarks -> {
            int line = area.getCurrentParagraph();
            OptionalInt target = backwards ? bookmarks.previous(line) : bookmarks.next(line);
            target.ifPresent(t -> {
                area.moveTo(Math.min(t, area.getParagraphs().size() - 1), 0);
                area.requestFollowCaret();
            });
        });
    }

    private static LineBookmarks bookmarks(CodeArea area) {
        Optional<LineBookmarks> existing = of(area);
        if (existing.isPresent()) return existing.get();
        LineBookmarks created = new LineBookmarks();
        area.getProperties().put(KEY, created);
        area.plainTextChanges().subscribe(change -> {
            if (created.isEmpty()) return;
            int line = area.offsetToPosition(
                    Math.min(change.getPosition(), area.getLength()), Bias.Forward).getMajor();
            boolean changed = created.applyEdit(line,
                    LineBookmarks.countBreaks(change.getRemoved()),
                    LineBookmarks.countBreaks(change.getInserted()));
            if (changed) {
                LineNumberGutter.refresh(area);
                fireChanged(area);
            }
        });
        return created;
    }
}
