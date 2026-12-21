package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.retroeditor.service.TextTransformService.Edit;

class TextTransformServiceTest {

    private static String apply(String text, Edit edit) {
        return text.substring(0, edit.start()) + edit.replacement() + text.substring(edit.end());
    }

    @Test
    void changesTheCaseOfTheSelectionOrOfTheWordAtTheCaret() {
        String text = "int score = max_value;";
        Edit upper = TextTransformService.changeCase(text, 4, 9, true).orElseThrow();
        assertEquals("int SCORE = max_value;", apply(text, upper));
        assertEquals(4, upper.selectionStart());
        assertEquals(9, upper.selectionEnd());

        Edit word = TextTransformService.changeCase(text, 14, 14, true).orElseThrow();
        assertEquals("int score = MAX_VALUE;", apply(text, word));

        assertTrue(TextTransformService.changeCase(text, 4, 9, false).isEmpty(), "ya estaba en minusculas");
        assertTrue(TextTransformService.changeCase("a = b", 2, 2, true).isEmpty());
    }

    @Test
    void sortsTheSelectedLinesOrTheWholeText() {
        String text = "x\nbanana\nApple\ncherry\ny";
        // Seleccion desde dentro de "banana" hasta dentro de "cherry".
        Edit edit = TextTransformService.sortLines(text, 3, 17, false).orElseThrow();
        assertEquals("x\nApple\nbanana\ncherry\ny", apply(text, edit));
        assertEquals(2, edit.selectionStart());
        assertEquals(21, edit.selectionEnd());

        Edit all = TextTransformService.sortLines("b\na\nc\n", 0, 0, true).orElseThrow();
        assertEquals("c\nb\na\n", apply("b\na\nc\n", all));
        assertTrue(TextTransformService.sortLines("a\nb", 0, 0, false).isEmpty(), "ya ordenadas");
    }

    @Test
    void aSelectionEndingAtTheStartOfALineDoesNotIncludeIt() {
        String text = "b\na\nz";
        Edit edit = TextTransformService.sortLines(text, 0, 4, false).orElseThrow();
        assertEquals("a\nb\nz", apply(text, edit));
    }

    @Test
    void joinsTheCurrentLineWithTheNextOne() {
        String text = "if (x) {   \n    y = 1;\n}";
        Edit edit = TextTransformService.joinLines(text, 2, 2).orElseThrow();
        assertEquals("if (x) { y = 1;\n}", apply(text, edit));
        assertEquals(9, edit.selectionStart());
        assertTrue(TextTransformService.joinLines("solo una", 3, 3).isEmpty());
    }

    @Test
    void joinsAllTheSelectedLines() {
        String text = "a,\n  b,\n\n  c\nd";
        Edit edit = TextTransformService.joinLines(text, 0, 11).orElseThrow();
        assertEquals("a, b, c\nd", apply(text, edit));
    }

    @Test
    void trimsTrailingWhitespaceAndAddsTheFinalNewline() {
        assertEquals("a\n\tb\n\nc", TextTransformService.trimTrailingWhitespace("a  \n\tb\t\n   \nc "));
        assertEquals("a\n", TextTransformService.ensureFinalNewline("a"));
        assertEquals("a\n", TextTransformService.ensureFinalNewline("a\n"));
        assertEquals("", TextTransformService.ensureFinalNewline(""));
    }

    @Test
    void keepsTheCaretInPlaceWhenTrimming() {
        String text = "ab  \ncd  ";
        assertEquals(2, TextTransformService.offsetAfterTrim(text, 2));
        assertEquals(2, TextTransformService.offsetAfterTrim(text, 4), "al final de los espacios");
        assertEquals(4, TextTransformService.offsetAfterTrim(text, 6), "segunda linea, tras la c");
        assertEquals(5, TextTransformService.offsetAfterTrim(text, text.length()));
    }
}
