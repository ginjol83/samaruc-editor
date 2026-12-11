package com.retroeditor.service.build;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee imágenes de disco del Amstrad CPC (DSK / EDSK) para deducir el comando de
 * arranque que Caprice32 debe teclear ({@code --autocmd}), y normaliza los nombres
 * de salida de z88dk para CPC.
 *
 * <p>Lógica pura, sin dependencias de JavaFX: solo lee el fichero indicado.</p>
 */
public final class CpcDiskImageService {

    /** Nombres de programa que se prefieren como cargador cuando el disco no tiene uno obvio. */
    static final List<String> AUTORUN_PRIORITY = List.of(
        "DISC", "DISK", "MENU", "START", "RUN", "RUNME", "LOADER", "BOOT", "GAME"
    );

    /** z88dk recorta el nombre de salida para CPC a 4 caracteres alfanuméricos. */
    static final int OUTPUT_NAME_LIMIT = 4;

    private static final Pattern Z88DK_EXECUTABLE_PATTERN =
        Pattern.compile("\\b([A-Z0-9_]{1,8})\\.(B0|BAS|BIN|COM)\\b");

    /** Entrada del catálogo AMSDOS/CP/M de la pista 0. */
    public record DirectoryEntry(String baseName, String extension) {
        public DirectoryEntry {
            extension = extension != null ? extension : "";
        }

        /** Programas que AMSDOS puede arrancar con {@code RUN"}. */
        public boolean isRunnable() {
            return extension.isBlank() || "BAS".equals(extension) || "BIN".equals(extension);
        }
    }

