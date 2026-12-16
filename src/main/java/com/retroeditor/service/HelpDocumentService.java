package com.retroeditor.service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prepara los manuales HTML que van dentro del JAR para abrirlos en el navegador del sistema.
 *
 * <p>El navegador no puede leer recursos de dentro del JAR, así que cada manual se copia a una
 * carpeta propia ({@code <temp>/samaruc-help/<versión>}) junto con los ficheros que enlaza en
 * relativo y existen en el classpath (p. ej. {@code licenses/*.txt}). Para abrir un ancla se
 * genera una página puente que redirige a {@code manual.html#ancla}: al abrir un {@code file://}
 * Windows descarta el fragmento.</p>
 */
public class HelpDocumentService {

    private static final Pattern RELATIVE_REFERENCE =
        Pattern.compile("(?:href|src)\\s*=\\s*\"([^\"#?:]+)(?:[#?][^\"]*)?\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern SAFE_ANCHOR = Pattern.compile("[A-Za-z0-9_\\-.]+");

    private final Path baseDirectory;
    private final Function<String, InputStream> resourceOpener;

    public HelpDocumentService(String version) {
        this(Path.of(System.getProperty("java.io.tmpdir"), "samaruc-help", sanitize(version)),
            name -> HelpDocumentService.class.getResourceAsStream("/" + name));
    }

    /** Para tests: carpeta de destino y lector de recursos ({@code "manual.html"} → contenido). */
    HelpDocumentService(Path baseDirectory, Function<String, InputStream> resourceOpener) {
        this.baseDirectory = baseDirectory;
        this.resourceOpener = resourceOpener;
    }

    /**
     * Copia el documento y lo que enlaza y devuelve la URI a abrir; vacío si el recurso no existe.
     *
     * @param resourceName recurso en la raíz del classpath, p. ej. {@code "manual.html"}
     * @param anchor       ancla opcional dentro del documento
     */
    public Optional<URI> prepare(String resourceName, String anchor) throws IOException {
        String name = normalize(resourceName);
        if (name == null) return Optional.empty();

        Path document = copyResource(name);
        if (document == null) return Optional.empty();

        String html = Files.readString(document, StandardCharsets.UTF_8);
        for (String reference : relativeReferences(html)) {
            String linked = resolveSibling(name, reference);
            if (linked != null) copyResource(linked);
        }

        if (anchor == null || anchor.isBlank()) {
            return Optional.of(document.toUri());
        }
        if (!SAFE_ANCHOR.matcher(anchor).matches()) {
            throw new IllegalArgumentException("Ancla no valida: " + anchor);
        }
        Path bridge = baseDirectory.resolve(stripExtension(document.getFileName().toString()) + "-" + anchor + ".html");
        String target = document.getFileName().toString() + "#" + anchor;
        Files.writeString(bridge,
            "<!doctype html><html><head><meta charset=\"utf-8\">"
                + "<meta http-equiv=\"refresh\" content=\"0; url=" + target + "\">"
                + "<script>location.replace('" + target + "');</script>"
                + "</head><body><a href=\"" + target + "\">" + target + "</a></body></html>",
            StandardCharsets.UTF_8);
        return Optional.of(bridge.toUri());
    }

    static Set<String> relativeReferences(String html) {
        Set<String> references = new LinkedHashSet<>();
        Matcher m = RELATIVE_REFERENCE.matcher(html != null ? html : "");
        while (m.find()) {
            String ref = m.group(1).trim();
            if (!ref.isEmpty() && !ref.startsWith("/") && !ref.startsWith("//")) references.add(ref);
        }
        return references;
    }

    private Path copyResource(String name) throws IOException {
        try (InputStream in = resourceOpener.apply(name)) {
            if (in == null) return null;
            Path target = baseDirectory.resolve(name).normalize();
            if (!target.startsWith(baseDirectory)) return null;
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        }
    }

    /** Ruta del recurso enlazado relativa a la raíz del classpath, o null si se sale de ella. */
    private static String resolveSibling(String documentName, String reference) {
        int slash = documentName.lastIndexOf('/');
        String folder = slash >= 0 ? documentName.substring(0, slash + 1) : "";
        return normalize(folder + reference);
    }

    private static String normalize(String resourceName) {
        if (resourceName == null) return null;
        String name = resourceName.replace('\\', '/');
        while (name.startsWith("/")) name = name.substring(1);
        if (name.isEmpty()) return null;
        Path normalized = Path.of(name).normalize();
        String result = normalized.toString().replace('\\', '/');
        return result.isEmpty() || result.startsWith("..") ? null : result;
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static String sanitize(String version) {
        String v = version == null || version.isBlank() ? "dev" : version;
        return v.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
