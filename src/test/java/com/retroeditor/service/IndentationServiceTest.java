package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IndentationServiceTest {

    @Test
    void tabInsertsSpacesUpToTheNextMultipleOfFour() {
        assertEquals("    ", IndentationService.spacesForTab(""));
        assertEquals("   ", IndentationService.spacesForTab("x"));
        assertEquals(" ", IndentationService.spacesForTab("int"));
        assertEquals("    ", IndentationService.spacesForTab("    "));
    }

    @Test
    void existingTabsCountAsFourColumns() {
        assertEquals(4, IndentationService.visualColumn("\t"));
        assertEquals(4, IndentationService.visualColumn("ab\t"));
        assertEquals("   ", IndentationService.spacesForTab("\tx"));
    }

    @Test
    void outdentRemovesOneTabOrUpToFourSpaces() {
        assertEquals(1, IndentationService.outdentLength("\t\tx"));
        assertEquals(4, IndentationService.outdentLength("      x"));
        assertEquals(2, IndentationService.outdentLength("  x"));
        assertEquals(0, IndentationService.outdentLength("x"));
        assertEquals(0, IndentationService.outdentLength(""));
    }

    @Test
    void indentsAndOutdentsEveryLineOfABlock() {
        assertEquals("    a\n\n    b", IndentationService.indentLines("a\n\nb"));
        assertEquals("a\n\n  b\nc", IndentationService.outdentLines("    a\n\n      b\n\tc"));
    }
}
