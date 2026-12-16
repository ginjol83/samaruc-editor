package com.retroeditor.util;

import com.retroeditor.service.markdown.MarkdownDocument;
import com.retroeditor.service.markdown.MarkdownDocument.Block;
import com.retroeditor.service.markdown.MarkdownDocument.CodeBlock;
import com.retroeditor.service.markdown.MarkdownDocument.Heading;
import com.retroeditor.service.markdown.MarkdownDocument.ListBlock;
import com.retroeditor.service.markdown.MarkdownDocument.Paragraph;
import com.retroeditor.service.markdown.MarkdownDocument.Quote;
import com.retroeditor.service.markdown.MarkdownDocument.Rule;
import com.retroeditor.service.markdown.MarkdownDocument.Span;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

/**
 * Vista de Markdown con controles JavaFX (sustituye al WebView). El aspecto está en
 * {@code /css/markdown.css}; los enlaces se abren en el navegador del sistema.
 */
public class MarkdownView extends ScrollPane {

    private static final String STYLESHEET = "/css/markdown.css";

    private final VBox content = new VBox();

    public MarkdownView() {
        getStyleClass().add("markdown-view");
        content.getStyleClass().add("markdown-content");
        setContent(content);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        URL css = MarkdownView.class.getResource(STYLESHEET);
        if (css != null) getStylesheets().add(css.toExternalForm());
    }

    /** Sustituye el contenido; {@code caption} se muestra encima en pequeño (puede ser nulo). */
    public void setMarkdown(String caption, String markdown) {
        List<Node> nodes = new ArrayList<>();
        if (caption != null && !caption.isBlank()) {
            Label meta = new Label(caption);
            meta.getStyleClass().add("md-meta");
            nodes.add(meta);
        }
        for (Block block : MarkdownDocument.parse(markdown)) {
            nodes.add(render(block));
        }
        content.getChildren().setAll(nodes);
    }

    private Node render(Block block) {
        if (block instanceof Heading heading) {
            TextFlow flow = flow(heading.spans());
            flow.getStyleClass().addAll("md-heading", "md-h" + heading.level());
            return flow;
        }
        if (block instanceof Paragraph paragraph) {
            TextFlow flow = flow(paragraph.spans());
            flow.getStyleClass().add("md-paragraph");
            return flow;
        }
        if (block instanceof Quote quote) {
            TextFlow flow = flow(quote.spans());
            flow.getStyleClass().add("md-quote");
            return flow;
        }
        if (block instanceof ListBlock list) {
            return renderList(list);
        }
        if (block instanceof CodeBlock code) {
            Text text = new Text(code.code());
            text.getStyleClass().add("md-code-text");
            TextFlow flow = new TextFlow(text);
            flow.getStyleClass().add("md-code-block");
            return flow;
        }
        if (block instanceof Rule) {
            Separator separator = new Separator();
            separator.getStyleClass().add("md-rule");
            return separator;
        }
        return new VBox();
    }

    private Node renderList(ListBlock list) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("md-list");
        int row = 0;
        for (List<Span> item : list.items()) {
            Label marker = new Label(list.ordered() ? (row + 1) + "." : "•");
            marker.getStyleClass().add("md-list-marker");
            marker.setMinWidth(USE_PREF_SIZE);
            TextFlow flow = flow(item);
            flow.getStyleClass().add("md-list-item");
            GridPane.setHgrow(flow, Priority.ALWAYS);
            grid.add(marker, 0, row);
            grid.add(flow, 1, row);
            row++;
        }
        grid.setPadding(new Insets(0, 0, 0, 8));
        return grid;
    }

    /** Párrafo con formato; también lo usa la pestaña de inicio para las novedades. */
    public static TextFlow flow(List<Span> spans) {
        TextFlow flow = new TextFlow();
        for (Span span : spans) {
            if (span.isLink()) {
                Hyperlink link = new Hyperlink(span.text());
                link.getStyleClass().add("md-link");
                link.setOnAction(e -> SystemBrowser.open(span.url(), null));
                flow.getChildren().add(link);
                continue;
            }
            Text text = new Text(span.text());
            text.getStyleClass().add("md-text");
            if (span.bold()) text.getStyleClass().add("md-bold");
            if (span.italic()) text.getStyleClass().add("md-italic");
            if (span.code()) text.getStyleClass().add("md-code");
            flow.getChildren().add(text);
        }
        return flow;
    }
}
