package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BracketMatchServiceTest {

    private static final String CODE = "f(a[1]) { g(); }";

    @Test
    void findsThePairOfTheBracketBesideTheCaret() {
        assertArrayEquals(new int[] {1, 6}, BracketMatchService.findMatchingBracket(CODE, 1));
        assertArrayEquals(new int[] {3, 5}, BracketMatchService.findMatchingBracket(CODE, 4));
        assertArrayEquals(new int[] {8, 15}, BracketMatchService.findMatchingBracket(CODE, 16));
        assertNull(BracketMatchService.findMatchingBracket("abc", 1));
        assertNull(BracketMatchService.findMatchingBracket("(abc", 0));
    }

    @Test
    void jumpsToTheOtherBracketKeepingTheSameSide() {
        // Cursor antes de '{' (posicion 8) -> antes de '}' (15)
        assertEquals(15, BracketMatchService.jumpTarget(CODE, 8).getAsInt());
        // Cursor despues de '}' -> despues de '{'
        assertEquals(9, BracketMatchService.jumpTarget(CODE, 16).getAsInt());
        // Y de vuelta
        assertEquals(8, BracketMatchService.jumpTarget(CODE, 15).getAsInt());
    }

    @Test
    void withoutABracketBesideItJumpsToTheEnclosingOpening() {
        String code = "void f() {\n    int x;\n}";
        int insideBlock = code.indexOf("int");
        assertEquals(code.indexOf('{'), BracketMatchService.jumpTarget(code, insideBlock).getAsInt());
        assertTrue(BracketMatchService.jumpTarget("int x;", 3).isEmpty());
    }
}
