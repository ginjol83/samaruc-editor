package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.fxmisc.richtext.CodeArea;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

class MultiSelectionTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void altJSelectsTheWordThenAddsOccurrencesAndTypingReplacesAll() throws Exception {
        runOnFx((area, selection) -> {
            area.replaceText("foo bar foo baz foo");
            area.moveTo(1);

            selection.selectNextOccurrence();
            assertEquals("foo", area.getSelectedText());
            assertFalse(selection.isActive(), "la primera pulsacion solo selecciona la palabra");

            selection.selectNextOccurrence();
            assertEquals(2, selection.ranges().size());
            selection.selectAllOccurrences();
            assertEquals(3, selection.ranges().size());

            type(area, "x");
            assertEquals("x bar x baz x", area.getText());
            assertEquals(1, area.getCaretPosition());
            assertEquals(Set.of(7, 13), MultiCursorManager.getExtraCursors(area));
            assertFalse(selection.isActive());

            area.undo();
            assertEquals("foo bar foo baz foo", area.getText());
        });
    }

    @Test
    void columnSelectionWithTheKeyboardReplacesTheSameColumnsOnEveryLine() throws Exception {
        runOnFx((area, selection) -> {
            area.replaceText("abc\nabc\nabc");
            area.moveTo(1);
            press(area, KeyCode.DOWN, true, true, true);
            press(area, KeyCode.DOWN, true, true, true);
            press(area, KeyCode.RIGHT, true, true, true);
            assertEquals(3, selection.ranges().size());

            type(area, "Z");
            assertEquals("aZc\naZc\naZc", area.getText());
        });
    }

    @Test
    void backspaceOnAnEmptyColumnDeletesTheCharacterBeforeOnEveryLine() throws Exception {
        runOnFx((area, selection) -> {
            area.replaceText("abc\nabc\nabc");
            area.moveTo(1);
            press(area, KeyCode.DOWN, true, true, true);
            press(area, KeyCode.DOWN, true, true, true);

            press(area, KeyCode.BACK_SPACE, false, false, false);
            assertEquals("bc\nbc\nbc", area.getText());
        });
    }

    @Test
    void copyJoinsTheSelectionsAndAnyOtherSelectionChangeClearsThem() throws Exception {
        runOnFx((area, selection) -> {
            area.replaceText("ab cd ab");
            area.selectRange(0, 2);
            selection.selectAllOccurrences();
            assertTrue(selection.isActive());

            Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", KeyCode.C,
                    false, true, false, false));
            assertEquals("ab\nab", Clipboard.getSystemClipboard().getString());

            area.selectRange(3, 5);
            assertFalse(selection.isActive());
        });
    }

    private static void type(CodeArea area, String text) {
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, text,
                KeyCode.getKeyCode(text.toUpperCase()), false, false, false, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_TYPED, text, "", KeyCode.UNDEFINED,
                false, false, false, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, text,
                KeyCode.getKeyCode(text.toUpperCase()), false, false, false, false));
    }

    private static void press(CodeArea area, KeyCode code, boolean shift, boolean ctrl, boolean alt) {
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", code,
                shift, ctrl, alt, false));
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, "", code,
                shift, ctrl, alt, false));
    }

    private interface AreaTest {
        void run(CodeArea area, MultiSelection selection);
    }

    private static void runOnFx(AreaTest action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                CodeArea area = new CodeArea();
                MultiCursorManager.attach(area);
                MultiSelection selection = MultiSelection.install(area);
                TabIndentKeys.install(area);
                action.run(area, selection);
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
