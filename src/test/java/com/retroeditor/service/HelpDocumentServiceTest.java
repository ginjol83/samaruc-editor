package com.retroeditor.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelpDocumentServiceTest {

    private static HelpDocumentService serviceWith(Path dir, Map<String, String> resources) {
        return new HelpDocumentService(dir, name -> {
            String content = resources.get(name);
            return content == null ? null : (InputStream) new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
        });
    }

    @Test
    void copiesTheDocumentAndTheRelativeFilesItLinks(@TempDir Path dir) throws IOException {
        HelpDocumentService service = serviceWith(dir, Map.of(
            "third-party-licenses.html",
            "<a href=\"licenses/MIT.txt\">MIT</a> <a href=\"https://x.org\">web</a>"
                + " <img src=\"../fuera.png\"> <a href=\"#arriba\">arriba</a> <a href=\"falta.txt\">x</a>",
            "licenses/MIT.txt", "texto MIT"
        ));

        Optional<URI> uri = service.prepare("/third-party-licenses.html", null);

        assertEquals(dir.resolve("third-party-licenses.html").toUri(), uri.orElseThrow());
        assertEquals("texto MIT", Files.readString(dir.resolve("licenses/MIT.txt")));
        assertFalse(Files.exists(dir.resolveSibling("fuera.png")));
        assertFalse(Files.exists(dir.resolve("falta.txt")));
    }

    @Test
    void anchorsGoThroughARedirectPage(@TempDir Path dir) throws IOException {
        HelpDocumentService service = serviceWith(dir, Map.of("manual.html", "<h1 id=\"atajos-teclado\">Atajos</h1>"));

        URI uri = service.prepare("manual.html", "atajos-teclado").orElseThrow();

        Path bridge = Path.of(uri);
        assertEquals("manual-atajos-teclado.html", bridge.getFileName().toString());
        String html = Files.readString(bridge);
        assertTrue(html.contains("url=manual.html#atajos-teclado"), html);
        assertTrue(Files.exists(dir.resolve("manual.html")));
    }

    @Test
    void rejectsAnchorsThatCouldInjectMarkup(@TempDir Path dir) {
        HelpDocumentService service = serviceWith(dir, Map.of("manual.html", "<p>x</p>"));

        assertThrows(IllegalArgumentException.class, () -> service.prepare("manual.html", "a\"><script>"));
    }

    @Test
    void missingResourcesGiveAnEmptyResult(@TempDir Path dir) throws IOException {
        HelpDocumentService service = serviceWith(dir, Map.of());

        assertTrue(service.prepare("no-existe.html", null).isEmpty());
        assertTrue(service.prepare("../escape.html", null).isEmpty());
        assertTrue(service.prepare("", null).isEmpty());
    }

    @Test
    void findsOnlyRelativeReferences() {
        Set<String> refs = HelpDocumentService.relativeReferences(
            "<a href=\"a.txt\"></a><a href=\"b/c.txt#x\"></a><a href=\"https://w\"></a>"
                + "<a href=\"/abs.txt\"></a><a href=\"mailto:x@y\"></a><img src=\"img/i.png\">");

        assertEquals(Set.of("a.txt", "b/c.txt", "img/i.png"), refs);
    }

    @Test
    void theBundledManualsExistOnTheClasspath(@TempDir Path dir) throws IOException {
        HelpDocumentService service = new HelpDocumentService(dir,
            name -> HelpDocumentService.class.getResourceAsStream("/" + name));

        for (String manual : new String[] {"manual.html", "manual-basic.html", "manual-plugins.html", "third-party-licenses.html"}) {
            assertTrue(service.prepare(manual, null).isPresent(), manual);
        }
        assertTrue(Files.exists(dir.resolve("licenses/Apache-2.0.txt")));
    }
}
