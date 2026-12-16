package com.retroeditor.css;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javafx.css.CssParser;
import javafx.css.Rule;
import javafx.css.Selector;
import javafx.css.Stylesheet;

/**
 * Los temas claro y oscuro importan theme-base.css y definen en .root todas las variables
 * -sam-* que usa la base: si falta una, JavaFX deja ese color sin resolver en ese tema.
 */
class AppThemeStylesheetsTest {

    private static final Pattern TOKEN_USE = Pattern.compile(":\\s*(-sam-[\\w-]+)\\s*;");
    private static final Pattern TOKEN_DEF = Pattern.compile("^\\s*(-sam-[\\w-]+)\\s*:", Pattern.MULTILINE);

    private static String read(String path) throws IOException {
        try (InputStream in = AppThemeStylesheetsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Set<String> matches(Pattern pattern, String text) {
        Set<String> found = new LinkedHashSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) found.add(m.group(1));
        return found;
    }

    @ParameterizedTest
    @ValueSource(strings = {"/css/app.css", "/css/app-dark.css"})
    void themeParsesAndImportsTheBase(String path) throws IOException {
        URL url = getClass().getResource(path);
        CssParser.errorsProperty().clear();
        Stylesheet stylesheet = new CssParser().parse(url);
        assertEquals(List.of(), List.copyOf(CssParser.errorsProperty()), "errores de CSS en " + path);

        Set<String> selectors = stylesheet.getRules().stream()
            .flatMap((Rule rule) -> rule.getSelectors().stream())
            .map(Selector::toString)
            .collect(Collectors.toSet());
        // .footer-box solo está en la base: si aparece, el @import funciona.
        assertTrue(selectors.stream().anyMatch(s -> s.contains("footer-box")), () -> path + " no importa la base");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/css/app.css", "/css/app-dark.css"})
    void themeDefinesEveryVariableTheBaseUses(String path) throws IOException {
        Set<String> used = matches(TOKEN_USE, read("/css/theme-base.css"));
        Set<String> defined = matches(TOKEN_DEF, read(path));
        used.removeAll(defined);
        assertEquals(Set.of(), used, path + " no define estas variables");
    }
}
