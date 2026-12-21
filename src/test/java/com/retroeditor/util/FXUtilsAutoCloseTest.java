package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import javafx.event.Event;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/** Autocierre de parejas y escritura con varios cursores, tambien con AltGr (teclado espanol). */
class FXUtilsAutoCloseTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void closesBracketsTypedWithOrWithoutAltGr() throws Exception {
        runOnFx(area -> {
            typed(area, "(", false, false);
            assertEquals("()", area.getText());
            assertEquals(1, area.getCaretPosition());

            // AltGr+7 en el teclado espanol: llega como Ctrl+Alt.
            typed(area, "{", true, true);
            assertEquals("({})", area.getText());
            assertEquals(2, area.getCaretPosition());

            // Saltar el cierre que ya esta escrito.
            typed(area, "}", true, true);
            typed(area, ")", false, false);
            assertEquals("({})", area.getText());
            assertEquals(4, area.getCaretPosition());
        });
    }

    @Test
    void aCtrlShortcutDoesNotWriteAnything() throws Exception {
        runOnFx(area -> {
            typed(area, "(", true, false);
            assertEquals("", area.getText());
        });
    }

    @Test
    void typingABracketOrQuoteWithASelectionSurroundsIt() throws Exception {
        runOnFx(area -> {
            area.replaceText("x = valor;");
            area.selectRange(4, 9);
            typed(area, "(", false, false);
            assertEquals("x = (valor);", area.getText());
            assertEquals("valor", area.getSelectedText());

            typed(area, "\"", false, false);
            assertEquals("x = (\"valor\");", area.getText());
            assertEquals("valor", area.getSelectedText());

            area.undo();
            area.undo();
            assertEquals("x = valor;", area.getText());
        });
    }

    @Test
    void severalCursorsReceiveCharactersTypedWithAltGr() throws Exception {
        runOnFx(area -> {
            area.replaceText("a\nb");
            area.moveTo(1);
            MultiCursorManager.addCursorAt(area, 3);

            typed(area, "[", true, true);
            assertEquals("a[\nb[", area.getText());
            assertEquals(Set.of(5), MultiCursorManager.getExtraCursors(area));
        });
    }

    private static void typed(CodeArea area, String character, boolean ctrl, boolean alt) {
        Event.fireEvent(area, new KeyEvent(KeyEvent.KEY_TYPED, character, "", KeyCode.UNDEFINED,
                false, ctrl, alt, false));
    }

    private static void runOnFx(Consumer<CodeArea> action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                CodeArea area = new CodeArea();
                MultiCursorManager.attach(area);
                MultiSelection.install(area);
                TabIndentKeys.install(area);
                new FXUtils().attachProfessionalEditingKeys(area);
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
