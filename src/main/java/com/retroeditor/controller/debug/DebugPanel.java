package com.retroeditor.controller.debug;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import com.retroeditor.service.debug.EmuliciousDebugSession.Frame;
import com.retroeditor.service.debug.EmuliciousDebugSession.Variable;

import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pestaña "Depurar" del panel inferior: botones de control, pila de llamadas, variables (se
 * cargan al desplegar) y expresiones vigiladas. Solo vista: las acciones las hace
 * {@link DebugController}. Todo en el hilo de JavaFX.
 */
final class DebugPanel {

    /** Acciones de los botones y listas. */
    interface Actions {
        void start();

        void resume();

        void pause();

        void stepOver();

        void stepIn();

        void stepOut();

        void stop();

        /** Se ha elegido un nivel de la pila: mostrar sus variables y su línea. */
        void frameSelected(Frame frame);

        /** Se ha añadido o quitado una expresión vigilada. */
        void watchesChanged();
    }

    /** Un nodo del árbol de variables; con {@code reference} &gt; 0 sus hijos se piden al desplegar. */
    record Node(String name, String value, int reference) {
        @Override
        public String toString() {
            return value.isEmpty() ? name : name + " = " + value;
        }
    }

    /** Texto y valor de una expresión vigilada. */
    record Watch(String expression, String value) {
        @Override
        public String toString() {
            return value == null ? expression : expression + " = " + value;
        }
    }

    private final BiFunction<String, String, String> messages;
    private final Tab tab = new Tab();
    private final Button start = new Button();
    private final Button resume = new Button();
    private final Button pause = new Button();
    private final Button stepOver = new Button();
    private final Button stepIn = new Button();
    private final Button stepOut = new Button();
    private final Button stop = new Button();
    private final Label status = new Label();
    private final Label stackTitle = new Label();
    private final Label variablesTitle = new Label();
    private final Label watchTitle = new Label();
    private final ListView<Frame> stack = new ListView<>();
    private final TreeView<Node> variables = new TreeView<>(new TreeItem<>());
    private final ListView<Watch> watches = new ListView<>();
    private final TextField watchInput = new TextField();
    private boolean updatingStack;

