package com.retroeditor.controller.home;

import com.retroeditor.service.markdown.MarkdownDocument;
import com.retroeditor.util.MarkdownView;

import java.io.File;
import java.net.URL;
import java.util.List;
import java.util.function.Consumer;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextFlow;

/**
 * Pestaña de inicio con controles JavaFX (antes era una página HTML en un WebView).
 * Solo pinta: los textos y las listas llegan en {@link Content} y las acciones en {@link Actions}.
 * El aspecto está en {@code /css/home.css}.
 */
public final class HomeView {

    private static final String STYLESHEET = "/css/home.css";
    private static final double WIDE_LAYOUT_MIN_WIDTH = 900;

    /** Enlace externo (toolchains). */
    public record Link(String text, String url) {
    }

    /** Todo lo que muestra la página, ya traducido. */
    public record Content(
        String welcomeTitle,
        String welcomeText,
        String shortcutsTitle,
        List<String> shortcuts,
        String whatsNewTitle,
        String versionLabel,
        List<String> whatsNewItems,
        String whatsNewSource,
        String recentProjectsTitle,
        List<File> recentProjects,
        String recentFilesTitle,
        List<File> recentFiles,
        String emptyRecentText,
        String toolchainsTitle,
        List<Link> toolchainLinks,
        String noShowAgainText,
        boolean showOnStartup
    ) {
    }

    /** Lo que se puede hacer desde la página. */
    public interface Actions {
        void openProject(File projectDir);

        void openFile(File file);

        void openUrl(String url);

        void setShowOnStartup(boolean show);
    }

    private HomeView() {
    }

    public static Node build(Content content, Actions actions) {
        VBox mainColumn = new VBox(
            card(content.shortcutsTitle(), shortcuts(content.shortcuts())),
            card(content.whatsNewTitle(), whatsNew(content))
        );
        mainColumn.getStyleClass().add("home-column");

        VBox sideColumn = new VBox(
            card(content.recentProjectsTitle(),
                recentList(content.recentProjects(), content.emptyRecentText(), actions::openProject)),
            card(content.recentFilesTitle(),
                recentList(content.recentFiles(), content.emptyRecentText(), actions::openFile)),
            card(content.toolchainsTitle(), toolchainLinks(content.toolchainLinks(), actions))
        );
        sideColumn.getStyleClass().add("home-column");

        GridPane dashboard = new GridPane();
        dashboard.getStyleClass().add("home-dashboard");
        ColumnConstraints main = new ColumnConstraints();
        main.setPercentWidth(64);
        ColumnConstraints side = new ColumnConstraints();
        side.setPercentWidth(36);

        Label title = new Label(content.welcomeTitle());
        title.getStyleClass().add("home-title");
        Label subtitle = new Label(content.welcomeText());
        subtitle.getStyleClass().add("home-subtitle");
        subtitle.setWrapText(true);
        VBox header = new VBox(title, subtitle);
        header.getStyleClass().add("home-header");

        CheckBox noShow = new CheckBox(content.noShowAgainText());
        noShow.getStyleClass().add("home-no-show");
        noShow.setSelected(!content.showOnStartup());
        noShow.selectedProperty().addListener((obs, was, selected) -> actions.setShowOnStartup(!selected));
        HBox footer = new HBox(noShow);
        footer.getStyleClass().add("home-footer");
        footer.setAlignment(Pos.CENTER);

        VBox page = new VBox(header, dashboard, footer);
        page.getStyleClass().add("home-page");
        page.setMaxWidth(1200);

        ScrollPane scroll = new ScrollPane(wrapCentered(page));
        scroll.getStyleClass().add("home-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        URL css = HomeView.class.getResource(STYLESHEET);
        if (css != null) scroll.getStylesheets().add(css.toExternalForm());

        // Dos columnas si cabe; en ventanas estrechas, una debajo de otra.
        scroll.widthProperty().addListener((obs, oldWidth, width) ->
            layoutColumns(dashboard, mainColumn, sideColumn, main, side, width.doubleValue()));
        layoutColumns(dashboard, mainColumn, sideColumn, main, side, WIDE_LAYOUT_MIN_WIDTH);
        return scroll;
    }

    private static void layoutColumns(GridPane dashboard, VBox mainColumn, VBox sideColumn,
                                      ColumnConstraints main, ColumnConstraints side, double width) {
        boolean wide = width >= WIDE_LAYOUT_MIN_WIDTH;
        Boolean current = (Boolean) dashboard.getProperties().get("home.wide");
        if (current != null && current == wide) return;
        dashboard.getProperties().put("home.wide", wide);

        dashboard.getChildren().clear();
        dashboard.getColumnConstraints().clear();
        if (wide) {
            dashboard.getColumnConstraints().setAll(main, side);
            dashboard.add(mainColumn, 0, 0);
            dashboard.add(sideColumn, 1, 0);
        } else {
            ColumnConstraints single = new ColumnConstraints();
            single.setPercentWidth(100);
            dashboard.getColumnConstraints().setAll(single);
            dashboard.add(mainColumn, 0, 0);
            dashboard.add(sideColumn, 0, 1);
        }
    }

    private static Node wrapCentered(VBox page) {
        HBox wrapper = new HBox(page);
        wrapper.setAlignment(Pos.TOP_CENTER);
        wrapper.getStyleClass().add("home-root");
        HBox.setHgrow(page, Priority.ALWAYS);
        return wrapper;
    }

    private static VBox card(String title, Node body) {
        Label heading = new Label(title);
        heading.getStyleClass().add("home-card-title");
        Region line = new Region();
        line.getStyleClass().add("home-card-title-line");
        HBox.setHgrow(line, Priority.ALWAYS);
        HBox titleRow = new HBox(heading, line);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.getStyleClass().add("home-card-title-row");

        VBox card = new VBox(titleRow, body);
        card.getStyleClass().add("home-card");
        return card;
    }

    private static Node shortcuts(List<String> shortcuts) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("home-shortcuts");
        ColumnConstraints half = new ColumnConstraints();
        half.setPercentWidth(50);
        grid.getColumnConstraints().setAll(half, half);
        for (int i = 0; i < shortcuts.size(); i++) {
            Label item = new Label(shortcuts.get(i));
            item.getStyleClass().add("home-shortcut");
            item.setMaxWidth(Double.MAX_VALUE);
            item.setWrapText(true);
            grid.add(item, i % 2, i / 2);
        }
        return grid;
    }

