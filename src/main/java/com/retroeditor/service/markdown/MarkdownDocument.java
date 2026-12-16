package com.retroeditor.service.markdown;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Markdown reducido a bloques, para pintarlo con controles JavaFX (sin WebView).
 *
 * <p>Cubre lo que usa la vista previa del editor y la pestaña de inicio: títulos {@code #},
 * párrafos, citas {@code >}, listas {@code - * +} y numeradas, bloques {@code ```}, separadores
 * {@code ---} y, dentro de una línea, {@code `código`}, {@code **negrita**}, {@code *cursiva*} /
 * {@code _cursiva_} y {@code [enlace](url)}. Las líneas seguidas de un párrafo se unen, como
 * en Markdown.</p>
 */
public final class MarkdownDocument {

    /** Fragmento de texto de una línea con su formato. {@code url} no es nulo solo en enlaces. */
    public record Span(String text, boolean bold, boolean italic, boolean code, String url) {
        public static Span plain(String text) {
            return new Span(text, false, false, false, null);
        }

        public boolean isLink() {
            return url != null;
        }

        Span withEmphasis(boolean addBold, boolean addItalic) {
            return new Span(text, bold || addBold, italic || addItalic, code, url);
        }
    }

    public sealed interface Block permits Heading, Paragraph, Quote, ListBlock, CodeBlock, Rule {
    }

    public record Heading(int level, List<Span> spans) implements Block {
    }

    public record Paragraph(List<Span> spans) implements Block {
    }

    public record Quote(List<Span> spans) implements Block {
    }

    public record ListBlock(boolean ordered, List<List<Span>> items) implements Block {
    }

    public record CodeBlock(String code) implements Block {
    }

    public record Rule() implements Block {
    }

    private static final Pattern BULLET = Pattern.compile("[-*+]\\s+(.+)");
    private static final Pattern ORDERED = Pattern.compile("\\d+\\.\\s+(.+)");
    private static final Pattern RULE = Pattern.compile("(-\\s*){3,}|(\\*\\s*){3,}|(_\\s*){3,}");
    private static final Pattern INLINE = Pattern.compile(
        "`([^`]+)`"                                   // 1 código
            + "|\\*\\*([^*]+)\\*\\*"                  // 2 negrita
            + "|__([^_]+)__"                          // 3 negrita
            + "|(?<![*\\w])\\*([^*]+)\\*(?![*\\w])"   // 4 cursiva
            + "|(?<![_\\w])_([^_]+)_(?![_\\w])"       // 5 cursiva
            + "|\\[([^\\]]+)\\]\\(([^)\\s]+)\\)");    // 6 texto, 7 url

    private MarkdownDocument() {
    }

    public static List<Block> parse(String markdown) {
        String[] lines = (markdown != null ? markdown : "")
            .replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);

        List<Block> blocks = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        StringBuilder code = null;
        List<List<Span>> listItems = null;
        boolean listOrdered = false;

        for (String line : lines) {
            String trimmed = line.trim();

            if (trimmed.startsWith("```")) {
                if (code != null) {
                    blocks.add(new CodeBlock(stripTrailingNewline(code)));
                    code = null;
                } else {
                    flushParagraph(blocks, paragraph);
                    listItems = flushList(blocks, listItems, listOrdered);
                    code = new StringBuilder();
                }
                continue;
            }
            if (code != null) {
                code.append(line).append('\n');
                continue;
            }

            if (trimmed.isEmpty()) {
                flushParagraph(blocks, paragraph);
                listItems = flushList(blocks, listItems, listOrdered);
                continue;
            }

            if (trimmed.startsWith("#")) {
                flushParagraph(blocks, paragraph);
                listItems = flushList(blocks, listItems, listOrdered);
                int level = 0;
                while (level < trimmed.length() && trimmed.charAt(level) == '#') level++;
                blocks.add(new Heading(Math.min(6, level), parseInline(trimmed.substring(level).trim())));
                continue;
            }

            if (RULE.matcher(trimmed).matches()) {
                flushParagraph(blocks, paragraph);
                listItems = flushList(blocks, listItems, listOrdered);
                blocks.add(new Rule());
                continue;
            }

            if (trimmed.startsWith(">")) {
                flushParagraph(blocks, paragraph);
                listItems = flushList(blocks, listItems, listOrdered);
                blocks.add(new Quote(parseInline(trimmed.substring(1).trim())));
                continue;
            }

            Matcher bullet = BULLET.matcher(trimmed);
            Matcher ordered = ORDERED.matcher(trimmed);
            boolean isBullet = bullet.matches();
            boolean isOrdered = !isBullet && ordered.matches();
            if (isBullet || isOrdered) {
                flushParagraph(blocks, paragraph);
                if (listItems != null && listOrdered != isOrdered) {
                    listItems = flushList(blocks, listItems, listOrdered);
                }
                if (listItems == null) {
                    listItems = new ArrayList<>();
                    listOrdered = isOrdered;
                }
                listItems.add(parseInline((isBullet ? bullet : ordered).group(1).trim()));
                continue;
            }

            listItems = flushList(blocks, listItems, listOrdered);
            if (paragraph.length() > 0) paragraph.append(' ');
            paragraph.append(trimmed);
        }

        if (code != null) {
            blocks.add(new CodeBlock(stripTrailingNewline(code)));
        }
        flushParagraph(blocks, paragraph);
        flushList(blocks, listItems, listOrdered);
        return List.copyOf(blocks);
    }

    /** Formato dentro de una línea. El texto se devuelve tal cual: no hay escapes HTML. */
    public static List<Span> parseInline(String text) {
        List<Span> spans = new ArrayList<>();
        if (text == null || text.isEmpty()) return spans;

        Matcher m = INLINE.matcher(text);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) spans.add(Span.plain(text.substring(last, m.start())));
            if (m.group(1) != null) {
                spans.add(new Span(m.group(1), false, false, true, null));
            } else if (m.group(2) != null || m.group(3) != null) {
                // La negrita puede llevar dentro `código`, enlaces o cursiva.
                String inner = m.group(2) != null ? m.group(2) : m.group(3);
                for (Span span : parseInline(inner)) spans.add(span.withEmphasis(true, false));
            } else if (m.group(4) != null || m.group(5) != null) {
                String inner = m.group(4) != null ? m.group(4) : m.group(5);
                for (Span span : parseInline(inner)) spans.add(span.withEmphasis(false, true));
            } else {
                spans.add(new Span(m.group(6), false, false, false, m.group(7)));
            }
            last = m.end();
        }
        if (last < text.length()) spans.add(Span.plain(text.substring(last)));
        return spans;
    }

    /** Texto sin marcas de formato (para tooltips, búsquedas o lectores de pantalla). */
    public static String plainText(List<Span> spans) {
        StringBuilder sb = new StringBuilder();
        for (Span span : spans) sb.append(span.text());
        return sb.toString();
    }

    private static void flushParagraph(List<Block> blocks, StringBuilder paragraph) {
        if (paragraph.length() == 0) return;
        blocks.add(new Paragraph(parseInline(paragraph.toString())));
        paragraph.setLength(0);
    }

    private static List<List<Span>> flushList(List<Block> blocks, List<List<Span>> items, boolean ordered) {
        if (items != null && !items.isEmpty()) {
            blocks.add(new ListBlock(ordered, List.copyOf(items)));
        }
        return null;
    }

    private static String stripTrailingNewline(StringBuilder sb) {
        int len = sb.length();
        return len > 0 && sb.charAt(len - 1) == '\n' ? sb.substring(0, len - 1) : sb.toString();
    }
}