    /**
     * Comando de arranque para Caprice32 a partir de un medio. Solo aplica a discos
     * ({@code .dsk} / {@code .edsk}); se devuelve sin salto de línea final porque cap32 lo
     * teclea en la BASIC del CPC. Vacío si no aplica, si no se puede leer o si lo único
     * deducible es {@code CAT}.
     */
    public Optional<String> resolveCap32AutoCommand(File medium) {
        if (medium == null) return Optional.empty();
        String ext = extensionOf(medium.getName());
        if (!"dsk".equals(ext) && !"edsk".equals(ext)) return Optional.empty();

        try {
            byte[] data = Files.readAllBytes(medium.toPath());
            String command = resolveDiskAutoCommand(medium.getName(), data);
            String cleaned = command.replace("\r", "").replace("\n", "").trim();
            return cleaned.isEmpty() || "CAT".equalsIgnoreCase(cleaned) ? Optional.empty() : Optional.of(cleaned);
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    /**
     * Comando de arranque (con salto de línea final) deducido del contenido del disco.
     * Nunca devuelve {@code null}: si no hay nada mejor, {@code "CAT\n"}.
     */
    public String resolveDiskAutoCommand(String diskFileName, byte[] data) {
        List<DirectoryEntry> entries = readDirectory(data);
        if (entries.isEmpty()) {
            String fallback = extractLoaderCommand(diskFileName, data);
            return fallback != null ? fallback : "CAT\n";
        }

        boolean hasBasicLoader = entries.stream().anyMatch(e -> "BAS".equals(e.extension()) || "BIN".equals(e.extension()));
        boolean looksLikeCpmDisk = !hasBasicLoader && entries.stream().anyMatch(e -> "COM".equals(e.extension()));
        if (looksLikeCpmDisk) {
            return "|CPM\n";
        }

        String diskStem = diskFileName != null ? normalizeName(stripExtension(diskFileName)) : "";

        for (DirectoryEntry entry : entries) {
            if (!entry.isRunnable()) continue;
            String normalizedName = normalizeName(entry.baseName());
            if (!diskStem.isBlank() && (diskStem.contains(normalizedName) || normalizedName.contains(diskStem))) {
                return runCommand(entry.baseName());
            }
        }

        for (String preferred : AUTORUN_PRIORITY) {
            for (DirectoryEntry entry : entries) {
                if (entry.isRunnable() && preferred.equals(entry.baseName())) {
                    return runCommand(entry.baseName());
                }
            }
        }

        for (DirectoryEntry entry : entries) {
            if ("BAS".equals(entry.extension())) {
                return runCommand(entry.baseName());
            }
        }

        for (DirectoryEntry entry : entries) {
            if ("BIN".equals(entry.extension())) {
                return runCommand(entry.baseName());
            }
        }

        String fallback = extractLoaderCommand(diskFileName, data);
        return fallback != null ? fallback : "CAT\n";
    }

    /**
     * Lee el catálogo de la pista 0 / cara 0. Devuelve una lista vacía si la imagen no es
     * un DSK/EDSK reconocible o está truncada.
     */
    public List<DirectoryEntry> readDirectory(byte[] data) {
        if (data == null || data.length < 0x200) {
            return List.of();
        }

        boolean extended = startsWith(data, 0, "EXTENDED CPC DSK File") || startsWith(data, 0, "EXTENDED");
        if (!extended && !startsWith(data, 0, "MV - CPC")) {
            return List.of();
        }

        int trackCount = Byte.toUnsignedInt(data[0x30]);
        if (trackCount <= 0) {
            return List.of();
        }

        // Pista 0 / cara 0: empieza justo tras la cabecera del disco.
        int offset = 0x100;
        int trackSize = readTrackSize(data, extended, 0);
        if (trackSize <= 0 || offset + Math.min(trackSize, 0x100) > data.length) {
            return List.of();
        }

        int trackHeaderOffset = offset;
        if (!startsWith(data, trackHeaderOffset, "Track-Info")) {
            return List.of();
        }

        int sectorCount = Byte.toUnsignedInt(data[trackHeaderOffset + 0x15]);
        int sectorInfoOffset = trackHeaderOffset + 0x18;
        int sectorDataOffset = trackHeaderOffset + 0x100;
        List<byte[]> directorySectors = new ArrayList<>();

        for (int i = 0; i < sectorCount; i++) {
            int infoOffset = sectorInfoOffset + (i * 8);
            if (infoOffset + 8 > data.length) break;

            int sectorId = Byte.toUnsignedInt(data[infoOffset + 2]);
            int sectorSizeCode = Byte.toUnsignedInt(data[infoOffset + 3]);
            int actualSize = extended
                ? (Byte.toUnsignedInt(data[infoOffset + 6]) | (Byte.toUnsignedInt(data[infoOffset + 7]) << 8))
                : (128 << sectorSizeCode);
            if (actualSize <= 0) {
                actualSize = 128 << sectorSizeCode;
            }

            if (actualSize <= 0 || sectorDataOffset + actualSize > data.length) {
                break;
            }

            boolean isDirectorySector = sectorId >= 0xC1 && sectorId <= 0xC4;
            if (isDirectorySector || directorySectors.size() < 4) {
                directorySectors.add(Arrays.copyOfRange(data, sectorDataOffset, sectorDataOffset + actualSize));
            }

            sectorDataOffset += actualSize;
        }

        List<DirectoryEntry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (byte[] sector : directorySectors) {
            for (int offsetInSector = 0; offsetInSector + 32 <= sector.length; offsetInSector += 32) {
                int user = Byte.toUnsignedInt(sector[offsetInSector]);
                if (user == 0xE5 || user > 0x1F) {
                    continue;
                }

                String baseName = decodeDirectoryName(sector, offsetInSector + 1, 8);
                String extension = decodeDirectoryName(sector, offsetInSector + 9, 3);
                if (baseName.isBlank()) {
                    continue;
                }

                if (seen.add(baseName + "." + extension)) {
                    entries.add(new DirectoryEntry(baseName, extension));
                }
            }
        }

        return entries;
    }

    /**
     * Nombre base que se pasa a z88dk con {@code -o} para CPC: alfanumérico, en mayúsculas
     * y recortado a {@value #OUTPUT_NAME_LIMIT} caracteres; {@code "CPC"} si no hay nombre.
     */
    public String resolveOutputBaseName(String sourceFileName) {
        if (sourceFileName == null || sourceFileName.isBlank()) {
            return "CPC";
        }
        return normalizeName(stripExtension(sourceFileName));
    }

    static String normalizeName(String value) {
        if (value == null) return "";
        String normalized = value.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        return normalized.length() > OUTPUT_NAME_LIMIT ? normalized.substring(0, OUTPUT_NAME_LIMIT) : normalized;
    }

    private static String runCommand(String baseName) {
        return "RUN\"" + baseName + "\n";
    }

    private String extractLoaderCommand(String diskFileName, byte[] data) {
        String fromImage = extractLoaderFromImage(data);
        if (fromImage != null) {
            return fromImage;
        }

        String sourceName = diskFileName != null ? normalizeName(stripExtension(diskFileName)) : "";
        return sourceName.isBlank() ? null : runCommand(sourceName);
    }

    /** Busca en el binario un nombre de ejecutable con el formato que genera z88dk. */
    private String extractLoaderFromImage(byte[] data) {
        if (data == null || data.length == 0) {
            return null;
        }

        Matcher matcher = Z88DK_EXECUTABLE_PATTERN.matcher(new String(data, StandardCharsets.ISO_8859_1));
        if (!matcher.find()) {
            return null;
        }
        if ("B0".equals(matcher.group(2))) {
            return runCommand(matcher.group(1));
        }
        return "RUN\"" + matcher.group(1) + "." + matcher.group(2) + "\n";
    }

    /**
     * Tamaño en bytes de una pista (incluida su cabecera Track-Info). En EDSK cada pista
     * tiene su byte alto en la tabla de 0x34; en DSK estándar todas miden lo mismo y el
     * tamaño es un entero de 16 bits little-endian en 0x32-0x33.
     */
    private static int readTrackSize(byte[] data, boolean extended, int trackIndex) {
        if (extended) {
            int sizeIndex = 0x34 + trackIndex;
            if (sizeIndex >= data.length) return -1;
            return Byte.toUnsignedInt(data[sizeIndex]) * 256;
        }
        return Byte.toUnsignedInt(data[0x32]) | (Byte.toUnsignedInt(data[0x33]) << 8);
    }

    private static boolean startsWith(byte[] data, int offset, String text) {
        byte[] expected = text.getBytes(StandardCharsets.ISO_8859_1);
        if (data == null || offset < 0 || offset + expected.length > data.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if (data[offset + i] != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private static String decodeDirectoryName(byte[] data, int offset, int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length && offset + i < data.length; i++) {
            int value = Byte.toUnsignedInt(data[offset + i]) & 0x7F;
            if (value == 0 || value == ' ') {
                continue;
            }
            sb.append((char) value);
        }
        return sb.toString().trim().toUpperCase(Locale.ROOT);
    }

    private static String stripExtension(String fileName) {
        if (fileName == null) return "";
        int idx = fileName.lastIndexOf('.');
        return idx > 0 ? fileName.substring(0, idx) : fileName;
    }

    private static String extensionOf(String fileName) {
        if (fileName == null) return "";
        int idx = fileName.lastIndexOf('.');
        if (idx < 0 || idx == fileName.length() - 1) return "";
        return fileName.substring(idx + 1).toLowerCase(Locale.ROOT);
    }
}
