package com.retroeditor.service.update;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

/**
 * Descarga el instalador de una release y comprueba su SHA-256 antes de darlo por bueno.
 * <p>
 * Se escribe en {@code <nombre>.part} y solo se renombra al nombre final si el tamaño y la
 * huella coinciden; ante cualquier fallo o cancelación el parcial se borra. Un asset sin
 * huella publicada no se descarga: sin ella no hay forma de saber que el fichero es el bueno.
 */
public class UpdateDownloadService {

    /** Progreso de la descarga; {@code total} es -1 si no se conoce. */
    @FunctionalInterface
    public interface ProgressListener {
        void onProgress(long downloaded, long total);
    }

    public sealed interface DownloadResult
        permits DownloadResult.Downloaded, DownloadResult.Cancelled, DownloadResult.Failed {

        /** Fichero completo y verificado. */
        record Downloaded(Path file) implements DownloadResult {
            public Downloaded {
                Objects.requireNonNull(file, "file");
            }
        }

        record Cancelled() implements DownloadResult {
        }

        record Failed(Reason reason, String detail) implements DownloadResult {
            public Failed {
                Objects.requireNonNull(reason, "reason");
                detail = detail == null ? "" : detail;
            }
        }
    }

    public enum Reason {
        /** La release no publica el SHA-256 del fichero. */
        NO_CHECKSUM,
        /** El nombre del asset no es un nombre de fichero simple. */
        INVALID_ASSET,
        /** No hay sitio en disco para el fichero. */
        NO_SPACE,
        NETWORK,
        HTTP_ERROR,
        /** Ha llegado un número de bytes distinto del anunciado. */
        SIZE_MISMATCH,
        /** El fichero descargado no es el publicado. */
        CHECKSUM_MISMATCH,
        /** Error al escribir en disco. */
        IO
    }

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(30);
    private static final Pattern SAFE_FILE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,200}");
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final long PROGRESS_STEP = 1024 * 1024;
    /** Margen sobre el tamaño del fichero al comprobar el espacio libre. */
    private static final long SPACE_MARGIN = 16L * 1024 * 1024;
    private static final String PART_SUFFIX = ".part";

    private final HttpClient httpClient;
    private final String userAgent;

    public UpdateDownloadService(String appVersion) {
        this(HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build(),
            appVersion);
    }

    UpdateDownloadService(HttpClient httpClient, String appVersion) {
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
        this.userAgent = "Samaruc/" + (appVersion == null || appVersion.isBlank() ? "unknown" : appVersion.strip());
    }

    /** Carpeta temporal del usuario donde se guardan los instaladores descargados. */
    public static Path defaultDownloadDir() {
        return Path.of(System.getProperty("java.io.tmpdir"), "samaruc-updates");
    }

    /**
     * Descarga {@code asset} en {@code targetDir}. Bloquea: llamar fuera del hilo de JavaFX.
     *
     * @param cancelled se consulta en cada bloque; si devuelve {@code true} se para y se borra el parcial
     */
    public DownloadResult download(ReleaseAsset asset, Path targetDir,
                                   ProgressListener progress, BooleanSupplier cancelled) {
        Objects.requireNonNull(asset, "asset");
        Objects.requireNonNull(targetDir, "targetDir");
        ProgressListener listener = progress == null ? (done, total) -> { } : progress;
        BooleanSupplier isCancelled = cancelled == null ? () -> false : cancelled;

        if (asset.sha256().isEmpty()) {
            return new DownloadResult.Failed(Reason.NO_CHECKSUM, asset.name());
        }
        if (!SAFE_FILE_NAME.matcher(asset.name()).matches() || asset.name().contains("..")) {
            return new DownloadResult.Failed(Reason.INVALID_ASSET, asset.name());
        }
        String expectedSha256 = asset.sha256().get();
        Path target = targetDir.resolve(asset.name());
        Path partial = targetDir.resolve(asset.name() + PART_SUFFIX);

        try {
            Files.createDirectories(targetDir);
            if (Files.isRegularFile(target)) {
                // Ya descargado en un intento anterior: se reutiliza solo si sigue siendo el bueno.
                if (expectedSha256.equals(sha256Of(target))) {
                    listener.onProgress(Files.size(target), Files.size(target));
                    return new DownloadResult.Downloaded(target);
                }
                Files.delete(target);
            }
            Files.deleteIfExists(partial);
            if (asset.size() > 0 && Files.getFileStore(targetDir).getUsableSpace() < asset.size() + SPACE_MARGIN) {
                return new DownloadResult.Failed(Reason.NO_SPACE, targetDir.toString());
            }
        } catch (IOException ex) {
            return new DownloadResult.Failed(Reason.IO, ex.getMessage());
        }

        DownloadResult result = transfer(asset.downloadUrl(), asset.size(), partial, expectedSha256,
            listener, isCancelled);
        if (!(result instanceof DownloadResult.Downloaded)) {
            deleteQuietly(partial);
            return result;
        }
        try {
            moveIntoPlace(partial, target);
            return new DownloadResult.Downloaded(target);
        } catch (IOException ex) {
            deleteQuietly(partial);
            return new DownloadResult.Failed(Reason.IO, ex.getMessage());
        }
    }

    private DownloadResult transfer(URI uri, long expectedSize, Path partial, String expectedSha256,
                                    ProgressListener listener, BooleanSupplier isCancelled) {
        HttpRequest request = HttpRequest.newBuilder(uri)
            .timeout(RESPONSE_TIMEOUT)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", userAgent)
            .GET()
            .build();

        HttpResponse<InputStream> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException ex) {
            return new DownloadResult.Failed(Reason.NETWORK, ex.getMessage());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new DownloadResult.Cancelled();
        }

        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                return new DownloadResult.Failed(Reason.HTTP_ERROR, "HTTP " + response.statusCode());
            }
            long total = expectedSize > 0
                ? expectedSize
                : response.headers().firstValueAsLong("Content-Length").orElse(-1L);

            MessageDigest digest = newSha256();
            long downloaded = 0;
            long nextReport = 0;
            byte[] buffer = new byte[BUFFER_SIZE];
            try (OutputStream out = Files.newOutputStream(partial)) {
                while (true) {
                    if (isCancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) {
                        return new DownloadResult.Cancelled();
                    }
                    int read;
                    try {
                        read = body.read(buffer);
                    } catch (IOException ex) {
                        return new DownloadResult.Failed(Reason.NETWORK, ex.getMessage());
                    }
                    if (read < 0) {
                        break;
                    }
                    out.write(buffer, 0, read);
                    digest.update(buffer, 0, read);
                    downloaded += read;
                    if (expectedSize > 0 && downloaded > expectedSize) {
                        return new DownloadResult.Failed(Reason.SIZE_MISMATCH,
                            "más de " + expectedSize + " bytes");
                    }
                    if (downloaded >= nextReport) {
                        listener.onProgress(downloaded, total);
                        nextReport = downloaded + PROGRESS_STEP;
                    }
                }
            }
            listener.onProgress(downloaded, total);

            if (expectedSize > 0 && downloaded != expectedSize) {
                return new DownloadResult.Failed(Reason.SIZE_MISMATCH,
                    downloaded + " de " + expectedSize + " bytes");
            }
            String actualSha256 = HexFormat.of().formatHex(digest.digest());
            if (!expectedSha256.equals(actualSha256)) {
                return new DownloadResult.Failed(Reason.CHECKSUM_MISMATCH, actualSha256);
            }
            return new DownloadResult.Downloaded(partial);
        } catch (IOException ex) {
            return new DownloadResult.Failed(Reason.IO, ex.getMessage());
        }
    }

    static String sha256Of(Path file) throws IOException {
        MessageDigest digest = newSha256();
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream in = Files.newInputStream(file)) {
            int read;
            while ((read = in.read(buffer)) >= 0) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest newSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }

    private static void moveIntoPlace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // Un parcial que no se puede borrar se sobrescribe en el siguiente intento.
        }
    }
}
