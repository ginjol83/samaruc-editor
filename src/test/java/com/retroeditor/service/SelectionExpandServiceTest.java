package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.retroeditor.service.MultiRangeEditService.Range;

class SelectionExpandServiceTest {

    private static String expanded(String text, int start, int end) {
        Range range = SelectionExpandService.expand(text, start, end).orElseThrow();
        return text.substring(range.start(), range.end());
    }

    @Test
    void growsFromTheWordThroughBracketsToTheLineAndTheWholeText() {
        String text = "void f() {\n    g(alpha, beta);\n}\n";
        int caret = text.indexOf("lpha");

        String step = expanded(text, caret, caret);
        assertEquals("alpha", step);
        int s = text.indexOf("alpha");
        assertEquals("alpha, beta", expanded(text, s, s + 5));
        s = text.indexOf("alpha, beta");
        assertEquals("(alpha, beta)", expanded(text, s, s + "alpha, beta".length()));
        s = text.indexOf("(alpha");
        assertEquals("g(alpha, beta);", expanded(text, s, s + "(alpha, beta)".length()));
        s = text.indexOf("g(alpha");
        assertEquals("    g(alpha, beta);", expanded(text, s, s + "g(alpha, beta);".length()));
        s = text.indexOf("    g(");
        assertEquals("    g(alpha, beta);\n", expanded(text, s, s + "    g(alpha, beta);".length()));
        assertEquals("\n    g(alpha, beta);\n", expanded(text, s, s + "    g(alpha, beta);\n".length()));
        s = text.indexOf("\n    g(");
        assertEquals("{\n    g(alpha, beta);\n}", expanded(text, s, s + "\n    g(alpha, beta);\n".length()));
    }

    @Test
    void selectsTheContentsOfAStringAndThenTheQuotes() {
        String text = "puts(\"hola mundo\");";
        int s = text.indexOf("hola");
        assertEquals("hola", expanded(text, s + 1, s + 1));
        assertEquals("hola mundo", expanded(text, s, s + 4));
        assertEquals("\"hola mundo\"", expanded(text, s, s + "hola mundo".length()));
    }

    @Test
    void stopsAtTheWholeText() {
        assertTrue(SelectionExpandService.expand("abc", 0, 3).isEmpty());
        assertTrue(SelectionExpandService.expand("", 0, 0).isEmpty());
    }
}
