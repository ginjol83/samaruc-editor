package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LineEndingsTest {

    @Test
    void detectsTheDominantLineEnding() {
        assertEquals(LineEndings.CRLF, LineEndings.detect("a\r\nb\r\nc"));
        assertEquals(LineEndings.LF, LineEndings.detect("a\nb\n"));
        assertEquals(LineEndings.CR, LineEndings.detect("a\rb\r"));
        assertEquals(LineEndings.CRLF, LineEndings.detect("a\r\nb\r\nc\n"));
        assertEquals(LineEndings.LF, LineEndings.detect("sin saltos"));
        assertEquals(LineEndings.LF, LineEndings.detect(""));
    }

    @Test
    void normalizesEveryLineBreakToLf() {
        assertEquals("a\nb\nc\nd", LineEndings.normalize("a\r\nb\rc\nd"));
        assertEquals("a\nb", LineEndings.normalize("a\nb"));
    }

    @Test
    void appliesTheLineEndingToNormalizedText() {
        assertEquals("a\r\nb\r\n", LineEndings.CRLF.apply("a\nb\n"));
        assertEquals("a\r\nb\r\n", LineEndings.CRLF.apply("a\r\nb\n"));
        assertEquals("a\rb", LineEndings.CR.apply("a\nb"));
        assertEquals("a\nb", LineEndings.LF.apply("a\r\nb"));
    }
}
