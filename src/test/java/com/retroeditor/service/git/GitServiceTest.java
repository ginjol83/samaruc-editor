package com.retroeditor.service.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.service.git.GitModels.DiffLineType;
import com.retroeditor.service.git.GitModels.GitCommitInfo;
import com.retroeditor.service.git.GitModels.GitDiffEntry;
import com.retroeditor.service.git.GitModels.GitDiffLine;
import com.retroeditor.service.git.GitModels.GitStatusEntry;

class GitServiceTest {

    private final GitService service = new GitService();

    @TempDir
    Path tempDir;

    @Test
    void parseStatusHandlesPorcelainV1Formats() {
        List<GitStatusEntry> entries = GitService.parseStatus(List.of(
            "?? nuevo.c",
            " M modificado.c",
            "M  indexado.c",
            "MM ambos.c",
            " D borrado.c",
            "R  viejo.c -> nuevo.c"
        ));

        assertEquals(6, entries.size());
        assertTrue(entries.get(0).isUntracked());
        assertEquals("nuevo.c", entries.get(0).path());
        assertEquals("??", entries.get(0).shortStatus());
        assertEquals(' ', entries.get(1).indexStatus());
        assertEquals('M', entries.get(1).workTreeStatus());
        assertEquals("M ", entries.get(2).shortStatus());
        assertEquals("modificado.c", entries.get(1).path());
        assertEquals("viejo.c -> nuevo.c", entries.get(5).path());
    }

    @Test
    void parseDiffClassifiesHeaderHunkContextAddAndRemove() {
        List<GitDiffLine> parsed = GitService.parseDiff(List.of(
            "diff --git a/src.c b/src.c",
            "index 1234567..89abcde 100644",
            "--- a/src.c",
            "+++ b/src.c",
            "@@ -1,2 +1,3 @@",
            " int main() {",
            "-\treturn 0;",
            "+\treturn 1;",
            " }"
        ));

        assertEquals(DiffLineType.HEADER, parsed.get(0).type());
        assertEquals(DiffLineType.HEADER, parsed.get(1).type());
        assertEquals("+++ b/src.c", parsed.get(3).text());
        assertEquals(DiffLineType.HUNK, parsed.get(4).type());
        assertEquals(DiffLineType.CONTEXT, parsed.get(5).type());
        assertEquals(DiffLineType.REMOVE, parsed.get(6).type());
        assertTrue(parsed.get(6).text().startsWith("-"));
        assertEquals(DiffLineType.ADD, parsed.get(7).type());
        assertTrue(parsed.get(7).text().startsWith("+"));
        assertEquals(DiffLineType.CONTEXT, parsed.get(8).type());
    }

