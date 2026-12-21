package com.retroeditor.model;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link EditorModel} text loading behavior.
 */
class EditorModelTest {

    @TempDir
    Path tempDir;

    /**
     * Verifies regular UTF-8 files are loaded without fallback.
     */
    @Test
    void openFileReadsUtf8Text() throws IOException {
        EditorModel model = new EditorModel();
        Path filePath = tempDir.resolve("utf8.c");
        String content = "int main() { return 0; }\n";
        Files.writeString(filePath, content, StandardCharsets.UTF_8);

        model.openFile(filePath.toFile());

        Assertions.assertEquals(content, model.getFileContent(filePath.toFile()));
    }

    /**
     * Verifies fallback decoding supports legacy single-byte encodings.
     */
    @Test
    void openFileFallsBackToWindows1252() throws IOException {
        EditorModel model = new EditorModel();
        Path filePath = tempDir.resolve("legacy.txt");
        String expected = "cami\u00F3n";
        Files.write(filePath, expected.getBytes(Charset.forName("windows-1252")));

        model.openFile(filePath.toFile());

        Assertions.assertEquals(expected, model.getFileContent(filePath.toFile()));
    }

    /**
     * Verifies binary-looking files are rejected in normal text mode.
     */
    @Test
    void openFileRejectsBinaryContent() throws IOException {
        EditorModel model = new EditorModel();
        Path filePath = tempDir.resolve("snapshot.tap");
        Files.write(filePath, new byte[] {0x00, 0x01, 0x02, 0x03, 0x04});

        IOException ex = Assertions.assertThrows(IOException.class, () -> model.openFile(filePath.toFile()));
        Assertions.assertTrue(ex.getMessage().toLowerCase().contains("binario"));
    }

    /**
     * Verifies force mode allows opening arbitrary bytes as single-byte text.
     */
    @Test
    void openFileAsSingleByteTextAlwaysLoadsContent() throws IOException {
        EditorModel model = new EditorModel();
        Path filePath = tempDir.resolve("raw.bin");
        Files.write(filePath, new byte[] {(byte) 0xE1, (byte) 0xE9, (byte) 0xED});

        File file = filePath.toFile();
        model.openFileAsSingleByteText(file);

        Assertions.assertFalse(model.getFileContent(file).isEmpty());
    }

    /**
     * Saving a windows-1252 file must not re-encode it as UTF-8.
     */
    @Test
    void saveFileKeepsTheEncodingTheFileWasOpenedWith() throws IOException {
        EditorModel model = new EditorModel();
        Charset cp1252 = Charset.forName("windows-1252");
        Path filePath = tempDir.resolve("legacy.c");
        Files.write(filePath, "// cami\u00F3n\n".getBytes(cp1252));

        model.openFile(filePath.toFile());
        model.saveFile(filePath.toFile(), "// cami\u00F3n \u00F1and\u00FA\n");

        Assertions.assertEquals(cp1252, model.getCharset(filePath.toFile()));
        Assertions.assertArrayEquals("// cami\u00F3n \u00F1and\u00FA\n".getBytes(cp1252),
            Files.readAllBytes(filePath));
    }

    /**
     * Text the original encoding cannot hold is saved as UTF-8 instead of being lost.
     */
    @Test
    void saveFileSwitchesToUtf8WhenTheOriginalEncodingCannotHoldTheText() throws IOException {
        EditorModel model = new EditorModel();
        Path filePath = tempDir.resolve("legacy.c");
        Files.write(filePath, "cami\u00F3n".getBytes(Charset.forName("windows-1252")));

        model.openFile(filePath.toFile());
        model.saveFile(filePath.toFile(), "cami\u00F3n \u2603");

        Assertions.assertEquals(StandardCharsets.UTF_8, model.getCharset(filePath.toFile()));
        Assertions.assertEquals("cami\u00F3n \u2603", Files.readString(filePath, StandardCharsets.UTF_8));
    }

    /**
     * "Save as" writes the copy with the encoding of the file the tab had.
     */
    @Test
    void saveFileAsUsesTheEncodingOfTheSourceFile() throws IOException {
        EditorModel model = new EditorModel();
        Charset cp1252 = Charset.forName("windows-1252");
        Path source = tempDir.resolve("legacy.c");
        Path copy = tempDir.resolve("copy.c");
        Files.write(source, "cami\u00F3n".getBytes(cp1252));

        model.openFile(source.toFile());
        model.saveFileAs(source.toFile(), copy.toFile(), "cami\u00F3n");

        Assertions.assertArrayEquals("cami\u00F3n".getBytes(cp1252), Files.readAllBytes(copy));
        Assertions.assertEquals(cp1252, model.getCharset(copy.toFile()));
    }

