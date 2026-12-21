package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.stage.Stage;

class EditorTextMetricsTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
        // Estas pruebas cierran ventanas: sin esto, al cerrar la ultima JavaFX se apaga
        // y los runLater de las clases de prueba siguientes no llegan a ejecutarse.
        Platform.setImplicitExit(false);
    }

    @Test
    void columnsMatchTheRealCharacterPositionsFarFromTheStart() throws Exception {
        runOnFx(() -> {
            String line = "\tskip\n" + "x".repeat(60);
            CodeArea area = new CodeArea(line);
            area.setStyle("-fx-font-family: \"Monospaced\"; -fx-font-size: 14px;");
            VirtualizedScrollPane<CodeArea> scroll = new VirtualizedScrollPane<>(area);
            Stage stage = new Stage();
            stage.setScene(new Scene(scroll, 800, 120));
            try {
                stage.show();
                for (int i = 0; i < 3; i++) {
                    scroll.applyCss();
                    scroll.layout();
                }
                EditorTextMetrics metrics = EditorTextMetrics.measure(area).orElseThrow();
                int secondLine = area.getAbsolutePosition(1, 0);
                for (int column : new int[] {0, 10, 40, 59}) {
                    Bounds box = area.getCharacterBoundsOnScreen(secondLine + column, secondLine + column + 1).orElseThrow();
                    assertEquals(column, metrics.columnAt(box.getCenterX() - metrics.charWidth() / 2),
                        "columna " + column);
                }
            } finally {
                stage.close();
            }
        });
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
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
