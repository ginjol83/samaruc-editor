package com.retroeditor.service.update;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Fichero adjunto a una release ({@code .msi}, {@code .exe}, {@code .jar}).
 *
 * @param sha256 huella SHA-256 en hexadecimal (minúsculas) que publica GitHub en el campo
 *               {@code digest}; vacía si la API no la da, y entonces no se instala nada
 *               automáticamente.
 */
public record ReleaseAsset(String name, long size, URI downloadUrl, Optional<String> sha256) {

    public ReleaseAsset {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(downloadUrl, "downloadUrl");
        sha256 = Objects.requireNonNull(sha256, "sha256").map(hex -> hex.toLowerCase(Locale.ROOT));
    }

    public boolean hasExtension(String extension) {
        return name.toLowerCase(Locale.ROOT).endsWith(extension.toLowerCase(Locale.ROOT));
    }
}
