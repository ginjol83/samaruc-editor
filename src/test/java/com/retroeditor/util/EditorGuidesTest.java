package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Line;
import javafx.stage.Stage;

class EditorGuidesTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void drawsTheRulerAtItsColumnAndOneGuidePerIndentLevel() throws Exception {
        runOnFx(() -> {
            CodeArea area = new CodeArea("int f() {\n    if (x) {\n        y();\n    }\n}");
            area.setStyle("-fx-font-family: \"Monospaced\"; -fx-font-size: 14px;");
            VirtualizedScrollPane<CodeArea> scroll = new VirtualizedScrollPane<>(area);
            StackPane root = (StackPane) EditorGuides.wrap(scroll, new EditorGuides.Settings(4, true));
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 400, 200));
            try {
                stage.show();
                pump(root);
                EditorGuides guides = EditorGuides.of(area).orElseThrow();
                guides.refresh();

                Pane overlay = (Pane) root.getChildren().get(1);
                List<Line> rulers = lines(overlay, "editor-column-ruler");
                List<Line> indent = lines(overlay, "editor-indent-guide");
                assertEquals(1, rulers.size());
                // Linea 1 (1 guia), linea 2 (2 guias), linea 3 (1 guia).
                assertEquals(4, indent.size());

                // La regla de la columna 4 cae entre el espacio y la "f" de "int f()":
                // el punto medio entre el final de uno y el principio de otro.
                Bounds space = area.getCharacterBoundsOnScreen(3, 4).orElseThrow();
                Bounds f = area.getCharacterBoundsOnScreen(4, 5).orElseThrow();
                double boundary = (space.getMaxX() + f.getMinX()) / 2;
                double rulerScreenX = overlay.localToScreen(rulers.get(0).getStartX(), 0).getX();
                assertEquals(boundary, rulerScreenX, 0.75);

                guides.setSettings(EditorGuides.Settings.NONE);
                guides.refresh();
                assertTrue(overlay.getChildren().isEmpty());
            } finally {
                stage.close();
            }
        });
    }

    private static List<Line> lines(Pane overlay, String styleClass) {
        return overlay.getChildren().stream()
            .filter(node -> node instanceof Line && node.getStyleClass().contains(styleClass))
            .map(Line.class::cast)
            .toList();
    }

    private static void pump(Parent root) {
        for (int i = 0; i < 3; i++) {
            root.applyCss();
            root.layout();
        }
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
