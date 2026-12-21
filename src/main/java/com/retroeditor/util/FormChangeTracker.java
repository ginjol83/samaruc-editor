package com.retroeditor.util;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Accordion;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToolBar;

/**
 * Recuerda el valor de los campos de un formulario (texto, casillas,
 * combos, spinners…) y dice si el usuario los ha cambiado desde la ultima
 * instantanea. Recorre tambien el contenido de las pestañas no visibles, asi
 * que sirve antes de que el formulario se muestre.
 */
public final class FormChangeTracker {

    private static final String IGNORE_KEY = FormChangeTracker.class.getName() + ".ignore";

    private final Map<Node, Object> saved = new IdentityHashMap<>();

    /** Excluye un campo del seguimiento (p. ej. uno oculto que se rellena solo). */
    public static void ignore(Node node) {
        if (node != null) node.getProperties().put(IGNORE_KEY, Boolean.TRUE);
    }

    /** Toma como "guardados" los valores actuales de los campos bajo {@code root}. */
    public void snapshot(Node root) {
        forEachField(root, field -> saved.put(field, valueOf(field)));
    }

    /** Si algun campo bajo {@code root} difiere de su ultima instantanea. */
    public boolean isDirty(Node root) {
        return !changedFields(root).isEmpty();
    }

    /** Campos bajo {@code root} cuyo valor difiere de su ultima instantanea. */
    public List<Node> changedFields(Node root) {
        List<Node> changed = new ArrayList<>();
        forEachField(root, field -> {
            if (saved.containsKey(field) && !Objects.equals(saved.get(field), valueOf(field))) {
                changed.add(field);
            }
        });
        return changed;
    }

    static void forEachField(Node node, Consumer<Node> action) {
        if (node == null || Boolean.TRUE.equals(node.getProperties().get(IGNORE_KEY))) return;
        if (isField(node)) {
            action.accept(node);
            return;
        }
        if (node instanceof TabPane tabPane) {
            for (Tab tab : tabPane.getTabs()) forEachField(tab.getContent(), action);
        } else if (node instanceof ScrollPane scrollPane) {
            forEachField(scrollPane.getContent(), action);
        } else if (node instanceof TitledPane titledPane) {
            forEachField(titledPane.getContent(), action);
        } else if (node instanceof Accordion accordion) {
            for (TitledPane pane : accordion.getPanes()) forEachField(pane, action);
        } else if (node instanceof SplitPane splitPane) {
            for (Node item : splitPane.getItems()) forEachField(item, action);
        } else if (node instanceof ToolBar toolBar) {
            for (Node item : toolBar.getItems()) forEachField(item, action);
        } else if (node instanceof Control) {
            // Listas, botones, etiquetas…: no son campos ni contienen campos.
        } else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) forEachField(child, action);
        }
    }

    static boolean isField(Node node) {
        if (node instanceof TextInputControl text) return text.isEditable();
        return node instanceof CheckBox
            || node instanceof ToggleButton
            || node instanceof ComboBoxBase<?>
            || node instanceof ChoiceBox<?>
            || node instanceof Spinner<?>
            || node instanceof Slider;
    }

    static Object valueOf(Node node) {
        if (node instanceof TextInputControl text) return text.getText() == null ? "" : text.getText();
        if (node instanceof CheckBox check) return check.isIndeterminate() ? null : check.isSelected();
        if (node instanceof ToggleButton toggle) return toggle.isSelected();
        if (node instanceof ComboBoxBase<?> combo) return combo.getValue();
        if (node instanceof ChoiceBox<?> choice) return choice.getValue();
        if (node instanceof Spinner<?> spinner) return spinner.getValue();
        if (node instanceof Slider slider) return slider.getValue();
        return null;
    }
}
