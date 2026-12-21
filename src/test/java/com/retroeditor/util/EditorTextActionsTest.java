package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.fxmisc.richtext.CodeArea;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;

class EditorTextActionsTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void transformsTheSelectionAsOneUndoStep() throws Exception {
        runOnFx(area -> {
            area.replaceText("b\nc\na");
            area.selectAll();
            assertTrue(EditorTextActions.sortLines(area, false));
            assertEquals("a\nb\nc", area.getText());
            assertEquals("a\nb\nc", area.getSelectedText());

            assertTrue(EditorTextActions.upperCase(area));
            assertEquals("A\nB\nC", area.getText());

            area.undo();
            assertEquals("a\nb\nc", area.getText());
            area.undo();
            assertEquals("b\nc\na", area.getText());
        });
    }

    @Test
    void expandsAndShrinksTheSelectionStepByStep() throws Exception {
        runOnFx(area -> {
            area.replaceText("f(alpha, beta);");
            area.moveTo(3);
            assertTrue(EditorTextActions.expandSelection(area));
            assertEquals("alpha", area.getSelectedText());
            assertTrue(EditorTextActions.expandSelection(area));
            assertEquals("alpha, beta", area.getSelectedText());
            assertTrue(EditorTextActions.expandSelection(area));
            assertEquals("(alpha, beta)", area.getSelectedText());

            assertTrue(EditorTextActions.shrinkSelection(area));
            assertEquals("alpha, beta", area.getSelectedText());
            assertTrue(EditorTextActions.shrinkSelection(area));
            assertEquals("alpha", area.getSelectedText());

            // Si el usuario cambia la seleccion a mano, ya no hay a donde volver.
            area.selectRange(0, 1);
            assertFalse(EditorTextActions.shrinkSelection(area));
        });
    }

    @Test
    void cleansUpBeforeSavingInOneUndoStepKeepingTheCaret() throws Exception {
        runOnFx(area -> {
            area.replaceText("int a;   \n\tb();\t\nreturn;  ");
            area.moveTo(1, 4);
            assertTrue(EditorTextActions.cleanUpForSave(area, true, true));
            assertEquals("int a;\n\tb();\nreturn;\n", area.getText());
            assertEquals(area.getAbsolutePosition(1, 4), area.getCaretPosition());
            assertFalse(EditorTextActions.cleanUpForSave(area, true, true), "ya estaba limpio");

            area.undo();
            assertEquals("int a;   \n\tb();\t\nreturn;  ", area.getText());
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
