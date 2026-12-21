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
import javafx.geometry.Point2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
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
        // Estas pruebas cierran ventanas: sin esto, al cerrar la ultima JavaFX se apaga
        // y los runLater de las clases de prueba siguientes no llegan a ejecutarse.
        Platform.setImplicitExit(false);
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

    @Test
    void paintsADotOnEverySpaceWhenWhitespaceIsShown() throws Exception {
        runOnFx(() -> {
            CodeArea area = new CodeArea("a b\n\tc");
            area.setStyle("-fx-font-family: \"Monospaced\"; -fx-font-size: 14px;");
            VirtualizedScrollPane<CodeArea> scroll = new VirtualizedScrollPane<>(area);
            StackPane root = (StackPane) EditorGuides.wrap(scroll, new EditorGuides.Settings(0, false, true));
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 300, 120));
            try {
                stage.show();
                pump(root);
                EditorGuides.of(area).orElseThrow().refresh();

                Pane overlay = (Pane) root.getChildren().get(1);
                Canvas canvas = (Canvas) overlay.getChildren().stream()
                    .filter(Canvas.class::isInstance).findFirst().orElseThrow();
                WritableImage image = canvas.snapshot(transparent(), null);

                Bounds space = area.getCharacterBoundsOnScreen(1, 2).orElseThrow();
                Point2D center = overlay.screenToLocal(space.getCenterX(), space.getCenterY());
                assertTrue(image.getPixelReader().getColor((int) center.getX(), (int) center.getY()).getOpacity() > 0,
                    "deberia haber un punto en el espacio");
                Bounds letter = area.getCharacterBoundsOnScreen(0, 1).orElseThrow();
                Point2D letterCenter = overlay.screenToLocal(letter.getCenterX(), letter.getCenterY());
                assertEquals(0.0, image.getPixelReader().getColor((int) letterCenter.getX(), (int) letterCenter.getY()).getOpacity(),
                    "sobre una letra no se pinta nada");
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void highlightsTheOtherOccurrencesOfTheWordAtTheCaret() throws Exception {
        runOnFx(() -> {
            CodeArea area = new CodeArea("int count;\ncount = count + 1;\nint counter;");
            area.setStyle("-fx-font-family: \"Monospaced\"; -fx-font-size: 14px;");
            VirtualizedScrollPane<CodeArea> scroll = new VirtualizedScrollPane<>(area);
            StackPane root = (StackPane) EditorGuides.wrap(scroll, new EditorGuides.Settings(0, false, false, true));
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 400, 160));
            try {
                stage.show();
                pump(root);
                area.moveTo(6);
                EditorGuides guides = EditorGuides.of(area).orElseThrow();
                guides.refresh();

                Pane overlay = (Pane) root.getChildren().get(1);
                List<javafx.scene.shape.Rectangle> boxes = overlay.getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("editor-occurrence"))
                    .map(javafx.scene.shape.Rectangle.class::cast)
                    .toList();
                // "count" en la linea 1 y dos veces en la 2; "counter" no cuenta.
                assertEquals(3, boxes.size());

                area.moveTo(area.getText().indexOf("1;"));
                guides.refresh();
                assertTrue(overlay.getChildren().stream()
                    .noneMatch(node -> node.getStyleClass().contains("editor-occurrence")));
            } finally {
                stage.close();
            }
        });
    }

    private static SnapshotParameters transparent() {
        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return params;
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
