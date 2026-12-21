package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class IndentGuideServiceTest {

    @Test
    void oneGuidePerIndentLevelAndBlankLinesKeepTheBlockGuides() {
        List<String> lines = List.of(
            "void f() {",
            "    if (x) {",
            "        a();",
            "",
            "        b();",
            "    }",
            "",
            "}");
        int[] levels = IndentGuideService.guideLevels(lines::get, lines.size(), 0, lines.size() - 1);
        assertArrayEquals(new int[] {0, 1, 2, 2, 2, 1, 0, 0}, levels);
    }

    @Test
    void countsTabsAsFourColumnsAndOnlyReturnsTheRequestedRange() {
        List<String> lines = List.of("\tx", "\t\ty", "  z");
        assertArrayEquals(new int[] {2, 0}, IndentGuideService.guideLevels(lines::get, lines.size(), 1, 2));
        assertEquals(-1, IndentGuideService.indentColumns("   "));
        assertEquals(6, IndentGuideService.indentColumns("\t  x"));
    }
}
