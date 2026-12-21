package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.fxmisc.richtext.CodeArea;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

class LineNumberGutterTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void hidesGutterWhenLineNumbersAreDisabled() throws Exception {
        runOnFx(area -> {
            area.replaceText("10 PRINT \"HI\"\n20 END");
            LineNumberGutter.apply(area, false);
            assertNull(area.getParagraphGraphicFactory());
        });
    }

    @Test
    void keepsDiagnosticMarkerWhenLineNumbersAreHidden() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb\nc");
            LineNumberGutter.apply(area, false, Set.of(2), Set.of());

            Node graphic = area.getParagraphGraphicFactory().apply(1);
            Label marker = assertInstanceOf(Label.class, graphic);
            assertEquals("\u25CF", marker.getText());
            assertTrue(marker.getStyleClass().contains("diag-gutter-marker-error"));
        });
    }

    @Test
    void debugMarkersShowBreakpointsAndTheExecutionLineAndToggleOnClick() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb\nc");
            java.util.Set<Integer> breakpoints = new java.util.HashSet<>(Set.of(1));
            LineNumberGutter.apply(area, false);
            LineNumberGutter.setDebugMarkers(area, new LineNumberGutter.DebugMarkers(
                breakpoints::contains, () -> 3, line -> {
                    if (!breakpoints.remove(line)) breakpoints.add(line);
                }));

            HBox first = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(0));
            var breakpoint = first.getChildren().get(0);
            assertTrue(breakpoint.getStyleClass().contains("debug-gutter-breakpoint"));

            HBox third = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(2));
            var execution = third.getChildren().get(0);
            assertTrue(execution.getStyleClass().contains("debug-gutter-execution"));

            HBox second = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(1));
            second.getOnMouseClicked().handle(new javafx.scene.input.MouseEvent(
                javafx.scene.input.MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, javafx.scene.input.MouseButton.PRIMARY,
                1, false, false, false, false, true, false, false, false, false, false, null));
            assertTrue(breakpoints.contains(2));

            // Repintar (p. ej. tras compilar con errores) conserva las marcas del depurador
            LineNumberGutter.apply(area, true, Set.of(2), Set.of());
            HBox again = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(0));
            assertEquals(3, again.getChildren().size());

            LineNumberGutter.setDebugMarkers(area, null);
            HBox plain = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(0));
            assertEquals(2, plain.getChildren().size());
        });
    }

    @Test
    void combinesLineNumbersAndDiagnosticMarkers() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb\nc");
            LineNumberGutter.apply(area, true, Set.of(2), Set.of(3));

            var factory = area.getParagraphGraphicFactory();
            assertNotNull(factory);

            HBox gutter = assertInstanceOf(HBox.class, factory.apply(0));
            assertEquals(2, gutter.getChildren().size());
            assertTrue(gutter.getChildren().get(1) instanceof Label);
        });
    }

    @Test
    void reservesTheSameDigitsForEveryLineWithAMinimumOfFour() {
        assertEquals(4, LineNumberGutter.gutterDigits(0));
        assertEquals(4, LineNumberGutter.gutterDigits(9));
        assertEquals(4, LineNumberGutter.gutterDigits(10));
        assertEquals(4, LineNumberGutter.gutterDigits(9999));
        assertEquals(5, LineNumberGutter.gutterDigits(10000));
    }

    @Test
    void lineNumbersAreNotPaddedAndShareTheSameMinimumWidth() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\n".repeat(11));
            LineNumberGutter.apply(area, true);

            var factory = area.getParagraphGraphicFactory();
            Label one = assertInstanceOf(Label.class, factory.apply(0));
            Label ten = assertInstanceOf(Label.class, factory.apply(9));
            assertEquals("1", one.getText());
            assertEquals("10", ten.getText());
            assertTrue(one.getMinWidth() > 0);
            assertEquals(one.getMinWidth(), ten.getMinWidth());
        });
    }

    @Test
    void gutterMarkerShowsTheCompilerMessageAsTooltip() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb\nc");
            new CompilationDiagnosticsUiHelper().apply(area, Set.of(2), Set.of(),
                    java.util.Map.of(2, "expected ';' before '}' token"), true);

            assertEquals("expected ';' before '}' token",
                    DiagnosticMessages.messageFor(area, 2).orElseThrow());
            HBox gutter = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(1));
            Label marker = assertInstanceOf(Label.class, gutter.getChildren().get(0));
            assertEquals("expected ';' before '}' token", marker.getTooltip().getText());

            new CompilationDiagnosticsUiHelper().clear(area, true);
            assertTrue(DiagnosticMessages.messageFor(area, 2).isEmpty());
        });
    }

    @Test
    void bookmarksAreDrawnInTheGutterAndFollowTheirLine() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb\nc");
            LineNumberGutter.apply(area, true);
            area.moveTo(1, 0);
            EditorBookmarks.toggleAtCaret(area);

            HBox marked = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(1));
            assertTrue(marked.getChildren().get(0).getStyleClass().contains("bookmark-gutter-set"));
            HBox plain = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(0));
            assertTrue(!plain.getChildren().get(0).getStyleClass().contains("bookmark-gutter-set"));

            area.insertText(0, "nueva\n");
            HBox moved = assertInstanceOf(HBox.class, area.getParagraphGraphicFactory().apply(2));
            assertTrue(moved.getChildren().get(0).getStyleClass().contains("bookmark-gutter-set"));
            assertEquals(java.util.Set.of(2), EditorBookmarks.of(area).orElseThrow().lines());

            area.moveTo(0);
            EditorBookmarks.goToNext(area, false);
            assertEquals(2, area.getCurrentParagraph());
        });
    }

    @Test
    void restoredBookmarksSkipMissingLinesAndChangesAreReported() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb\nc");
            LineNumberGutter.apply(area, true);
            int[] changes = {0};
            EditorBookmarks.restore(area, java.util.List.of(1, 7));
            EditorBookmarks.setOnChange(area, () -> changes[0]++);
            assertEquals(java.util.Set.of(1), EditorBookmarks.of(area).orElseThrow().lines());
            assertEquals(0, changes[0], "restaurar no cuenta como cambio");

            area.insertText(0, "x\n");
            assertEquals(1, changes[0]);
            area.moveTo(0);
            EditorBookmarks.toggleAtCaret(area);
            assertEquals(2, changes[0]);
            assertEquals(java.util.Set.of(0, 2), EditorBookmarks.of(area).orElseThrow().lines());
        });
    }

    private static void runOnFx(Consumer<CodeArea> action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.accept(new CodeArea());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        assertTrue(latch.await(10, TimeUnit.SECONDS), "FX task timed out");
        if (error.get() != null) {
            fail("Unexpected exception on FX thread", error.get());
        }
    }
}