    DebugPanel(BiFunction<String, String, String> messages, Actions actions) {
        this.messages = messages;

        start.setOnAction(e -> actions.start());
        resume.setOnAction(e -> actions.resume());
        pause.setOnAction(e -> actions.pause());
        stepOver.setOnAction(e -> actions.stepOver());
        stepIn.setOnAction(e -> actions.stepIn());
        stepOut.setOnAction(e -> actions.stepOut());
        stop.setOnAction(e -> actions.stop());
        for (Button button : List.of(start, resume, pause, stepOver, stepIn, stepOut, stop)) {
            button.getStyleClass().add("output-header-button");
            button.setFocusTraversable(false);
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(4, start, resume, pause, stepOver, stepIn, stepOut, stop, spacer, status);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(2, 6, 2, 6));
        header.getStyleClass().add("output-header-bar");

        stack.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Frame frame, boolean empty) {
                super.updateItem(frame, empty);
                setText(empty || frame == null ? null : frame.name()
                    + frame.file().map(f -> "  " + f.getName() + ":" + frame.line()).orElse(""));
            }
        });
        stack.getSelectionModel().selectedItemProperty().addListener((obs, was, now) -> {
            if (now != null && !updatingStack) actions.frameSelected(now);
        });

        variables.setShowRoot(false);

        watchInput.setOnAction(e -> {
            String expression = watchInput.getText().trim();
            if (expression.isEmpty()) return;
            watches.getItems().add(new Watch(expression, null));
            watchInput.clear();
            actions.watchesChanged();
        });
        watches.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.DELETE || event.getCode() == KeyCode.BACK_SPACE) {
                Watch selected = watches.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    watches.getItems().remove(selected);
                    actions.watchesChanged();
                }
            }
        });

        VBox.setVgrow(stack, Priority.ALWAYS);
        VBox.setVgrow(variables, Priority.ALWAYS);
        VBox.setVgrow(watches, Priority.ALWAYS);
        SplitPane split = new SplitPane(
            column(stackTitle, stack),
            column(variablesTitle, variables),
            column(watchTitle, watchInput, watches));
        split.setOrientation(Orientation.HORIZONTAL);
        split.setDividerPositions(0.3, 0.65);

        BorderPane content = new BorderPane(split);
        content.setTop(header);
        tab.setContent(content);
        refreshTexts();
        setState(State.IDLE);
    }

    private static VBox column(javafx.scene.Node... children) {
        VBox box = new VBox(2, children);
        box.setPadding(new Insets(2, 4, 2, 4));
        return box;
    }

    Tab tab() {
        return tab;
    }

    /** Estado de la sesión, para activar los botones. */
    enum State { IDLE, STARTING, RUNNING, STOPPED }

    void setState(State state) {
        boolean active = state == State.RUNNING || state == State.STOPPED;
        start.setDisable(state != State.IDLE);
        resume.setDisable(state != State.STOPPED);
        stepOver.setDisable(state != State.STOPPED);
        stepIn.setDisable(state != State.STOPPED);
        stepOut.setDisable(state != State.STOPPED);
        pause.setDisable(state != State.RUNNING);
        stop.setDisable(!active && state != State.STARTING);
        status.setText(switch (state) {
            case IDLE -> msg("debug.state.idle", "Sin depurar");
            case STARTING -> msg("debug.state.starting", "Arrancando Emulicious...");
            case RUNNING -> msg("debug.state.running", "En ejecución");
            case STOPPED -> msg("debug.state.stopped", "Parado");
        });
        if (state != State.STOPPED) {
            clearStopData();
        }
    }

    void setStatus(String text) {
        status.setText(text);
    }

    private void clearStopData() {
        updatingStack = true;
        stack.getItems().clear();
        updatingStack = false;
        variables.getRoot().getChildren().clear();
        watches.getItems().replaceAll(w -> new Watch(w.expression(), null));
    }

    /** Muestra la pila y selecciona el primer nivel (sin avisar: lo hace quien llama). */
    void showStack(List<Frame> frames) {
        updatingStack = true;
        stack.getItems().setAll(frames);
        if (!frames.isEmpty()) stack.getSelectionModel().select(0);
        updatingStack = false;
    }

    /**
     * Muestra los grupos de variables del nivel elegido.
     *
     * @param loader pide los hijos de una referencia y los entrega al consumidor (en el hilo de JavaFX)
     */
    void showScopes(List<Node> scopes, ChildLoader loader) {
        TreeItem<Node> root = variables.getRoot();
        root.getChildren().clear();
        for (Node scope : scopes) {
            TreeItem<Node> item = lazyItem(scope, loader);
            root.getChildren().add(item);
        }
        // El primero (Locals) abierto
        if (!root.getChildren().isEmpty()) root.getChildren().get(0).setExpanded(true);
    }

    /** Pide los hijos de una referencia. */
    interface ChildLoader {
        void load(int reference, Consumer<List<Node>> children);
    }

    private TreeItem<Node> lazyItem(Node node, ChildLoader loader) {
        TreeItem<Node> item = new TreeItem<>(node);
        if (node.reference() > 0) {
            TreeItem<Node> loading = new TreeItem<>(new Node(msg("debug.loading", "Cargando..."), "", 0));
            item.getChildren().add(loading);
            boolean[] loaded = {false};
            item.expandedProperty().addListener((obs, was, now) -> {
                if (!now || loaded[0]) return;
                loaded[0] = true;
                loader.load(node.reference(), children -> {
                    item.getChildren().clear();
                    for (Node child : children) item.getChildren().add(lazyItem(child, loader));
                });
            });
        }
        return item;
    }

    List<String> watchExpressions() {
        return watches.getItems().stream().map(Watch::expression).toList();
    }

    /** Pone el valor de las expresiones vigiladas (mismo orden que {@link #watchExpressions()}). */
    void showWatchValue(String expression, String value) {
        watches.getItems().replaceAll(w -> w.expression().equals(expression) ? new Watch(expression, value) : w);
    }

    void refreshTexts() {
        tab.setText(msg("tab.debug", "Depurar"));
        stackTitle.setText(msg("debug.stack", "Pila de llamadas"));
        variablesTitle.setText(msg("debug.variables", "Variables"));
        watchTitle.setText(msg("debug.watch", "Vigilar"));
        watchInput.setPromptText(msg("debug.watch.prompt", "Expresión (Intro para añadir)"));
        label(start, "▶▶", "debug.start", "Depurar", "F7");
        label(resume, "▶", "debug.continue", "Continuar", "F8");
        label(pause, "⏸", "debug.pause", "Pausar", null);
        label(stepOver, "↷", "debug.stepOver", "Paso por encima", "F10");
        label(stepIn, "↓", "debug.stepIn", "Entrar", "F11");
        label(stepOut, "↑", "debug.stepOut", "Salir de la función", "Shift+F11");
        label(stop, "■", "debug.stop", "Detener", "Shift+F7");
        stack.setPlaceholder(new Label(msg("debug.empty", "Pon un breakpoint (F9 o clic en el margen) y pulsa F7.")));
    }

    private void label(Button button, String symbol, String key, String fallback, String shortcut) {
        String text = msg(key, fallback);
        button.setText(symbol);
        button.setTooltip(new Tooltip(shortcut == null ? text : text + " (" + shortcut + ")"));
    }

    private String msg(String key, String fallback) {
        return messages.apply(key, fallback);
    }

    /** Convierte una variable del servicio en nodo del árbol. */
    static Node node(Variable variable) {
        return new Node(variable.name(), variable.value(), variable.reference());
    }
}
