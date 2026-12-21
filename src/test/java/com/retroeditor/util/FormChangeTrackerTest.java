package com.retroeditor.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

class FormChangeTrackerTest {

    @BeforeAll
    static void initJfx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException ignored) {
        }
    }

    @Test
    void detectsChangesPerTabIncludingHiddenTabsAndScrollPanes() throws Exception {
        runOnFx(() -> {
            TextField name = new TextField("a");
            CheckBox flag = new CheckBox();
            ComboBox<String> combo = new ComboBox<>();
            combo.getItems().addAll("x", "y");
            combo.setValue("x");
            Spinner<Integer> spinner = new Spinner<>(0, 100, 75);
            TextField readOnly = new TextField("r");
            readOnly.setEditable(false);
            TextField hidden = new TextField("h");
            FormChangeTracker.ignore(hidden);

            Tab first = new Tab("1", new VBox(name, flag, new Button("Guardar"), readOnly, hidden));
            Tab second = new Tab("2", new ScrollPane(new VBox(combo, spinner)));
            TabPane tabs = new TabPane(first, second);

            FormChangeTracker tracker = new FormChangeTracker();
            tracker.snapshot(tabs);
            assertFalse(tracker.isDirty(tabs));

            name.setText("b");
            readOnly.setText("cambiado por codigo");
            hidden.setText("cambiado por codigo");
            assertTrue(tracker.isDirty(first.getContent()));
            assertFalse(tracker.isDirty(second.getContent()));
            assertEquals(List.of(name), tracker.changedFields(tabs));

            name.setText("a");
            assertFalse(tracker.isDirty(tabs), "volver al valor guardado no cuenta como cambio");

            flag.setSelected(true);
            combo.setValue("y");
            spinner.getValueFactory().setValue(80);
            assertEquals(3, tracker.changedFields(tabs).size());

            tracker.snapshot(second.getContent());
            assertTrue(tracker.isDirty(tabs), "la casilla de la primera pestaña sigue sin guardar");
            assertFalse(tracker.isDirty(second.getContent()));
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
