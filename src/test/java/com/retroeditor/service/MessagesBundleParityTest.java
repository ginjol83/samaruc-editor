package com.retroeditor.service;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


/**
 * Comprueba que los bundles de i18n esten sincronizados entre si. Una clave que
 * solo existe en el bundle base (o que se olvida en una traduccion) no da error de
 * compilacion ni de arranque: la interfaz cae al bundle base o al texto de reserva
 * y el fallo solo se ve en pantalla. Por eso se compara el conjunto de claves.
 */
class MessagesBundleParityTest {

    private static final String BASE_RESOURCE = "i18n/MessagesBundle.properties";
    private static final String[] EXPECTED_LOCALES = { "es", "en", "de", "fr", "it" };

    private static final List<String> resourceNames = new ArrayList<>();
    private static final Properties base = new Properties();

    @BeforeAll
    static void loadBundles() throws Exception {
        resourceNames.addAll(listResourceNames());
        base.putAll(readBundle(BASE_RESOURCE));
    }

    @Test
    void everyExpectedLocaleBundleIsPresent() {
        for (String locale : EXPECTED_LOCALES) {
            String resource = "i18n/MessagesBundle_" + locale + ".properties";
            Assertions.assertTrue(resourceNames.contains(resource),
                "falta el bundle " + resource + "; los que hay son " + resourceNames);
        }
    }

    @Test
    void noStrayFilesInTheI18nFolder() {
        List<String> strays = new ArrayList<>();
        for (String name : resourceNames) {
            if (!name.equals(BASE_RESOURCE) && !name.startsWith("i18n/MessagesBundle_")) {
                strays.add(name);
            }
        }
        for (String locale : EXPECTED_LOCALES) {
            String resource = "i18n/MessagesBundle_" + locale + ".properties";
            if (!resourceNames.contains(resource)) {
                strays.add("falta " + resource);
            }
        }
        Assertions.assertEquals(List.of(), strays,
            "la carpeta i18n solo admite MessagesBundle.properties y un fichero por idioma; "
                + "hay archivos o idiomas inesperados");
    }

    @Test
    void everyLocaleDefinesAllTheKeysOfTheBaseBundle() throws IOException {
        for (String locale : EXPECTED_LOCALES) {
            String resource = "i18n/MessagesBundle_" + locale + ".properties";
            Assertions.assertTrue(resourceNames.contains(resource), "falta el bundle " + resource);
            Set<String> missing = new TreeSet<>(base.stringPropertyNames());
            missing.removeAll(readBundle(resource).stringPropertyNames());
            Assertions.assertEquals(Set.of(), missing,
                "claves del bundle base ausentes en " + resource);
        }
    }

    @Test
    void noLocaleDefinesKeysThatTheBaseBundleLacks() throws IOException {
        for (String locale : EXPECTED_LOCALES) {
            String resource = "i18n/MessagesBundle_" + locale + ".properties";
            if (!resourceNames.contains(resource)) continue;
            Set<String> extra = new TreeSet<>(readBundle(resource).stringPropertyNames());
            extra.removeAll(base.stringPropertyNames());
            Assertions.assertEquals(Set.of(), extra,
                resource + " define claves que el bundle base no tiene; la clave deberia existir tambien en MessagesBundle.properties");
        }
    }

