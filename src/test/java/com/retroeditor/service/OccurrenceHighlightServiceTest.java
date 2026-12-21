package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.retroeditor.service.OccurrenceHighlightService.Needle;

class OccurrenceHighlightServiceTest {

    @Test
    void usesTheWordAtTheCaretAsAWholeWord() {
        assertEquals(new Needle("player_x", true),
            OccurrenceHighlightService.needleAt("    player_x += 2;", 7, null).orElseThrow());
        assertTrue(OccurrenceHighlightService.needleAt("x = 42;", 5, null).isEmpty(), "un numero no se resalta");
        assertTrue(OccurrenceHighlightService.needleAt("a  = b", 2, "").isEmpty());
    }

    @Test
    void usesASingleLineSelectionAsIs() {
        assertEquals(new Needle("+= 2", false),
            OccurrenceHighlightService.needleAt("player_x += 2;", 0, "+= 2").orElseThrow());
        assertEquals(new Needle("player", true),
            OccurrenceHighlightService.needleAt("player_x", 0, "player").orElseThrow());
        assertTrue(OccurrenceHighlightService.needleAt("", 0, "a\nb").isEmpty());
        assertTrue(OccurrenceHighlightService.needleAt("", 0, "   ").isEmpty());
        assertTrue(OccurrenceHighlightService.needleAt("", 0, "x".repeat(201)).isEmpty());
    }
}
