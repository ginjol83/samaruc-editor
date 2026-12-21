package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

class LineBookmarksTest {

    @Test
    void togglesAndNavigatesWithWrapAround() {
        LineBookmarks bookmarks = new LineBookmarks();
        assertTrue(bookmarks.toggle(5));
        assertTrue(bookmarks.toggle(20));
        assertEquals(20, bookmarks.next(5).getAsInt());
        assertEquals(5, bookmarks.next(20).getAsInt());
        assertEquals(20, bookmarks.previous(5).getAsInt());
        assertEquals(5, bookmarks.next(0).getAsInt());
        assertFalse(bookmarks.toggle(5));
        assertEquals(Set.of(20), bookmarks.lines());
        assertTrue(new LineBookmarks().next(3).isEmpty());
    }

    @Test
    void followTheirLineWhenLinesAreInsertedOrRemovedAbove() {
        LineBookmarks bookmarks = new LineBookmarks();
        bookmarks.toggle(2);
        bookmarks.toggle(10);

        assertTrue(bookmarks.applyEdit(4, 0, 3));
        assertEquals(Set.of(2, 13), bookmarks.lines());

        // Se borran las lineas 6..8 desde la 5: el de la 13 sube 3.
        assertTrue(bookmarks.applyEdit(5, 3, 0));
        assertEquals(Set.of(2, 10), bookmarks.lines());

        // Un marcador dentro de las lineas borradas se queda en la linea de la edicion.
        assertTrue(bookmarks.applyEdit(8, 4, 0));
        assertEquals(Set.of(2, 8), bookmarks.lines());

        assertFalse(bookmarks.applyEdit(0, 1, 1));
    }

    @Test
    void countsLineBreaks() {
        assertEquals(2, LineBookmarks.countBreaks("a\nb\nc"));
        assertEquals(0, LineBookmarks.countBreaks(""));
    }
}
