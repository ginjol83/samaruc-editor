package com.retroeditor.service.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class BreakpointServiceTest {

    private static final File DIR = new File(System.getProperty("java.io.tmpdir"), "samaruc-bp");
    private static final File MAIN = new File(DIR, "main.c");
    private static final File OTHER = new File(DIR, "other.c");

    private final BreakpointService service = new BreakpointService();

    @Test
    void toggleAddsAndRemoves() {
        assertTrue(service.toggle(MAIN, 10));
        assertTrue(service.has(new File(DIR, "./main.c"), 10), "la misma ruta escrita de otra forma");
        assertFalse(service.toggle(MAIN, 10));
        assertFalse(service.has(MAIN, 10));
        assertTrue(service.all().isEmpty());
        assertFalse(service.toggle(MAIN, 0));
    }

    @Test
    void linesAreSortedPerFile() {
        service.toggle(MAIN, 30);
        service.toggle(MAIN, 4);
        service.toggle(OTHER, 7);
        assertEquals(List.of(4, 30), new ArrayList<>(service.lines(MAIN)));
        assertEquals(Map.of(BreakpointService.key(MAIN), Set.of(4, 30), BreakpointService.key(OTHER), Set.of(7)), service.all());
    }

    @Test
    void insertingLinesMovesTheBreakpointsBelow() {
        service.toggle(MAIN, 5);
        service.toggle(MAIN, 10);
        service.shift(MAIN, 6, 3);   // 3 líneas nuevas a partir de la 6
        assertEquals(Set.of(5, 13), service.lines(MAIN));
    }

    @Test
    void deletingLinesRemovesTheirBreakpointsAndMovesTheRest() {
        service.toggle(MAIN, 5);
        service.toggle(MAIN, 7);
        service.toggle(MAIN, 12);
        service.shift(MAIN, 6, -3);  // borradas las líneas 6, 7 y 8
        assertEquals(Set.of(5, 9), service.lines(MAIN));
    }

    @Test
    void listenersHearEveryChangedFileAndRenameKeepsTheLines() {
        List<File> changed = new ArrayList<>();
        service.addListener(changed::add);
        service.toggle(MAIN, 3);
        service.rename(MAIN, OTHER);
        assertEquals(Set.of(3), service.lines(OTHER));
        assertTrue(service.lines(MAIN).isEmpty());
        assertEquals(List.of(BreakpointService.key(MAIN), BreakpointService.key(MAIN), BreakpointService.key(OTHER)), changed);
    }
}
