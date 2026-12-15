package com.retroeditor.service.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

class UpdateInstallerTest {

    private static final Path SYSTEM_ROOT = Path.of("C:\\Windows");
    private static final Path MSI = Path.of("C:\\Users\\Ana Pérez\\AppData\\Local\\Temp\\samaruc-updates\\Samaruc-Setup-1.3.8.msi");

    @TempDir
    Path dir;

    /** Proceso falso: {@code running} indica si sigue vivo tras el tiempo de gracia. */
    private static Process fakeProcess(boolean running, int exitCode) {
        return new Process() {
            @Override public OutputStream getOutputStream() { return OutputStream.nullOutputStream(); }
            @Override public InputStream getInputStream() { return InputStream.nullInputStream(); }
            @Override public InputStream getErrorStream() { return InputStream.nullInputStream(); }
            @Override public int waitFor() { return exitCode; }
            @Override public boolean waitFor(long timeout, TimeUnit unit) { return !running; }
            @Override public int exitValue() {
                if (running) throw new IllegalThreadStateException();
                return exitCode;
            }
            @Override public void destroy() { }
        };
    }

    private static String decodedScript(List<String> command) {
        String encoded = command.get(command.indexOf("-EncodedCommand") + 1);
        return new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_16LE);
    }

    @Test
    void msiexecArgumentsQuoteThePathsAndRunPassively() {
        Path log = UpdateInstaller.logFileFor(MSI);

        assertEquals(List.of(
                "/i", "\"" + MSI + "\"",
                "/passive", "/norestart",
                "/l*v", "\"" + log + "\""),
            UpdateInstaller.msiexecArguments(MSI, log));
    }

    @Test
    void logFileSitsNextToTheInstaller() {
        assertEquals(MSI.resolveSibling("Samaruc-Setup-1.3.8-install.log"), UpdateInstaller.logFileFor(MSI));
    }

    @Test
    void helperWaitsForSamarucAndThenStartsMsiexec() {
        UpdateInstaller installer = new UpdateInstaller(cmd -> fakeProcess(true, 0), SYSTEM_ROOT);
        Path log = UpdateInstaller.logFileFor(MSI);

        String script = installer.helperScript(MSI, log, 4242);

        assertEquals("$ErrorActionPreference = 'SilentlyContinue'\n"
            + "Wait-Process -Id 4242 -Timeout 120\n"
            + "$ErrorActionPreference = 'Stop'\n"
            + "Start-Process -FilePath 'C:\\Windows\\System32\\msiexec.exe' -ArgumentList @("
            + "'/i', '\"" + MSI + "\"', '/passive', '/norestart', '/l*v', '\"" + log + "\"')\n", script);
    }

    @Test
    void singleQuotesInPathsAreEscapedForPowerShell() {
        assertEquals("'C:\\Users\\O''Brien\\x.msi'", UpdateInstaller.psLiteral("C:\\Users\\O'Brien\\x.msi"));
    }

    @Test
    void helperRunsHiddenPowerShellFromSystemRootWithEncodedScript() {
        AtomicReference<List<String>> started = new AtomicReference<>();
        UpdateInstaller installer = new UpdateInstaller(cmd -> {
            started.set(cmd);
            return fakeProcess(true, 0);
        }, SYSTEM_ROOT);

        UpdateInstaller.Result result = installer.launch(MSI, 99);

        assertEquals(UpdateInstaller.logFileFor(MSI),
            assertInstanceOf(UpdateInstaller.Result.Started.class, result).log());
        List<String> command = started.get();
        assertEquals("C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", command.get(0));
        assertTrue(command.containsAll(List.of("-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden")));
        assertEquals(installer.helperScript(MSI, UpdateInstaller.logFileFor(MSI), 99), decodedScript(command));
    }

    @Test
    void reportsAFailureWhenTheHelperCannotStart() {
        UpdateInstaller installer = new UpdateInstaller(cmd -> {
            throw new IOException("no existe");
        }, SYSTEM_ROOT);

        UpdateInstaller.Result result = installer.launch(MSI, 1);

        assertEquals("no existe", assertInstanceOf(UpdateInstaller.Result.Failed.class, result).detail());
    }

    @Test
    void reportsAFailureWhenTheHelperDiesImmediately() {
        UpdateInstaller installer = new UpdateInstaller(cmd -> fakeProcess(false, 1), SYSTEM_ROOT);

        assertInstanceOf(UpdateInstaller.Result.Failed.class, installer.launch(MSI, 1));
    }

    @Test
    void aHelperThatFinishesCleanlyCountsAsStarted() {
        UpdateInstaller installer = new UpdateInstaller(cmd -> fakeProcess(false, 0), SYSTEM_ROOT);

        assertInstanceOf(UpdateInstaller.Result.Started.class, installer.launch(MSI, 1));
    }

    /** Comprueba con el parser real de PowerShell que el script generado es válido (sin ejecutarlo). */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void generatedScriptParsesInWindowsPowerShell() throws Exception {
        UpdateInstaller installer = new UpdateInstaller(cmd -> fakeProcess(true, 0), SYSTEM_ROOT);
        Path msi = dir.resolve("O'Brien con espacios").resolve("Samaruc-Setup-1.3.8.msi");
        Path scriptFile = dir.resolve("helper.ps1");
        Files.writeString(scriptFile, installer.helperScript(msi, UpdateInstaller.logFileFor(msi), 1234),
            StandardCharsets.UTF_8);

        String check = "$e = $null; $t = $null; "
            + "[void][System.Management.Automation.Language.Parser]::ParseFile('"
            + scriptFile.toString().replace("'", "''") + "', [ref]$t, [ref]$e); $e.Count";
        Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", check)
            .redirectErrorStream(true)
            .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        assertTrue(process.waitFor(60, TimeUnit.SECONDS));

        assertEquals("0", output);
    }
}