    private static Node whatsNew(Content content) {
        Label version = new Label(content.versionLabel());
        version.getStyleClass().add("home-version-pill");

        VBox items = new VBox();
        items.getStyleClass().add("home-release-notes");
        for (String item : content.whatsNewItems()) {
            // Las entradas del CHANGELOG llevan **negrita** y `código`.
            TextFlow flow = MarkdownView.flow(MarkdownDocument.parseInline(item));
            flow.getStyleClass().add("home-release-note");
            items.getChildren().add(flow);
        }

        Label source = new Label(content.whatsNewSource());
        source.getStyleClass().add("home-source");
        return new VBox(version, items, source);
    }

    private static Node recentList(List<File> entries, String emptyText, Consumer<File> open) {
        VBox list = new VBox();
        list.getStyleClass().add("home-recent-list");
        if (entries.isEmpty()) {
            Label empty = new Label(emptyText);
            empty.getStyleClass().add("home-recent-empty");
            empty.setMaxWidth(Double.MAX_VALUE);
            list.getChildren().add(empty);
            return list;
        }
        for (File file : entries) {
            Label name = new Label(file.getName());
            name.getStyleClass().add("home-recent-name");
            Label path = new Label(file.getAbsolutePath());
            path.getStyleClass().add("home-recent-path");
            VBox text = new VBox(name, path);

            Button entry = new Button();
            entry.setGraphic(text);
            entry.getStyleClass().add("home-recent-item");
            entry.setMaxWidth(Double.MAX_VALUE);
            entry.setAlignment(Pos.CENTER_LEFT);
            entry.setTooltip(new Tooltip(file.getAbsolutePath()));
            entry.setOnAction(e -> open.accept(file));
            list.getChildren().add(entry);
        }
        return list;
    }

    private static Node toolchainLinks(List<Link> links, Actions actions) {
        VBox box = new VBox();
        box.getStyleClass().add("home-toolchain-links");
        for (Link link : links) {
            Label text = new Label(link.text());
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(text, spacer, new Label("→"));
            row.setAlignment(Pos.CENTER_LEFT);

            Button button = new Button();
            button.setGraphic(row);
            button.getStyleClass().add("home-toolchain-link");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setTooltip(new Tooltip(link.url()));
            button.setOnAction(e -> actions.openUrl(link.url()));
            row.prefWidthProperty().bind(button.widthProperty().subtract(36));
            box.getChildren().add(button);
        }
        return box;
    }
}
