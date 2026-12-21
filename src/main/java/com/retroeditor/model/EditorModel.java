package com.retroeditor.model;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.retroeditor.service.UserActionMonitor;

/**
 * Modelo para el editor de texto
 */
public class EditorModel {
    private static final int BINARY_SNIFF_BYTES = 8192;
    private static final List<Charset> TEXT_FALLBACK_CHARSETS = Arrays.asList(
        StandardCharsets.UTF_8,
        Charset.forName("windows-1252"),
        StandardCharsets.ISO_8859_1
    );

    private final Map<File, String> fileContents = new HashMap<>();
    /** Codificacion con la que se leyo cada archivo; se reutiliza al guardarlo. */
    private final Map<File, Charset> fileCharsets = new HashMap<>();

    /**
     * Abre un archivo y carga su contenido en el modelo.
     * @param file Archivo a abrir.
     * @throws IOException Si ocurre un error al leer el archivo.
     */
    public void openFile(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());

        if (looksLikeBinary(bytes)) {
            throw new IOException("El archivo parece binario y no puede abrirse como texto directamente.");
        }

        Decoded decoded = decodeWithFallback(bytes);

        fileContents.put(file, decoded.content());
        fileCharsets.put(file, decoded.charset());
        UserActionMonitor.fileOpened(file.getName(), file.length());
    }

    /**
     * Fuerza la apertura del archivo como texto con codificación de un byte.
     * Se usa cuando el usuario decide abrir un archivo potencialmente binario.
     */
    public void openFileAsSingleByteText(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        String content = new String(bytes, StandardCharsets.ISO_8859_1);
        fileContents.put(file, content);
        fileCharsets.put(file, StandardCharsets.ISO_8859_1);
        UserActionMonitor.fileOpened(file.getName(), file.length());
    }

    /**
     * Crea un nuevo archivo en blanco en el modelo.
     * @param file Archivo a crear.
     */
    public void newFile(File file) {
        fileContents.put(file, "");
        fileCharsets.put(file, StandardCharsets.UTF_8);
        UserActionMonitor.fileCreated(file.getAbsolutePath());
    }

    /**
     * Guarda el contenido en el archivo especificado, con la misma codificacion
     * con la que se abrio (UTF-8 si es nuevo o desconocido).
     * @param file Archivo donde guardar.
     * @param content Contenido a guardar.
     * @throws IOException Si ocurre un error al escribir el archivo.
     */
    public void saveFile(File file, String content) throws IOException {
        saveFileAs(file, file, content);
    }

    /**
     * Guarda {@code content} en {@code target} con la codificacion de
     * {@code source} (el archivo de la pestana antes de «Guardar como»).
     * Si el texto tiene caracteres que esa codificacion no puede representar
     * se guarda en UTF-8 para no perderlos, y el archivo pasa a ser UTF-8.
     */
    public void saveFileAs(File source, File target, String content) throws IOException {
        Charset charset = encodingFor(source, content);
        Files.writeString(target.toPath(), content, charset);

        fileContents.put(target, content);
        fileCharsets.put(target, charset);
        UserActionMonitor.fileSaved(target.getName(), content.length());
    }

    /**
     * Codificacion con la que se leyo {@code file}, o UTF-8 si no se conoce.
     */
    public Charset getCharset(File file) {
        Charset charset = file != null ? fileCharsets.get(file) : null;
        return charset != null ? charset : StandardCharsets.UTF_8;
    }

    private Charset encodingFor(File source, String content) {
        Charset charset = getCharset(source);
        if (charset.equals(StandardCharsets.UTF_8)) return charset;
        CharsetEncoder encoder = charset.newEncoder();
        if (encoder.canEncode(content)) return charset;
        UserActionMonitor.errorOccurred("FILE_ENCODING",
            charset.name() + " no representa todo el texto; se guarda en UTF-8");
        return StandardCharsets.UTF_8;
    }

    /**
     * Obtiene el contenido del archivo especificado.
     * @param file Archivo cuyo contenido se desea obtener.
     * @return Contenido del archivo.
     */
    public String getFileContent(File file) {
        return fileContents.getOrDefault(file, "");
    }

    /**
     * Obtiene el conjunto de archivos actualmente abiertos en el modelo.
     * @return Conjunto de archivos abiertos.
     */
    public Set<File> getOpenFiles() {
        return fileContents.keySet();
    }

    /**
     * Cierra el archivo especificado en el modelo.
     * @param file Archivo a cerrar.
     */
    public void closeFile(File file) {
        fileContents.remove(file);
        fileCharsets.remove(file);
        UserActionMonitor.fileClosed(file.getName());
    }

    /**
     * Actualiza el mapa interno cuando un archivo abierto se renombra en disco.
     * @param previousFile Archivo anterior.
     * @param renamedFile Archivo renombrado.
     */
    public void renameOpenFile(File previousFile, File renamedFile) {
        if (previousFile == null || renamedFile == null) return;
        String content = fileContents.remove(previousFile);
        if (content != null) {
            fileContents.put(renamedFile, content);
        }
        Charset charset = fileCharsets.remove(previousFile);
        if (charset != null) {
            fileCharsets.put(renamedFile, charset);
        }
    }

    private record Decoded(String content, Charset charset) {
    }

    private Decoded decodeWithFallback(byte[] bytes) throws IOException {
        for (Charset charset : TEXT_FALLBACK_CHARSETS) {
            try {
                return new Decoded(decodeStrict(bytes, charset), charset);
            } catch (CharacterCodingException ignored) {
                // Probar siguiente charset del fallback
            }
        }
        throw new IOException("No se pudo decodificar el archivo con UTF-8, windows-1252 o ISO-8859-1.");
    }

    private String decodeStrict(byte[] bytes, Charset charset) throws CharacterCodingException {
        CharsetDecoder decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT);
        CharBuffer chars = decoder.decode(ByteBuffer.wrap(bytes));
        return chars.toString();
    }

    private boolean looksLikeBinary(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return false;

        int sampleLength = Math.min(bytes.length, BINARY_SNIFF_BYTES);
        int controlCount = 0;

        for (int i = 0; i < sampleLength; i++) {
            int value = bytes[i] & 0xFF;
            if (value == 0) return true;

            boolean isControl = value < 32 && value != '\n' && value != '\r' && value != '\t' && value != '\f';
            if (isControl) controlCount++;
        }

        double controlRatio = (double) controlCount / (double) sampleLength;
        return controlRatio > 0.30d;
    }
}
