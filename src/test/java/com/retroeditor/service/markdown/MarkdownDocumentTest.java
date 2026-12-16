package com.retroeditor.service.markdown;

import com.retroeditor.service.markdown.MarkdownDocument.Block;
import com.retroeditor.service.markdown.MarkdownDocument.CodeBlock;
import com.retroeditor.service.markdown.MarkdownDocument.Heading;
import com.retroeditor.service.markdown.MarkdownDocument.ListBlock;
import com.retroeditor.service.markdown.MarkdownDocument.Paragraph;
import com.retroeditor.service.markdown.MarkdownDocument.Quote;
import com.retroeditor.service.markdown.MarkdownDocument.Rule;
import com.retroeditor.service.markdown.MarkdownDocument.Span;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownDocumentTest {

    @Test
    void parsesHeadingsWithTheirLevel() {
        List<Block> blocks = MarkdownDocument.parse("# Uno\n### Tres\n######## Muchos");

        assertEquals(3, blocks.size());
        assertEquals(1, ((Heading) blocks.get(0)).level());
        assertEquals("Uno", MarkdownDocument.plainText(((Heading) blocks.get(0)).spans()));
        assertEquals(3, ((Heading) blocks.get(1)).level());
        assertEquals(6, ((Heading) blocks.get(2)).level());
    }

    @Test
    void joinsConsecutiveLinesIntoOneParagraph() {
        List<Block> blocks = MarkdownDocument.parse("primera\nsegunda\n\ntercera");

        assertEquals(2, blocks.size());
        assertEquals("primera segunda", MarkdownDocument.plainText(((Paragraph) blocks.get(0)).spans()));
        assertEquals("tercera", MarkdownDocument.plainText(((Paragraph) blocks.get(1)).spans()));
    }

    @Test
    void groupsBulletAndOrderedListsSeparately() {
        List<Block> blocks = MarkdownDocument.parse("- a\n* b\n+ c\n1. uno\n2. dos");

        assertEquals(2, blocks.size());
        ListBlock bullets = (ListBlock) blocks.get(0);
        ListBlock numbers = (ListBlock) blocks.get(1);
        assertEquals(false, bullets.ordered());
        assertEquals(3, bullets.items().size());
        assertEquals(true, numbers.ordered());
        assertEquals("dos", MarkdownDocument.plainText(numbers.items().get(1)));
    }

    @Test
    void keepsCodeBlocksVerbatim() {
        List<Block> blocks = MarkdownDocument.parse("```c\nint x = 1;\n  # no es titulo\n```\ndespues");

        assertEquals(2, blocks.size());
        assertEquals("int x = 1;\n  # no es titulo", ((CodeBlock) blocks.get(0)).code());
        assertInstanceOf(Paragraph.class, blocks.get(1));
    }

    @Test
    void closesAnUnterminatedCodeBlockAtTheEnd() {
        List<Block> blocks = MarkdownDocument.parse("```\nabierto");

        assertEquals("abierto", ((CodeBlock) blocks.get(0)).code());
    }

    @Test
    void parsesQuotesAndRules() {
        List<Block> blocks = MarkdownDocument.parse("> cita\n\n---\n\n* * *");

        assertEquals("cita", MarkdownDocument.plainText(((Quote) blocks.get(0)).spans()));
        assertInstanceOf(Rule.class, blocks.get(1));
        assertInstanceOf(Rule.class, blocks.get(2));
    }

    @Test
    void parsesInlineFormatting() {
        List<Span> spans = MarkdownDocument.parseInline("a `x<y>` **b** *c* _d_ [e](https://e.org) f");

        assertEquals(List.of(
            Span.plain("a "),
            new Span("x<y>", false, false, true, null),
            Span.plain(" "),
            new Span("b", true, false, false, null),
            Span.plain(" "),
            new Span("c", false, true, false, null),
            Span.plain(" "),
            new Span("d", false, true, false, null),
            Span.plain(" "),
            new Span("e", false, false, false, "https://e.org"),
            Span.plain(" f")
        ), spans);
        assertTrue(spans.get(9).isLink());
    }

    @Test
    void boldCanContainCodeAndItalics() {
        List<Span> spans = MarkdownDocument.parseInline("**fija su `UpgradeCode` y _mas_**");

        assertEquals(List.of(
            new Span("fija su ", true, false, false, null),
            new Span("UpgradeCode", true, false, true, null),
            new Span(" y ", true, false, false, null),
            new Span("mas", true, true, false, null)
        ), spans);
    }

    @Test
    void leavesUnderscoresInsideIdentifiersAlone() {
        List<Span> spans = MarkdownDocument.parseInline("usa set_sprite_data y MAX_VALUE");

        assertEquals(List.of(Span.plain("usa set_sprite_data y MAX_VALUE")), spans);
    }

    @Test
    void handlesEmptyAndNullInput() {
        assertEquals(List.of(), MarkdownDocument.parse(null));
        assertEquals(List.of(), MarkdownDocument.parse("\n\n"));
        assertEquals(List.of(), MarkdownDocument.parseInline(""));
    }
}
