package com.retroeditor.service.update;

import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Versión {@code X.Y.Z} de Samaruc. Acepta el tag de GitHub ({@code v1.3.8}) y la versión
 * de {@code app.properties} ({@code 1.3.8}); cualquier otra forma ({@code dev},
 * {@code 1.3}, {@code 1.3.8-beta}) no es una versión publicable.
 */
public record Version(int major, int minor, int patch) implements Comparable<Version> {

    private static final Pattern FORMAT = Pattern.compile("v?(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})");
    private static final Comparator<Version> ORDER = Comparator
        .comparingInt(Version::major)
        .thenComparingInt(Version::minor)
        .thenComparingInt(Version::patch);

    public Version {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("Versión negativa: " + major + "." + minor + "." + patch);
        }
    }

    public static Optional<Version> parse(String text) {
        if (text == null) return Optional.empty();
        Matcher matcher = FORMAT.matcher(text.trim());
        if (!matcher.matches()) return Optional.empty();
        return Optional.of(new Version(
            Integer.parseInt(matcher.group(1)),
            Integer.parseInt(matcher.group(2)),
            Integer.parseInt(matcher.group(3))));
    }

    public boolean isNewerThan(Version other) {
        return compareTo(other) > 0;
    }

    @Override
    public int compareTo(Version other) {
        return ORDER.compare(this, other);
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