    /**
     * A CRLF file is held with LF in memory (as the editor shows it) and saved back as CRLF.
     */
    @Test
    void crlfFilesAreNormalizedInMemoryAndSavedBackAsCrlf() throws IOException {
        EditorModel model = new EditorModel();
        Path filePath = tempDir.resolve("windows.c");
        Files.writeString(filePath, "int a;\r\nint b;\r\n", StandardCharsets.UTF_8);

        model.openFile(filePath.toFile());
        Assertions.assertEquals("int a;\nint b;\n", model.getFileContent(filePath.toFile()));
        Assertions.assertEquals(com.retroeditor.service.LineEndings.CRLF, model.getLineEndings(filePath.toFile()));

        model.saveFile(filePath.toFile(), "int a;\nint b;\nint c;\n");

        Assertions.assertEquals("int a;\r\nint b;\r\nint c;\r\n", Files.readString(filePath, StandardCharsets.UTF_8));
        Assertions.assertEquals("int a;\nint b;\nint c;\n", model.getFileContent(filePath.toFile()));
    }

    /**
     * LF files stay LF, and new files are created with LF.
     */
    @Test
    void lfAndNewFilesAreSavedWithLf() throws IOException {
        EditorModel model = new EditorModel();
        Path existing = tempDir.resolve("unix.c");
        Path created = tempDir.resolve("new.c");
        Files.writeString(existing, "a\nb\n", StandardCharsets.UTF_8);

        model.openFile(existing.toFile());
        model.saveFile(existing.toFile(), "a\nb\nc\n");
        model.newFile(created.toFile());
        model.saveFile(created.toFile(), "x\ny\n");

        Assertions.assertEquals("a\nb\nc\n", Files.readString(existing, StandardCharsets.UTF_8));
        Assertions.assertEquals("x\ny\n", Files.readString(created, StandardCharsets.UTF_8));
    }

    /**
     * The format shown in the status bar follows open/save, and listeners hear about each change.
     */
    @Test
    void formatIsReportedAndListenersAreNotifiedOnOpenAndSave() throws IOException {
        EditorModel model = new EditorModel();
        java.util.List<java.io.File> notified = new java.util.ArrayList<>();
        model.addFormatListener(notified::add);
        Path filePath = tempDir.resolve("legacy.c");
        Files.write(filePath, "cami\u00F3n\r\n".getBytes(Charset.forName("windows-1252")));

        model.openFile(filePath.toFile());
        com.retroeditor.service.FileFormat format = model.getFormat(filePath.toFile());
        Assertions.assertEquals("windows-1252", format.charsetLabel());
        Assertions.assertEquals("CRLF", format.lineEndings().label());

        model.saveFile(filePath.toFile(), "cami\u00F3n \u2603\n");
        Assertions.assertEquals("UTF-8", model.getFormat(filePath.toFile()).charsetLabel());
        Assertions.assertEquals(java.util.List.of(filePath.toFile(), filePath.toFile()), notified);

        Assertions.assertEquals(com.retroeditor.service.FileFormat.DEFAULT,
            model.getFormat(tempDir.resolve("unknown.c").toFile()));
    }

    /**
     * Changing the format from the status bar applies on the next save.
     */
    @Test
    void setFormatChangesTheEncodingAndLineEndingsOfTheNextSave() throws IOException {
        EditorModel model = new EditorModel();
        java.util.List<java.io.File> notified = new java.util.ArrayList<>();
        model.addFormatListener(notified::add);
        Path filePath = tempDir.resolve("unix.c");
        Files.writeString(filePath, "cami\u00F3n\n", StandardCharsets.UTF_8);
        model.openFile(filePath.toFile());

        Charset cp1252 = Charset.forName("windows-1252");
        model.setFormat(filePath.toFile(),
            new com.retroeditor.service.FileFormat(cp1252, com.retroeditor.service.LineEndings.CRLF));
        model.saveFile(filePath.toFile(), "cami\u00F3n\n");

        Assertions.assertArrayEquals("cami\u00F3n\r\n".getBytes(cp1252), Files.readAllBytes(filePath));
        Assertions.assertEquals(3, notified.size());
    }
}