    @Test
    void diffAfterModificationReportsAddAndRemove() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);
        GitCli cli = new GitCli();
        cli.execute(dir, "config", "user.email", "test@samaruc.local");
        cli.execute(dir, "config", "user.name", "Samaruc Test");
        cli.execute(dir, "config", "core.autocrlf", "false");

        Files.write(dir.resolve("src.c"), "int main(void) {\n    return 0;\n}\n".getBytes());
        service.addAll(dir);
        service.commit(dir, "Primer commit");

        Files.write(dir.resolve("src.c"), "int main(void) {\n    int x = 1;\n    return x;\n}\n".getBytes());

        List<GitDiffLine> unstaged = service.diff(dir, "src.c", false);
        assertEquals(0, service.diff(dir, "src.c", true).size(), "el diff staged debe estar vacío");

        boolean hasAdd = unstaged.stream().anyMatch(l -> l.type() == DiffLineType.ADD);
        boolean hasRemove = unstaged.stream().anyMatch(l -> l.type() == DiffLineType.REMOVE);
        boolean hasHunk = unstaged.stream().anyMatch(l -> l.type() == DiffLineType.HUNK);
        assertTrue(hasAdd && hasRemove && hasHunk, "el diff debe contener añadidos, eliminados y un hunk");
    }

    @Test
    void diffVsHeadIncludesStagedAndUnstagedChanges() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);
        GitCli cli = new GitCli();
        cli.execute(dir, "config", "user.email", "test@samaruc.local");
        cli.execute(dir, "config", "user.name", "Samaruc Test");
        cli.execute(dir, "config", "core.autocrlf", "false");

        Files.write(dir.resolve("src.c"), "int main(void) {\n    return 0;\n}\n".getBytes());
        service.addAll(dir);
        service.commit(dir, "Primer commit");

        // staged (solo index) y unstaged (working tree frente al indice)
        Files.write(dir.resolve("src.c"), "int main(void) {\n    int x = 1;\n    return x;\n}\n".getBytes());
        service.addAll(dir);
        Files.write(dir.resolve("src.c"), "int main(void) {\n    int y = 2;\n    return y;\n}\n".getBytes());

        List<GitDiffLine> vsHead = service.diffVsHead(dir, "src.c");
        assertTrue(vsHead.stream().anyMatch(l -> l.type() == DiffLineType.ADD),
            "diffVsHead debe incluir los añadidos (staged o unstaged)");
        assertTrue(vsHead.stream().anyMatch(l -> l.type() == DiffLineType.REMOVE),
            "diffVsHead debe incluir las eliminaciones");
        assertTrue(vsHead.stream().anyMatch(l -> l.type() == DiffLineType.HUNK),
            "diffVsHead debe incluir hunks");
        assertTrue(vsHead.stream().anyMatch(l -> l.text().contains("y = 2")),
            "diffVsHead frente a HEAD debe reflejar el contenido final del working tree");
    }

    @Test
    void diffVsHeadEmptyForTrackedFileWithoutChanges() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);
        GitCli cli = new GitCli();
        cli.execute(dir, "config", "user.email", "test@samaruc.local");
        cli.execute(dir, "config", "user.name", "Samaruc Test");
        cli.execute(dir, "config", "core.autocrlf", "false");

        Files.write(dir.resolve("src.c"), "int main(void) {\n    return 0;\n}\n".getBytes());
        service.addAll(dir);
        service.commit(dir, "Primer commit");

        assertTrue(service.diffVsHead(dir, "src.c").isEmpty(), "sin cambios el diff frente a HEAD debe estar vacío");
    }

    @Test
    void parseDiffWithLineNumbersTracksContextAndChanges() {
        List<GitDiffEntry> parsed = GitService.parseDiffWithLineNumbers(List.of(
            "diff --git a/src.c b/src.c",
            "@@ -3,4 +3,5 @@",
            " a",
            " b",
            "-old",
            "+new",
            " c"
        ));

        assertTrue(parsed.get(0).oldLine() == 0 && parsed.get(0).newLine() == 0,
            "las cabeceras no aportan números de línea");

        GitDiffEntry hunk = parsed.get(1);
        assertEquals(3, hunk.oldLine(), "el hunk debe comenzar la numeración old en 3");
        assertEquals(3, hunk.newLine(), "el hunk debe comenzar la numeración new en 3");

        GitDiffEntry contextA = parsed.get(2);
        assertEquals(3, contextA.oldLine());
        assertEquals(3, contextA.newLine());

        GitDiffEntry contextB = parsed.get(3);
        assertEquals(4, contextB.oldLine());
        assertEquals(4, contextB.newLine());

        GitDiffEntry removed = parsed.get(4);
        assertEquals(5, removed.oldLine(), "la línea eliminada ocupa el número old 5");
        assertEquals(0, removed.newLine(), "una eliminación no tiene número new");

        GitDiffEntry added = parsed.get(5);
        assertEquals(0, added.oldLine(), "una adición no tiene número old");
        assertEquals(5, added.newLine(), "la línea añadida ocupa el número new 5");

        GitDiffEntry contextC = parsed.get(6);
        assertEquals(6, contextC.oldLine(), "el contexto tras -/+ sigue en la numeración");
        assertEquals(6, contextC.newLine());
    }

    @Test
    void parseHunkHeaderExtractsStarts() {
        assertArrayEquals(new int[] { 10, 4 }, GitService.parseHunkHeader("@@ -10,3 +4,5 @@"));
        assertArrayEquals(new int[] { 1, 1 }, GitService.parseHunkHeader("@@ -1 +1 @@"));
        assertArrayEquals(new int[] { 2, 9 }, GitService.parseHunkHeader("@@ -2,7 +9,11 @@"));
        assertEquals(null, GitService.parseHunkHeader("@@ -x +y @@"));
        assertEquals(null, GitService.parseHunkHeader("contexto"));
    }

    @Test
    void isRepositoryDetectsGitDirectory() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        assertFalse(service.isRepository(dir));

        service.init(dir);
        assertTrue(service.isRepository(dir));
    }

    @Test
    void addCommitStatusLogRoundTrip() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);

        // Identidad local para que el commit no dependa de la config global del equipo
        GitCli cli = new GitCli();
        cli.execute(dir, "config", "user.email", "test@samaruc.local");
        cli.execute(dir, "config", "user.name", "Samaruc Test");
        cli.execute(dir, "config", "core.autocrlf", "false");

        Files.write(dir.resolve("src.c"), "int main(void) { return 0; }\n".getBytes());
        Files.createDirectory(dir.resolve("sub"));
        Files.write(dir.resolve("sub").resolve("helper.c"), "int helper = 1;\n".getBytes());

        // Status con cambios sin trackear (untracked)
        Set<String> dirtyBefore = service.dirtyPaths(dir);
        assertTrue(dirtyBefore.contains("src.c"));
        assertTrue(dirtyBefore.contains("sub/helper.c"));

        service.addAll(dir);
        service.commit(dir, "Primer commit");

        // Tras el commit, el status queda limpio
        assertTrue(service.status(dir).isEmpty());
        assertTrue(service.dirtyPaths(dir).isEmpty());

        // El historial contiene un commit con hash corto y asunto
        List<GitCommitInfo> log = service.log(dir, 10);
        assertEquals(1, log.size());
        assertEquals("Primer commit", log.get(0).subject());
        assertEquals(7, log.get(0).shortHash().length());

        // Una modificación posterior vuelve a aparecer en status
        Files.write(dir.resolve("src.c"), "int main(void) { return 1; }\n".getBytes());
        List<GitStatusEntry> status = service.status(dir);
        assertEquals(1, status.size());
        assertEquals("src.c", status.get(0).path());
        assertEquals(' ', status.get(0).indexStatus());
        assertEquals('M', status.get(0).workTreeStatus());
    }

    @Test
    void addAndUnstageFileOnlyAffectsSelectedPath() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);

        Files.write(dir.resolve("a.c"), "int a = 1;\n".getBytes());
        Files.write(dir.resolve("b.c"), "int b = 2;\n".getBytes());

        service.addFile(dir, "a.c");
        service.addFile(dir, "b.c");
        List<GitStatusEntry> staged = service.status(dir);
        assertEquals(2, staged.size());
        assertTrue(staged.stream().allMatch(GitStatusEntry::hasStagedChange));

        service.unstageFile(dir, "a.c");
        List<GitStatusEntry> after = service.status(dir);
        GitStatusEntry a = after.stream().filter(e -> e.path().equals("a.c")).findFirst().orElseThrow();
        GitStatusEntry b = after.stream().filter(e -> e.path().equals("b.c")).findFirst().orElseThrow();
        assertTrue(a.isUntracked(), "a.c vuelve a estar sin seguimiento al quitarla del índice");
        assertTrue(b.hasStagedChange(), "b.c debe permanecer en el índice");
    }

    @Test
    void diffUntrackedShowsFileContentAsAddedLines() throws Exception {
        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        Files.write(dir.resolve("nuevo.c"), "int main(void) {\n    return 0;\n}\n".getBytes());

        List<GitDiffLine> lines = service.diffUntracked(dir, "nuevo.c");
        assertTrue(lines.stream().anyMatch(l -> l.type() == DiffLineType.HEADER && l.text().contains("nuevo.c")));
        assertTrue(lines.stream().anyMatch(l -> l.type() == DiffLineType.HUNK && l.text().contains("+1,3")));
        assertTrue(lines.stream().anyMatch(l -> l.type() == DiffLineType.ADD && l.text().contains("return 0")));
    }

    @Test
    void addFileRejectsPathsOutsideProject() throws Exception {
        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);

        GitOperationsException ex = org.junit.jupiter.api.Assertions.assertThrows(
            GitOperationsException.class,
            () -> service.addFile(dir, "../fuera.c")
        );
        assertTrue(ex.getMessage().contains("dentro del proyecto"));
    }

    @Test
    void commitThrowsWithoutMessage() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);

        GitOperationsException ex = org.junit.jupiter.api.Assertions.assertThrows(
            GitOperationsException.class,
            () -> service.commit(dir, "   ")
        );
        assertTrue(ex.getMessage().contains("vacío"));
    }

    @Test
    void remoteAddPushClonePullRoundTrip() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        // Repo de origen con un commit
        Path work = tempDir.resolve("work");
        Files.createDirectory(work);
        service.init(work);
        GitCli cli = new GitCli();
        cli.execute(work, "config", "user.email", "test@samaruc.local");
        cli.execute(work, "config", "user.name", "Samaruc Test");
        cli.execute(work, "config", "core.autocrlf", "false");

        Files.write(work.resolve("a.txt"), "hola\n".getBytes());
        service.addAll(work);
        service.commit(work, "primer commit");
        String branch = service.currentBranch(work).current().orElse("master");

        // Repo desnudo como remoto local (file://, sin red)
        Path bare = tempDir.resolve("bare.git");
        cli.execute(tempDir, "init", "--bare", bare.getFileName().toString());
        assertTrue(Files.isDirectory(bare));
        String fileUrl = bare.toUri().toString();

        // En entornos git con montaje msys no estándar (sin /c), las URLs file:// de Windows
        // no se resuelven; se omite el test remoto en ese caso.
        assumeTrue(isFileUrlSupported(fileUrl), "git no soporta URLs file:// en este entorno, se omite el test remoto");

        // remote add (+ idempotencia con set-url)
        assertFalse(service.hasRemote(work, "origin"));
        service.addRemote(work, "origin", fileUrl);
        assertTrue(service.hasRemote(work, "origin"));
        assertEquals(fileUrl, service.remoteUrl(work, "origin").orElse(""));
        service.addRemote(work, "origin", fileUrl);

        // push + clone desde el remoto
        service.push(work, "origin", branch, null);
        Path cloned = service.clone(tempDir, fileUrl, "clone", null);
        assertTrue(Files.isDirectory(cloned.resolve(".git")));
        assertTrue(Files.exists(cloned.resolve("a.txt")));
        assertEquals("primer commit", service.log(cloned, 1).get(0).subject());

        // un commit más en el clon y push
        cli.execute(cloned, "config", "user.email", "test@samaruc.local");
        cli.execute(cloned, "config", "user.name", "Samaruc Test");
        cli.execute(cloned, "config", "core.autocrlf", "false");
        Files.write(cloned.resolve("a.txt"), "hola desde clon\n".getBytes());
        service.addAll(cloned);
        service.commit(cloned, "commit desde clon");
        service.push(cloned, "origin", branch, null);

        // pull (fast-forward) en el origen
        service.pull(work, "origin", branch, null);
        assertTrue(Files.readString(work.resolve("a.txt")).contains("hola desde clon"));

        // un commit más en work y pull en el clon
        Files.write(work.resolve("a.txt"), "hola de vuelta\n".getBytes());
        service.addAll(work);
        service.commit(work, "commit local");
        service.push(work, "origin", branch, null);
        service.pull(cloned, "origin", branch, null);
        assertTrue(Files.readString(cloned.resolve("a.txt")).contains("hola de vuelta"));
    }

    /** Comprueba que git puede leer un remoto local {@code file://} (algunos entornos msys no soportan estos URL). */
    private boolean isFileUrlSupported(String url) {
        try {
            return new GitCli().execute(tempDir, "ls-remote", url).isSuccess();
        } catch (GitOperationsException e) {
            return false;
        }
    }

    @Test
    void cloneThrowsWhenTargetExists() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path existing = tempDir.resolve("ocupado");
        Files.createDirectory(existing);

        GitOperationsException ex = org.junit.jupiter.api.Assertions.assertThrows(
            GitOperationsException.class,
            () -> service.clone(tempDir, "file:///inexistente", "ocupado", null)
        );
        assertTrue(ex.getMessage().contains("ya existe"));
    }

    @Test
    void createAndSwitchBranchRoundTrip() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);
        GitCli cli = new GitCli();
        cli.execute(dir, "config", "user.email", "test@samaruc.local");
        cli.execute(dir, "config", "user.name", "Samaruc Test");
        cli.execute(dir, "config", "core.autocrlf", "false");

        Files.write(dir.resolve("a.txt"), "hola\n".getBytes());
        service.addAll(dir);
        service.commit(dir, "primer");

        String initial = service.currentBranch(dir).current().orElse("master");

        service.createBranch(dir, "feature");
        assertEquals("feature", service.currentBranch(dir).current().orElse(""));

        List<String> branches = service.listBranches(dir);
        assertTrue(branches.contains("feature"));
        assertTrue(branches.contains(initial));

        Files.write(dir.resolve("f.c"), "int f = 0;\n".getBytes());
        service.addAll(dir);
        service.commit(dir, "commit en feature");

        service.switchBranch(dir, initial);
        assertEquals(initial, service.currentBranch(dir).current().orElse(""));

        service.switchBranch(dir, "feature");
        assertEquals("feature", service.currentBranch(dir).current().orElse(""));
    }

    @Test
    void createBranchRejectsBlankName() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);

        GitOperationsException ex = org.junit.jupiter.api.Assertions.assertThrows(
            GitOperationsException.class,
            () -> service.createBranch(dir, "   ")
        );
        assertTrue(ex.getMessage().contains("vac\u00edo"));
    }

    @Test
    void stashAndPopRoundTrip() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);
        GitCli cli = new GitCli();
        cli.execute(dir, "config", "user.email", "test@samaruc.local");
        cli.execute(dir, "config", "user.name", "Samaruc Test");
        cli.execute(dir, "config", "core.autocrlf", "false");

        Files.write(dir.resolve("src.c"), "v1\n".getBytes());
        service.addAll(dir);
        service.commit(dir, "primer");

        Files.write(dir.resolve("src.c"), "v2\n".getBytes());
        assertFalse(service.status(dir).isEmpty());

        service.stash(dir);
        assertTrue(service.status(dir).isEmpty());
        assertEquals("v1\n", Files.readString(dir.resolve("src.c")));

        service.stashPop(dir);
        assertEquals("v2\n", Files.readString(dir.resolve("src.c")));
    }

    @Test
    void restoreFileDiscardsWorkingTreeChanges() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);
        GitCli cli = new GitCli();
        cli.execute(dir, "config", "user.email", "test@samaruc.local");
        cli.execute(dir, "config", "user.name", "Samaruc Test");
        cli.execute(dir, "config", "core.autocrlf", "false");

        Files.write(dir.resolve("src.c"), "v1\n".getBytes());
        service.addAll(dir);
        service.commit(dir, "primer");

        Files.write(dir.resolve("src.c"), "v2\n".getBytes());
        assertEquals(1, service.status(dir).size());

        service.restoreFile(dir, "src.c");
        assertTrue(service.status(dir).isEmpty());
        assertEquals("v1\n", Files.readString(dir.resolve("src.c")));
    }

    @Test
    void restoreFileRejectsBlankPath() throws Exception {
        assumeTrue(GitService.isGitAvailable(), "git no está instalado en este equipo, se omite el test");

        Path dir = tempDir.resolve("proyecto");
        Files.createDirectory(dir);
        service.init(dir);

        GitOperationsException ex = org.junit.jupiter.api.Assertions.assertThrows(
            GitOperationsException.class,
            () -> service.restoreFile(dir, "  ")
        );
        assertTrue(ex.getMessage().contains("vac\u00eda"));
    }
}