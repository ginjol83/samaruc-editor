package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.service.atari.basic.AtariBasicVariant;
import com.retroeditor.service.basic.BasicDialect;
import com.retroeditor.service.basic.BasicDialectStore;

class BasicBuildServiceTest {

    private static final String PROGRAM = "10 PRINT \"HOLA\"\n20 GOTO 10\n";

    @TempDir
    Path base;

    private File project;
    private BasicBuildService service;

    @BeforeEach
    void setUp() throws IOException {
        project = Files.createDirectories(base.resolve("project")).toFile();
        ToolchainLocator toolchains = new ToolchainLocator(base, true, Set.<String>of()::contains);
        service = new BasicBuildService(new CompileCommandService(toolchains));
    }

    private File write(String relative, String content) throws IOException {
        Path file = base.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file.toFile();
    }

    private File built(BasicBuildService.Result result) {
        return assertInstanceOf(BasicBuildService.Result.Built.class, result).output();
    }

    // ---- Atari BASIC ----

    @Test
    void buildsAtariProgramAtrAndXexInProjectOut() throws IOException {
        File source = write("project/src/hola.bas", PROGRAM);
        File out = new File(project, "out");

        File bas = built(service.buildAtariProgram(source, project, AtariBasicVariant.ATARI_BASIC));
        File atr = built(service.buildAtariAtr(source, project, AtariBasicVariant.ATARI_BASIC));
        File xex = built(service.buildAtariXex(source, project, AtariBasicVariant.ATARI_BASIC));

        assertEquals(new File(out, "hola.bas"), bas);
        assertEquals(new File(out, "hola.atr"), atr);
        assertEquals(new File(out, "hola.xex"), xex);
        for (File file : new File[] { bas, atr, xex }) {
            assertTrue(file.isFile() && file.length() > 0, file.getName());
        }
    }

    @Test
    void looseAtariFileIsBuiltNextToIt() throws IOException {
        File source = write("loose/demo.bas", PROGRAM);
        File bas = built(service.buildAtariProgram(source, null, AtariBasicVariant.ATARI_BASIC));
        assertEquals(new File(source.getParentFile(), "out/demo.bas"), bas);
    }

    @Test
    void reportsAtariSyntaxErrors() throws IOException {
        File source = write("project/bad.bas", "PRINT 1\n");
        BasicBuildService.Result result = service.buildAtariAtr(source, project, AtariBasicVariant.ATARI_BASIC);
        assertFalse(assertInstanceOf(BasicBuildService.Result.SyntaxError.class, result).message().isBlank());
    }

    @Test
    void reportsUnreadableSourceAsWriteError() {
        File missing = base.resolve("project/missing.bas").toFile();
        assertInstanceOf(BasicBuildService.Result.WriteError.class,
            service.buildAtariProgram(missing, project, AtariBasicVariant.ATARI_BASIC));
    }

    @Test
    void reportsOutputFolderThatCannotBeCreated() throws IOException {
        File source = write("project/hola.bas", PROGRAM);
        // Un fichero llamado "out" impide crear la carpeta de salida.
        Files.writeString(base.resolve("project/out"), "no es una carpeta");

        BasicBuildService.Result result = service.buildZxTap(source, project);
        assertEquals(new BasicBuildService.Result.OutputDirFailed(new File(project, "out")), result);
    }

    @Test
    void atariVariantComesFromConfig() {
        ConfigModel config = new ConfigModel();
        config.setConfigProperty("atari_basic_variant", AtariBasicVariant.ATARI_BASIC.name());
        assertEquals(AtariBasicVariant.ATARI_BASIC, BasicBuildService.atariVariantFor(config));
        assertEquals(AtariBasicVariant.fromConfig(null), BasicBuildService.atariVariantFor(null));
    }

    // ---- Sinclair BASIC ----

    @Test
    void buildsZxTapNamedAfterTheSource() throws IOException {
        File source = write("project/juego.bas", PROGRAM);
        File tap = built(service.buildZxTap(source, project));

        assertEquals(new File(project, "out/juego.tap"), tap);
        byte[] data = Files.readAllBytes(tap.toPath());
        // La cabecera de la cinta lleva el nombre del programa (en mayúsculas).
        assertTrue(new String(data, StandardCharsets.ISO_8859_1).contains("JUEGO"));
    }

    @Test
    void reportsZxSyntaxErrors() throws IOException {
        File source = write("project/bad.bas", "PRINT 1\n");
        assertInstanceOf(BasicBuildService.Result.SyntaxError.class, service.buildZxTap(source, project));
    }

    // ---- Dialecto ----

    @Test
    void looseFileDialectIsRememberedForTheSession() throws IOException {
        File source = write("loose/prog.bas", PROGRAM);
        assertEquals(BasicDialect.GENERIC, service.resolveDialect(source, null));

        service.rememberDialect(source, null, BasicDialect.ZX);
        assertEquals(BasicDialect.ZX, service.resolveDialect(source, null));

        File other = write("loose/otro.bas", PROGRAM);
        assertEquals(BasicDialect.GENERIC, service.resolveDialect(other, null));
    }

    @Test
    void projectDialectIsStoredInTheSidecar() throws IOException {
        File source = write("project/src/prog.bas", PROGRAM);

        service.rememberDialect(source, project, BasicDialect.ATARI);

        assertEquals(Optional.of(BasicDialect.ATARI), new BasicDialectStore(project.toPath())
            .dialectFor(BasicDialectStore.relativePathOf(project.toPath(), source.toPath())));
        assertEquals(BasicDialect.ATARI, service.resolveDialect(source, project));
    }
}
