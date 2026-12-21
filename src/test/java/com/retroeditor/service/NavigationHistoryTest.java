package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NavigationHistoryTest {

    @Test
    void goesBackAndForwardLikeABrowser() {
        NavigationHistory<String> history = new NavigationHistory<>();
        history.record("a:10");
        history.record("b:20");

        assertEquals("b:20", history.back("c:30").orElseThrow());
        assertEquals("a:10", history.back("b:20").orElseThrow());
        assertFalse(history.canGoBack());
        assertEquals("b:20", history.forward("a:10").orElseThrow());
        assertEquals("c:30", history.forward("b:20").orElseThrow());
        assertFalse(history.canGoForward());
    }

    @Test
    void aNewJumpClearsTheForwardHistoryAndConsecutiveDuplicatesAreIgnored() {
        NavigationHistory<String> history = new NavigationHistory<>();
        history.record("a");
        history.record("a");
        assertEquals("a", history.back("b").orElseThrow());
        assertTrue(history.canGoForward());
        assertFalse(history.canGoBack(), "el duplicado no se guardo dos veces");

        // Desde "a" se salta a otro sitio: se guarda "a" y se pierde el adelante.
        history.record("a");
        assertFalse(history.canGoForward());
        assertEquals("a", history.back("c").orElseThrow());
    }

    @Test
    void skipsEntriesEqualToTheCurrentPosition() {
        NavigationHistory<String> history = new NavigationHistory<>();
        history.record("a");
        history.record("b");
        assertEquals("a", history.back("b").orElseThrow());
    }

    @Test
    void keepsAtMostTheMaximumNumberOfEntries() {
        NavigationHistory<Integer> history = new NavigationHistory<>();
        for (int i = 0; i < NavigationHistory.MAX_ENTRIES + 20; i++) history.record(i);
        int steps = 0;
        Integer current = -1;
        while (history.canGoBack()) {
            current = history.back(current).orElseThrow();
            steps++;
        }
        assertEquals(NavigationHistory.MAX_ENTRIES, steps);
        assertEquals(20, current);
    }
}
