package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectBuildServiceTest {

    @TempDir
    Path root;

    private final ProjectBuildService service = new ProjectBuildService();

    private File write(String relative, String content) throws IOException {
        Path file = root.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
        return file.toFile();
    }

    @Test
    void withoutProjectFileThereIsNoProject() throws IOException {
        write("src/main.c", "");
        assertTrue(service.load(root.toFile()).isEmpty());
    }

    @Test
    void defaultsToTheSourcesUnderSrcAndTheFolderName() throws IOException {
        write(ProjectBuildService.PROJECT_FILE, "{}");
        File main = write("src/main.c", "");
        File player = write("src/game/player.c", "");
        File asm = write("src/irq.s", "");
        write("src/game/player.h", "");
        write("src/out/old.c", "");
        write("src/.hidden/tmp.c", "");
        write("notes.txt", "");

        ProjectBuildService.ProjectBuild build = service.load(root.toFile()).orElseThrow();
        assertEquals(root.getFileName().toString(), build.name());
        assertEquals(List.of(player.getAbsoluteFile(), asm.getAbsoluteFile(), main.getAbsoluteFile()),
            build.sources().stream().map(File::getAbsoluteFile).toList());
    }

    @Test
    void nameAndExplicitSourcesAreRespected() throws IOException {
        write(ProjectBuildService.PROJECT_FILE, "{\"name\": \"juego\", \"sources\": [\"code\", \"extra/sfx.asm\"]}");
        File a = write("code/a.c", "");
        File sfx = write("extra/sfx.asm", "");
        write("src/ignored.c", "");

        ProjectBuildService.ProjectBuild build = service.load(root.toFile()).orElseThrow();
        assertEquals("juego", build.name());
        assertEquals(List.of(a.getAbsoluteFile(), sfx.getAbsoluteFile()),
            build.sources().stream().map(File::getAbsoluteFile).toList());
    }

    @Test
    void sourcesOutsideTheProjectAreRejected() throws IOException {
        write(ProjectBuildService.PROJECT_FILE, "{\"sources\": [\"../fuera\"]}");
        assertThrows(IOException.class, () -> service.load(root.toFile()));
    }

    @Test
    void onlyFilesThatBelongToTheProjectBuildAsAProject() throws IOException {
        write(ProjectBuildService.PROJECT_FILE, "{\"name\": \"juego\"}");
        File main = write("src/main.c", "");
        File tool = write("tools/convert.c", "");

        assertEquals("juego", service.forSource(main, root.toFile()).orElseThrow().name());
        assertTrue(service.forSource(tool, root.toFile()).isEmpty());
    }

    @Test
    void anInvalidProjectFileFallsBackToSingleFileBuilds() throws IOException {
        write(ProjectBuildService.PROJECT_FILE, "{ esto no es json");
        File main = write("src/main.c", "");
        assertTrue(service.forSource(main, root.toFile()).isEmpty());
    }

    @Test
    void newProjectFileIsValidAndPointsToSrc() throws IOException {
        write(ProjectBuildService.PROJECT_FILE, ProjectBuildService.defaultProjectFile("Mi \"juego\""));
        write("src/main.c", "");
        assertEquals("Mi \"juego\"", service.load(root.toFile()).orElseThrow().name());
    }

    @Test
    void newestHeaderIsTracked() throws IOException {
        write(ProjectBuildService.PROJECT_FILE, "{}");
        write("src/main.c", "");
        File header = write("src/main.h", "");
        assertTrue(header.setLastModified(1_000_000_000_000L));
        assertEquals(1_000_000_000_000L, service.load(root.toFile()).orElseThrow().newestHeaderModified());
    }
}
