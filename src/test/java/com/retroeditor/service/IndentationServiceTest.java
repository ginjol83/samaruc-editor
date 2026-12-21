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

    @Test
    void enterKeepsTheIndentationOfTheCurrentLine() {
        var edit = IndentationService.newline("    x = 1;", "", false);
        assertEquals("\n    ", edit.insert());
        assertEquals(5, edit.caret());
    }

    @Test
    void enterAfterAnOpeningBraceAddsALevel() {
        assertEquals("\n        ", IndentationService.newline("    if (a) {", "", false).insert());
        assertEquals("\n    ", IndentationService.newline("foo(", "", false).insert());
    }

    @Test
    void enterBetweenBracesMovesTheClosingBraceToItsOwnLine() {
        var edit = IndentationService.newline("    void f() {", "}", false);
        assertEquals("\n        \n    ", edit.insert());
        assertEquals(9, edit.caret());
    }

    @Test
    void enterDropsTrailingSpacesAndTheSpacesThatWouldStartTheNewLine() {
        var edit = IndentationService.newline("    a = 1;  ", "   b = 2;", false);
        assertEquals(2, edit.deleteBefore());
        assertEquals(3, edit.deleteAfter());
        assertEquals("\n    ", edit.insert());
    }

    @Test
    void enterOnABlankIndentedLineClearsItButKeepsTheIndentation() {
        var edit = IndentationService.newline("    ", "", false);
        assertEquals(4, edit.deleteBefore());
        assertEquals("\n    ", edit.insert());
    }

    @Test
    void assemblyIndentsAfterALabelButNotAfterBraces() {
        assertEquals("\n    ", IndentationService.newline("main:", "", true).insert());
        assertEquals("\n    ", IndentationService.newline(".loop:", "", true).insert());
        assertEquals("\n    ", IndentationService.newline("    ld a, 1", "", true).insert());
        assertEquals("\n", IndentationService.newline("db {", "", true).insert());
        assertEquals("\n", IndentationService.newline("main: ld a, 1", "", true).insert());
    }

    @Test
    void recognisesAssemblyFiles() {
        assertEquals(true, IndentationService.isAssembly("MAIN.ASM"));
        assertEquals(true, IndentationService.isAssembly("crt0.s"));
        assertEquals(false, IndentationService.isAssembly("main.c"));
        assertEquals(false, IndentationService.isAssembly(null));
    }

    @Test
    void closingBraceOnABlankLineLosesOneLevel() {
        assertEquals(4, IndentationService.closingBraceOutdent("        "));
        assertEquals(0, IndentationService.closingBraceOutdent("    x"));
        assertEquals(0, IndentationService.closingBraceOutdent(""));
    }

    @Test
    void backspaceInTheIndentationGoesBackToThePreviousTabStop() {
        assertEquals(4, IndentationService.backspaceLength("        "));
        assertEquals(2, IndentationService.backspaceLength("      "));
        assertEquals(1, IndentationService.backspaceLength(" "));
        assertEquals(0, IndentationService.backspaceLength("    x "));
        assertEquals(0, IndentationService.backspaceLength("\t"));
        assertEquals(0, IndentationService.backspaceLength(""));
    }

    @Test
    void homeTogglesBetweenTheFirstCharacterAndColumnZero() {
        assertEquals(4, IndentationService.smartHomeColumn("    foo();", 9));
        assertEquals(0, IndentationService.smartHomeColumn("    foo();", 4));
        assertEquals(4, IndentationService.smartHomeColumn("    foo();", 0));
        assertEquals(0, IndentationService.smartHomeColumn("foo();", 3));
    }

    @Test
    void recognisesEmptyPairs() {
        org.junit.jupiter.api.Assertions.assertTrue(IndentationService.isEmptyPair('(', ')'));
        org.junit.jupiter.api.Assertions.assertTrue(IndentationService.isEmptyPair('"', '"'));
        org.junit.jupiter.api.Assertions.assertFalse(IndentationService.isEmptyPair('(', ']'));
        org.junit.jupiter.api.Assertions.assertFalse(IndentationService.isEmptyPair('a', 'a'));
    }
}