    /**
     * Claves que el código pide con {@code msg}/{@code msgFmt} y que el bundle base no tiene:
     * la interfaz mostraría el texto de reserva en español en todos los idiomas. Las claves que
     * terminan en punto son prefijos que se completan en tiempo de ejecución.
     */
    @Test
    void everyKeyUsedInTheCodeExistsInTheBaseBundle() throws IOException {
        // palette.hint es opcional a propósito: msg("palette.hint", null) oculta la pista si falta.
        Set<String> optional = Set.of("palette.hint");
        Pattern keyUse = Pattern.compile("\\b(?:msg|msgFmt|tr|trFmt|t|LocalizedIOException|RateLimitException)\\(\\s*(?:\\w+,\\s*)?\"([A-Za-z0-9_.\\-]+)\"");
        Set<String> missing = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path source : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher matcher = keyUse.matcher(Files.readString(source, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String key = matcher.group(1);
                    if (!key.endsWith(".") && !optional.contains(key) && !base.containsKey(key)) {
                        missing.add(key + " (" + source.getFileName() + ")");
                    }
                }
            }
        }
        Assertions.assertEquals(Set.of(), missing, "claves usadas en el código que no existen en " + BASE_RESOURCE);
    }

    /**
     * Los textos que el código pasa por {@code msgFmt} usan MessageFormat, donde un apóstrofo
     * suelto abre una cita: en "l'exécution de {0}" el {0} no se sustituye y en "n'a" el
     * apóstrofo desaparece. En esas claves el apóstrofo se escribe ''. Las claves que solo
     * usan {@code msg} (con {@code replace("{0}", ...)}) llevan el apóstrofo simple.
     */
    @Test
    void messageFormatTextsEscapeTheirApostrophes() throws IOException {
        Set<String> formatKeys = new TreeSet<>(keysUsedWith("msgFmt"));
        formatKeys.addAll(keysUsedWith("trFmt"));
        // LocalizedIOException pasa siempre su texto por MessageFormat, tenga o no parámetros.
        formatKeys.addAll(keysUsedWith("LocalizedIOException"));
        formatKeys.addAll(keysUsedWith("RateLimitException"));
        // Editor de tiles: fmt(msg(bundle, "clave", ...), args) también pasa por MessageFormat.
        formatKeys.addAll(keysUsedWith("fmt\\(msg"));
        formatKeys.addAll(keysUsedWith("fmt\\(t"));
        Assertions.assertFalse(formatKeys.isEmpty(), "no se encontraron usos de msgFmt");
        Pattern loneApostrophe = Pattern.compile("(?<!')'(?!')");
        Pattern placeholder = Pattern.compile("\\{\\d+\\}");
        for (String resource : resourceNames) {
            Properties properties = readBundle(resource);
            List<String> broken = new ArrayList<>();
            for (String key : new TreeSet<>(formatKeys)) {
                String value = properties.getProperty(key);
                if (value == null) continue;
                if (loneApostrophe.matcher(value).find()) {
                    broken.add(key + " (apóstrofo sin duplicar)");
                    continue;
                }
                try {
                    if (placeholder.matcher(MessageFormat.format(value, "A", "B", "C", "D", "E")).find()) {
                        broken.add(key + " (parámetro sin sustituir)");
                    }
                } catch (IllegalArgumentException ex) {
                    broken.add(key + " (" + ex.getMessage() + ")");
                }
            }
            Assertions.assertEquals(List.of(), broken, "textos de msgFmt que MessageFormat estropea en " + resource);
        }
    }

    /** Claves literales que el código fuente pasa a {@code method("clave", ...)}. */
    private static Set<String> keysUsedWith(String method) throws IOException {
        // Primer argumento opcional: la causa (new LocalizedIOException(e, "clave", ...)) o el bundle
        // (msg(bundle, "clave", ...)).
        Pattern use = Pattern.compile("\\b" + method + "\\(\\s*(?:\\w+,\\s*)?\"([A-Za-z0-9_.\\-]+)\"");
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path source : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher matcher = use.matcher(Files.readString(source, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    keys.add(matcher.group(1));
                }
            }
        }
        return keys;
    }

    @Test
    void noBundleHasBlankValues() throws IOException {
        for (String resource : resourceNames) {
            Properties properties = readBundle(resource);
            List<String> blanks = new ArrayList<>();
            for (String key : new TreeSet<>(properties.stringPropertyNames())) {
                if (properties.getProperty(key).isBlank()) {
                    blanks.add(key);
                }
            }
            Assertions.assertEquals(List.of(), blanks, "valores vacios en " + resource);
        }
    }

    /** U+FFFD es lo que queda de un acento guardado con otra codificación: el original ya no se puede recuperar. */
    @Test
    void noBundleContainsReplacementCharacters() throws IOException {
        for (String resource : resourceNames) {
            String raw = Files.readString(i18nDir().resolve(resource.substring(resource.indexOf('/') + 1)),
                StandardCharsets.UTF_8);
            Properties properties = readBundle(resource);
            List<String> broken = new ArrayList<>();
            for (String key : new TreeSet<>(properties.stringPropertyNames())) {
                if (properties.getProperty(key).indexOf('\uFFFD') >= 0) {
                    broken.add(key);
                }
            }
            Assertions.assertEquals(List.of(), broken, "caracteres U+FFFD en " + resource);
            Assertions.assertEquals(-1, raw.indexOf('\uFFFD'), "caracteres U+FFFD (p. ej. en comentarios) en " + resource);
        }
    }

    @Test
    void languageServiceResolvesEveryKeyInEveryDeclaredLocale() {
        LanguageService languageService = new LanguageService();
        for (String locale : EXPECTED_LOCALES) {
            languageService.setLanguage(locale);
            Assertions.assertEquals(locale, languageService.getCurrentLanguageCode(),
                "LanguageService no reconoce el locale " + locale);
            List<String> unresolved = new ArrayList<>();
            for (String key : base.stringPropertyNames()) {
                String value = languageService.getBundleForCode(locale).getString(key);
                if (value == null || value.isBlank() || key.equals(value)) {
                    unresolved.add(key);
                }
            }
            Assertions.assertEquals(List.of(), unresolved,
                "LanguageService no resuelve estas claves para el locale " + locale);
        }
    }

    private static Properties readBundle(String resource) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(i18nDir().resolve(Path.of(resource.substring(resource.indexOf('/') + 1))), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    private static List<String> listResourceNames() throws Exception {
        Path dir = i18nDir();
        try (Stream<Path> entries = Files.list(dir)) {
            return entries
                .filter(Files::isRegularFile)
                .map(p -> "i18n/" + p.getFileName())
                .sorted()
                .toList();
        }
    }

    /**
     * Los bundles se leen del arbol de fuentes, no del classpath: target/classes
     * conserva copias de recursos borrados y haria fallar el test hasta el
     * siguiente mvn clean.
     */
    private static Path i18nDir() {
        Path dir = Path.of("src", "main", "resources", "i18n");
        Assertions.assertTrue(Files.isDirectory(dir), "no se encuentra la carpeta de fuentes " + dir.toAbsolutePath());
        return dir;
    }
}
