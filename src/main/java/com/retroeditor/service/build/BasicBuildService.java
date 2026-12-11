package com.retroeditor.service.build;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.service.atari.AtariBasicExportService;
import com.retroeditor.service.atari.basic.AtariBasicSyntaxException;
import com.retroeditor.service.atari.basic.AtariBasicVariant;
import com.retroeditor.service.atari.xex.AtariBasicXexExportService;
import com.retroeditor.service.atari.xex.XexException;
import com.retroeditor.service.basic.BasicDialect;
import com.retroeditor.service.basic.BasicDialectResolver;
import com.retroeditor.service.basic.BasicDialectStore;
import com.retroeditor.service.zxspectrum.basic.SinclairBasicExportService;
import com.retroeditor.service.zxspectrum.basic.SinclairBasicSyntaxException;

/**
 * "Compilación" de programas BASIC: resuelve el dialecto de un {@code .bas} y genera en
 * {@code out/} el programa tokenizado de Atari ({@code .bas}, {@code .atr}, {@code .xex}) o
 * la cinta de ZX Spectrum ({@code .tap}).
 *
 * <p>No depende de JavaFX: devuelve un {@link Result} y el controlador decide los mensajes.</p>
 */
public final class BasicBuildService {

    /** Resultado de generar una salida BASIC. */
    public sealed interface Result {
        /** Fichero generado. */
        record Built(File output) implements Result { }

        /** No se pudo crear la carpeta de salida. */
        record OutputDirFailed(File outputDirectory) implements Result { }

        /** El programa tiene un error de sintaxis; {@code message} lo describe. */
        record SyntaxError(String message) implements Result { }

        /** No se pudo empaquetar el XEX. */
        record XexError(String message) implements Result { }

        /** No se pudo leer la fuente o escribir la salida. */
        record WriteError(String message) implements Result { }
    }

    private final CompileCommandService compileCommandService;
    private final BasicDialectResolver dialectResolver = new BasicDialectResolver();
    private final Map<String, BasicDialect> rememberedStandaloneDialects = new ConcurrentHashMap<>();

    public BasicBuildService(CompileCommandService compileCommandService) {
        this.compileCommandService = Objects.requireNonNull(compileCommandService, "compileCommandService");
    }

    // ---- Dialecto ----

    /**
     * Dialecto de un {@code .bas}: el elegido antes en esta sesión para un fichero suelto o,
     * si no, el que deduce {@link BasicDialectResolver} (puede ser {@link BasicDialect#GENERIC}).
     */
    public BasicDialect resolveDialect(File sourceFile, File projectRootDir) {
        BasicDialect remembered = rememberedStandaloneDialects.get(keyOf(sourceFile));
        if (remembered != null) return remembered;
        return dialectResolver.resolve(sourceFile, projectRootDir);
    }

    /**
     * Guarda el dialecto elegido por el usuario: en el sidecar del proyecto si hay proyecto
     * (un fallo al escribirlo no bloquea la compilación) o, para un fichero suelto, en memoria
     * durante la sesión.
     */
    public void rememberDialect(File sourceFile, File projectRootDir, BasicDialect chosen) {
        if (projectRootDir != null) {
            try {
                new BasicDialectStore(projectRootDir.toPath()).setDialect(
                    BasicDialectStore.relativePathOf(projectRootDir.toPath(), sourceFile.toPath()), chosen);
            } catch (IOException ex) {
                // No bloquea la compilación/ejecución.
            }
        } else {
            rememberedStandaloneDialects.put(keyOf(sourceFile), chosen);
        }
    }

    private static String keyOf(File sourceFile) {
        return sourceFile != null ? sourceFile.getAbsolutePath() : "";
    }

    // ---- Atari BASIC ----

    public static AtariBasicVariant atariVariantFor(ConfigModel configModel) {
        return AtariBasicVariant.fromConfig(configModel != null
            ? configModel.getConfigProperty("atari_basic_variant", AtariBasicVariant.ATARI_BASIC.name())
            : null);
    }

    /** Programa Atari BASIC tokenizado ({@code .bas}), que Altirra carga y ejecuta directamente. */
    public Result buildAtariProgram(File sourceFile, File projectRootDir, AtariBasicVariant variant) {
        return build(sourceFile, projectRootDir, ".bas", output ->
            new AtariBasicExportService().exportToBasic(sourceFile.toPath(), output.toPath(), variant));
    }

    /** Imagen de disco ATR con el programa. */
    public Result buildAtariAtr(File sourceFile, File projectRootDir, AtariBasicVariant variant) {
        return build(sourceFile, projectRootDir, ".atr", output ->
            new AtariBasicExportService().exportToAtr(
                sourceFile.toPath(), output.toPath(), AtariBasicExportService.DEFAULT_ENTRY_NAME, variant));
    }

    /** Ejecutable XEX autoarrancable (necesita Atari BASIC Rev. B/C activo). */
    public Result buildAtariXex(File sourceFile, File projectRootDir, AtariBasicVariant variant) {
        return build(sourceFile, projectRootDir, ".xex", output ->
            new AtariBasicXexExportService().exportToXex(sourceFile.toPath(), output.toPath(), variant));
    }

    // ---- Sinclair BASIC ----

    /** Cinta {@code .tap} cuya cabecera fija la línea de arranque. */
    public Result buildZxTap(File sourceFile, File projectRootDir) {
        return build(sourceFile, projectRootDir, ".tap", output ->
            new SinclairBasicExportService().exportToTap(sourceFile.toPath(), output.toPath(), baseNameOf(sourceFile)));
    }

    // ---- Común ----

    @FunctionalInterface
    private interface Exporter {
        void export(File output) throws Exception;
    }

    private Result build(File sourceFile, File projectRootDir, String extension, Exporter exporter) {
        File outputDir = compileCommandService.outputDirectory(sourceFile, projectRootDir);
        if (!outputDir.isDirectory() && !outputDir.mkdirs()) {
            return new Result.OutputDirFailed(outputDir);
        }
        File output = new File(outputDir, baseNameOf(sourceFile) + extension);
        try {
            exporter.export(output);
            return new Result.Built(output);
        } catch (AtariBasicSyntaxException | SinclairBasicSyntaxException ex) {
            return new Result.SyntaxError(ex.getMessage());
        } catch (XexException ex) {
            return new Result.XexError(ex.getMessage());
        } catch (IOException ex) {
            return new Result.WriteError(ex.getMessage());
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            // Los exportadores solo declaran las excepciones anteriores.
            throw new IllegalStateException(ex);
        }
    }

    static String baseNameOf(File sourceFile) {
        String name = sourceFile.getName();
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(0, dot) : name;
    }
}
