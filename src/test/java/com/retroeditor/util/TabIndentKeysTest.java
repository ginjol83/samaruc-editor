package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import javafx.event.Event;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

class TabIndentKeysTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void tabKeyInsertsSpacesInsteadOfATabCharacter() throws Exception {
        runOnFx(area -> {
            area.replaceText("ab");
            area.moveTo(2);
            pressTab(area, false);
            assertEquals("ab  ", area.getText());
            assertEquals(4, area.getCaretPosition());
        });
    }

    @Test
    void tabWithSeveralLinesSelectedIndentsThemAndShiftTabUndoesIt() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb\nc");
            area.selectRange(0, 3); // "a\nb"
            pressTab(area, false);
            assertEquals("    a\n    b\nc", area.getText());

            pressTab(area, true);
            assertEquals("a\nb\nc", area.getText());
        });
    }

    @Test
    void shiftTabOutdentsTheCaretLine() throws Exception {
        runOnFx(area -> {
            area.replaceText("      x");
            area.moveTo(7);
            pressTab(area, true);
            assertEquals("  x", area.getText());
            assertEquals(3, area.getCaretPosition());
        });
    }

    @Test
    void enterInsideBracesIndentsAndClosingBraceOutdents() throws Exception {
        runOnFx(area -> {
            area.replaceText("void f() {}");
            area.moveTo(10);
            pressEnter(area);
            assertEquals("void f() {\n    \n}", area.getText());
            assertEquals(15, area.getCaretPosition());

            area.replaceText("    if (a) {\n        ");
            area.moveTo(area.getLength());
            Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_TYPED, "}", "", KeyCode.UNDEFINED, false, false, false, false));
            assertEquals("    if (a) {\n    }", area.getText());
        });
    }

    @Test
    void backspaceInTheIndentationDeletesAWholeLevel() throws Exception {
        runOnFx(area -> {
            area.replaceText("        x");
            area.moveTo(8);
            press(area, KeyCode.BACK_SPACE, false);
            assertEquals("    x", area.getText());

            area.replaceText("    ab");
            area.moveTo(6);
            press(area, KeyCode.BACK_SPACE, false);
            assertEquals("    a", area.getText());
        });
    }

    @Test
    void backspaceBetweenAnEmptyPairDeletesBothHalves() throws Exception {
        runOnFx(area -> {
            area.replaceText("f()");
            area.moveTo(2);
            press(area, KeyCode.BACK_SPACE, false);
            assertEquals("f", area.getText());

            area.replaceText("s = \"\";");
            area.moveTo(5);
            press(area, KeyCode.BACK_SPACE, false);
            assertEquals("s = ;", area.getText());

            // Con algo dentro, solo el caracter anterior.
            area.replaceText("(a)");
            area.moveTo(2);
            press(area, KeyCode.BACK_SPACE, false);
            assertEquals("()", area.getText());
        });
    }
    @Test
    void homeTogglesBetweenTheFirstCharacterAndColumnZeroAndShiftSelects() throws Exception {
        runOnFx(area -> {
            area.replaceText("x\n    foo();");
            area.moveTo(area.getLength());
            press(area, KeyCode.HOME, false);
            assertEquals(6, area.getCaretPosition());
            press(area, KeyCode.HOME, false);
            assertEquals(2, area.getCaretPosition());

            area.moveTo(area.getLength());
            press(area, KeyCode.HOME, true);
            assertEquals("foo();", area.getSelectedText());
        });
    }

    private static void press(CodeArea area, KeyCode code, boolean shift) {
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, false, false, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code, shift, false, false, false));
    }

    private static void pressEnter(CodeArea area) {
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_TYPED, "\r", "", KeyCode.UNDEFINED, false, false, false, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.ENTER, false, false, false, false));
    }

    private static void pressTab(CodeArea area, boolean shift) {
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB, shift, false, false, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_TYPED, "\t", "", KeyCode.UNDEFINED, shift, false, false, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.TAB, shift, false, false, false));
    }

    private static void runOnFx(Consumer<CodeArea> action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                CodeArea area = new CodeArea();
                TabIndentKeys.install(area);
                action.accept(area);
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
