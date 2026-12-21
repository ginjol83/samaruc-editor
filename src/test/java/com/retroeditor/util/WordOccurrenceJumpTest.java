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

class WordOccurrenceJumpTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void jumpsBetweenWholeWordOccurrencesAndWraps() throws Exception {
        runOnFx(area -> {
            area.replaceText("x = xs + x;\ny = x;");
            area.moveTo(0);
            assertTrue(WordOccurrenceJump.jump(area, false));
            assertEquals(new javafx.scene.control.IndexRange(9, 10), area.getSelection());
            assertTrue(WordOccurrenceJump.jump(area, false));
            assertEquals(16, area.getSelection().getStart());
            assertTrue(WordOccurrenceJump.jump(area, false));
            assertEquals(0, area.getSelection().getStart(), "da la vuelta");
            assertTrue(WordOccurrenceJump.jump(area, false));
            assertEquals(9, area.getSelection().getStart(), "sigue buscando palabras enteras: salta \"xs\"");
            assertTrue(WordOccurrenceJump.jump(area, true));
            assertEquals(0, area.getSelection().getStart());
            assertTrue(WordOccurrenceJump.jump(area, true));
            assertEquals(16, area.getSelection().getStart(), "hacia atras tambien");

            area.replaceText("solo");
            area.moveTo(2);
            assertFalse(WordOccurrenceJump.jump(area, false));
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
