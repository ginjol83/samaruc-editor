package com.retroeditor.controller.problems;

import java.util.function.BiFunction;
import java.util.function.Consumer;

import com.retroeditor.service.problems.Problem;
import com.retroeditor.service.problems.ProblemsService;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Pestaña "Problemas" del panel inferior: errores y avisos de la última compilación, filtrables
 * por texto y gravedad. Doble clic o Intro abre el fichero en la línea. Todo en el hilo de JavaFX.
 */
public final class ProblemsPanel {

    private final ProblemsService problems;
    private final BiFunction<String, String, String> messages;
    private final Tab tab = new Tab();
    private final TextField filter = new TextField();
    private final ToggleButton errors = new ToggleButton();
    private final ToggleButton warnings = new ToggleButton();
    private final ListView<Problem> list = new ListView<>();
    private final Label placeholder = new Label();

    /**
     * @param problems problemas de la compilación (los añade quien lee la salida del compilador)
     * @param messages textos traducidos: (clave, texto por defecto) → texto
     * @param open     abre el fichero del problema en su línea
     */
    public ProblemsPanel(ProblemsService problems, BiFunction<String, String, String> messages, Consumer<Problem> open) {
        this.problems = problems;
        this.messages = messages;

        errors.setSelected(true);
        warnings.setSelected(true);
        errors.setGraphic(dot("diag-legend-dot-error"));
        warnings.setGraphic(dot("diag-legend-dot-warning"));
        errors.getStyleClass().add("output-header-button");
        warnings.getStyleClass().add("output-header-button");
        errors.selectedProperty().addListener((obs, was, now) -> refresh());
        warnings.selectedProperty().addListener((obs, was, now) -> refresh());
        filter.textProperty().addListener((obs, was, now) -> refresh());
        filter.setPrefColumnCount(18);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(6, filter, spacer, errors, warnings);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(2, 6, 2, 6));
        header.getStyleClass().add("output-header-bar");

        list.setCellFactory(view -> new ProblemCell());
        list.setPlaceholder(placeholder);
        list.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) openSelected(open);
        });
        list.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) openSelected(open);
        });

        BorderPane content = new BorderPane(list);
        content.setTop(header);
        tab.setContent(content);
        tab.setClosable(false);
        refreshTexts();
    }

    public Tab tab() {
        return tab;
    }

    /** Vuelve a pintar la lista y los contadores (tras añadir o borrar problemas). */
    public void refresh() {
        list.getItems().setAll(problems.filter(filter.getText(), errors.isSelected(), warnings.isSelected()));
        long errorCount = problems.count(Problem.Severity.ERROR);
        long warningCount = problems.count(Problem.Severity.WARNING);
        errors.setText(String.valueOf(errorCount));
        warnings.setText(String.valueOf(warningCount));
        long total = errorCount + warningCount;
        String title = messages.apply("tab.problems", "Problemas");
        tab.setText(total > 0 ? title + " (" + total + ")" : title);
    }

    /** Textos en el idioma actual. */
    public void refreshTexts() {
        filter.setPromptText(messages.apply("problems.filter", "Filtrar problemas..."));
        errors.setTooltip(new Tooltip(messages.apply("problems.errors", "Mostrar errores")));
        warnings.setTooltip(new Tooltip(messages.apply("problems.warnings", "Mostrar avisos")));
        placeholder.setText(messages.apply("problems.empty", "No hay problemas en la última compilación."));
        refresh();
    }

    private void openSelected(Consumer<Problem> open) {
        Problem selected = list.getSelectionModel().getSelectedItem();
        if (selected != null) open.accept(selected);
    }

    private static Label dot(String styleClass) {
        Label dot = new Label("●");
        dot.getStyleClass().addAll("diag-legend-dot", styleClass);
        return dot;
    }

    private static final class ProblemCell extends ListCell<Problem> {
        @Override
        protected void updateItem(Problem problem, boolean empty) {
            super.updateItem(problem, empty);
            if (empty || problem == null) {
                setText(null);
                setGraphic(null);
                setTooltip(null);
                return;
            }
            Label message = new Label(problem.message());
            Label location = new Label(problem.location());
            location.getStyleClass().add("diag-legend-text");
            HBox row = new HBox(6, dot(problem.severity() == Problem.Severity.ERROR
                ? "diag-legend-dot-error" : "diag-legend-dot-warning"), message, location);
            row.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(row);
            setTooltip(new Tooltip(problem.file().getAbsolutePath() + ":" + problem.line()));
        }
    }
}
