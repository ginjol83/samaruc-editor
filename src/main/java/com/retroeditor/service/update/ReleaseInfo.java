package com.retroeditor.service.update;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Release publicada en el repositorio de distribución.
 *
 * @param notes       cuerpo de la release (las notas de {@code CHANGELOG.md}); vacío si no hay
 * @param publishedAt fecha de publicación, si la API la da
 * @param htmlUrl     página de la release, para "Ver en la web"
 */
public record ReleaseInfo(Version version,
                          String tag,
                          String name,
                          String notes,
                          Optional<Instant> publishedAt,
                          URI htmlUrl,
                          List<ReleaseAsset> assets) {

    public ReleaseInfo {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(tag, "tag");
        name = name == null || name.isBlank() ? tag : name;
        notes = notes == null ? "" : notes;
        Objects.requireNonNull(publishedAt, "publishedAt");
        Objects.requireNonNull(htmlUrl, "htmlUrl");
        assets = List.copyOf(assets);
    }

    /** El instalador MSI de Windows, que es el que usa la actualización automática. */
    public Optional<ReleaseAsset> windowsInstaller() {
        return assets.stream().filter(asset -> asset.hasExtension(".msi")).findFirst();
    }
}
