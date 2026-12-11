package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CpcDiskImageServiceTest {

    private static final int SECTOR_SIZE = 512;
    private static final int SECTORS = 4;

    private final CpcDiskImageService service = new CpcDiskImageService();

    @TempDir
    Path tempDir;

    // ---- Construcción de imágenes sintéticas ----

    /** Imagen EDSK de una pista con los sectores de directorio C1..C4 y las entradas dadas ("NOMBRE.EXT"). */
    private static byte[] extendedDisk(String... files) {
        int trackSize = 0x100 + SECTORS * SECTOR_SIZE;
        byte[] data = new byte[0x100 + trackSize];
        put(data, 0, "EXTENDED CPC DSK File\r\nDisk-Info\r\n");
        data[0x30] = 1; // pistas
        data[0x31] = 1; // caras
        data[0x34] = (byte) (trackSize / 256);
        writeTrack(data, 0x100, true, files);
        return data;
    }

    /** Imagen DSK estándar con el tamaño de pista en 0x32-0x33 (little-endian), como en el formato real. */
    private static byte[] standardDisk(String... files) {
        int trackSize = 0x100 + SECTORS * SECTOR_SIZE;
        byte[] data = new byte[0x100 + trackSize];
        put(data, 0, "MV - CPCEMU Disk-File\r\nDisk-Info\r\n");
        data[0x30] = 1;
        data[0x31] = 1;
        data[0x32] = (byte) (trackSize & 0xFF);
        data[0x33] = (byte) (trackSize >> 8);
        writeTrack(data, 0x100, false, files);
        return data;
    }

    private static void writeTrack(byte[] data, int trackOffset, boolean extended, String... files) {
        put(data, trackOffset, "Track-Info\r\n");
        data[trackOffset + 0x14] = 2; // código de tamaño: 512 bytes
        data[trackOffset + 0x15] = SECTORS;
        for (int i = 0; i < SECTORS; i++) {
            int info = trackOffset + 0x18 + i * 8;
            data[info + 2] = (byte) (0xC1 + i);
            data[info + 3] = 2;
            if (extended) {
                data[info + 6] = (byte) (SECTOR_SIZE & 0xFF);
                data[info + 7] = (byte) (SECTOR_SIZE >> 8);
            }
        }
        int sectorData = trackOffset + 0x100;
        Arrays.fill(data, sectorData, sectorData + SECTORS * SECTOR_SIZE, (byte) 0xE5);
        for (int i = 0; i < files.length; i++) {
            int entry = sectorData + i * 32;
            String[] parts = files[i].split("\\.", 2);
            data[entry] = 0; // usuario 0
            put(data, entry + 1, pad(parts[0], 8));
            put(data, entry + 9, pad(parts.length > 1 ? parts[1] : "", 3));
        }
    }

    private static byte[] withTrailer(byte[] disk, String text) {
        byte[] data = Arrays.copyOf(disk, disk.length + 64);
        put(data, disk.length + 16, text);
        return data;
    }

    private static String pad(String value, int length) {
        StringBuilder sb = new StringBuilder(value);
        while (sb.length() < length) sb.append(' ');
        return sb.toString();
    }

    private static void put(byte[] data, int offset, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(bytes, 0, data, offset, bytes.length);
    }

    // ---- Catálogo ----

    @Test
    void readsDirectoryOfExtendedDisk() {
        List<CpcDiskImageService.DirectoryEntry> entries = service.readDirectory(extendedDisk("GAME.BAS", "GAME.BIN", "DATA.DAT"));

        assertEquals(List.of(
            new CpcDiskImageService.DirectoryEntry("GAME", "BAS"),
            new CpcDiskImageService.DirectoryEntry("GAME", "BIN"),
            new CpcDiskImageService.DirectoryEntry("DATA", "DAT")
        ), entries);
    }

    @Test
    void ignoresDuplicateDirectoryEntries() {
        // Ficheros grandes ocupan varias entradas (extents) con el mismo nombre.
        assertEquals(1, service.readDirectory(extendedDisk("BIG.BIN", "BIG.BIN")).size());
    }

    @Test
    void rejectsUnknownOrTruncatedImages() {
        assertTrue(service.readDirectory(null).isEmpty());
        assertTrue(service.readDirectory(new byte[0x100]).isEmpty());
        byte[] notADisk = new byte[0x400];
        put(notADisk, 0, "NOT A DISK");
        assertTrue(service.readDirectory(notADisk).isEmpty());
        byte[] truncated = Arrays.copyOf(extendedDisk("GAME.BAS"), 0x200);
        assertTrue(service.readDirectory(truncated).isEmpty());
    }

    @Test
    void readsDirectoryOfStandardDisk() {
        // El tamaño de pista (0x0900) ocupa dos bytes; antes solo se leía el bajo (0x00).
        assertEquals(List.of(new CpcDiskImageService.DirectoryEntry("GAME", "BAS")),
            service.readDirectory(standardDisk("GAME.BAS")));
        assertEquals("RUN\"GAME\n", service.resolveDiskAutoCommand("other.dsk", standardDisk("GAME.BAS")));
    }

    // ---- Comando de arranque ----

    @Test
    void prefersProgramMatchingDiskName() {
        assertEquals("RUN\"GAME\n", service.resolveDiskAutoCommand("game.dsk", extendedDisk("MENU.BAS", "GAME.BAS")));
    }

    @Test
    void usesPriorityNamesWhenDiskNameDoesNotMatch() {
        assertEquals("RUN\"MENU\n", service.resolveDiskAutoCommand("other.dsk", extendedDisk("ZZZ.BAS", "MENU.BAS")));
    }

    @Test
    void prefersBasicOverBinaryWithoutBetterHint() {
        assertEquals("RUN\"LOAD\n", service.resolveDiskAutoCommand("other.dsk", extendedDisk("CODE.BIN", "LOAD.BAS")));
        assertEquals("RUN\"CODE\n", service.resolveDiskAutoCommand("other.dsk", extendedDisk("CODE.BIN", "TEXT.TXT")));
    }

    @Test
    void detectsCpmDisks() {
        assertEquals("|CPM\n", service.resolveDiskAutoCommand("tools.dsk", extendedDisk("PIP.COM", "README.TXT")));
    }

    @Test
    void fallsBackToExecutableNameFoundInImage() {
        // Disco sin catálogo útil; el nombre aparece fuera del directorio (tras la pista).
        byte[] data = withTrailer(standardDisk(), "\0HELLO.BAS\0");
        assertEquals("RUN\"HELLO.BAS\n", service.resolveDiskAutoCommand("x.dsk", data));

        byte[] b0 = withTrailer(standardDisk(), "\0PROG.B0\0");
        assertEquals("RUN\"PROG\n", service.resolveDiskAutoCommand("x.dsk", b0));
    }

    @Test
    void fallsBackToDiskNameThenCat() {
        assertEquals("RUN\"MYGA\n", service.resolveDiskAutoCommand("my-game.dsk", new byte[0x10]));
        assertEquals("CAT\n", service.resolveDiskAutoCommand(null, new byte[0x10]));
    }

    // ---- Caprice32 ----

    @Test
    void cap32AutoCommandStripsNewlineAndReadsFile() throws Exception {
        File disk = tempDir.resolve("game.dsk").toFile();
        Files.write(disk.toPath(), extendedDisk("GAME.BAS"));

        assertEquals(Optional.of("RUN\"GAME"), service.resolveCap32AutoCommand(disk));
    }

    @Test
    void cap32AutoCommandOnlyAppliesToDisksAndSkipsCat() throws Exception {
        File tape = tempDir.resolve("game.cdt").toFile();
        Files.write(tape.toPath(), extendedDisk("GAME.BAS"));
        File empty = tempDir.resolve("blank.edsk").toFile();
        Files.write(empty.toPath(), extendedDisk("TEXT.TXT"));

        assertFalse(service.resolveCap32AutoCommand(null).isPresent());
        assertFalse(service.resolveCap32AutoCommand(tape).isPresent());
        assertFalse(service.resolveCap32AutoCommand(tempDir.resolve("missing.dsk").toFile()).isPresent());
        // Sin programa arrancable, ni nombre en el binario: el nombre del disco es "BLAN".
        assertEquals(Optional.of("RUN\"BLAN"), service.resolveCap32AutoCommand(empty));
    }

    // ---- Nombre de salida ----

    @Test
    void outputBaseNameIsAlphanumericUppercaseAndShort() {
        assertEquals("MYGA", service.resolveOutputBaseName("my_game.c"));
        assertEquals("AB1", service.resolveOutputBaseName("a-b1.c"));
        assertEquals("CPC", service.resolveOutputBaseName(""));
        assertEquals("CPC", service.resolveOutputBaseName(null));
    }
}
