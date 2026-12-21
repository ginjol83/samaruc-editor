package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.retroeditor.service.MultiRangeEditService.Range;

class MultiRangeEditServiceTest {

    @Test
    void findsTheWordAtTheCaret() {
        assertEquals(new Range(4, 9), MultiRangeEditService.wordAt("int count = 0;", 6).orElseThrow());
        assertEquals(new Range(4, 9), MultiRangeEditService.wordAt("int count = 0;", 9).orElseThrow());
        assertTrue(MultiRangeEditService.wordAt("a  = b", 2).isEmpty());
    }

    @Test
    void findsAllOccurrencesOptionallyAsWholeWords() {
        String text = "x = xx + x;";
        assertEquals(List.of(new Range(0, 1), new Range(4, 5), new Range(5, 6), new Range(9, 10)),
                MultiRangeEditService.allOccurrences(text, "x", false));
        assertEquals(List.of(new Range(0, 1), new Range(9, 10)),
                MultiRangeEditService.allOccurrences(text, "x", true));
    }

    @Test
    void nextOccurrenceWrapsAroundAndSkipsTheSelectedOnes() {
        String text = "a b a c a";
        List<Range> selected = List.of(new Range(4, 5));
        assertEquals(new Range(8, 9), MultiRangeEditService.nextOccurrence(
                text, "a", new Range(4, 5), selected, true).orElseThrow());
        List<Range> more = List.of(new Range(4, 5), new Range(8, 9));
        assertEquals(new Range(0, 1), MultiRangeEditService.nextOccurrence(
                text, "a", new Range(8, 9), more, true).orElseThrow());
        List<Range> all = List.of(new Range(0, 1), new Range(4, 5), new Range(8, 9));
        assertTrue(MultiRangeEditService.nextOccurrence(text, "a", new Range(0, 1), all, true).isEmpty());
    }

    @Test
    void columnRangesAreClippedToEachLine() {
        // Lineas: "abcdef" (0), "ab" (7), "abcdef" (10)
        int[] starts = {0, 7, 10};
        int[] lengths = {6, 2, 6};
        List<Range> ranges = MultiRangeEditService.columnRanges(2, 0, 4, 1,
                l -> starts[l], l -> lengths[l]);
        assertEquals(List.of(new Range(1, 4), new Range(8, 9), new Range(11, 14)), ranges);
    }

    @Test
    void caretsAfterReplacingSeveralRangesAccountForTheShift() {
        List<Range> ranges = List.of(new Range(8, 9), new Range(0, 1), new Range(4, 5));
        List<Integer> carets = MultiRangeEditService.caretsAfterReplace(ranges, List.of("xyz", "xyz", "xyz"));
        // Ordenados por posicion: 0..1 -> 3; 4..5 -> 4+2+3 = 9; 8..9 -> 8+4+3 = 15
        assertEquals(List.of(3, 9, 15), carets);
    }

    @Test
    void deletionExpandsEmptyRangesByOneCharacter() {
        List<Range> ranges = List.of(new Range(3, 3), new Range(5, 7), new Range(0, 0));
        assertEquals(List.of(new Range(2, 3), new Range(5, 7), new Range(0, 0)),
                MultiRangeEditService.deletionRanges(ranges, false, 10));
        assertEquals(List.of(new Range(3, 4), new Range(5, 7), new Range(0, 1)),
                MultiRangeEditService.deletionRanges(ranges, true, 10));
    }

    @Test
    void previousOccurrenceWrapsToTheEnd() {
        String text = "a b a c a";
        assertEquals(new Range(0, 1), MultiRangeEditService.previousOccurrence(text, "a", new Range(4, 5), true).orElseThrow());
        assertEquals(new Range(8, 9), MultiRangeEditService.previousOccurrence(text, "a", new Range(0, 1), true).orElseThrow());
        assertTrue(MultiRangeEditService.previousOccurrence("solo a", "a", new Range(5, 6), true).isEmpty());
    }
}
