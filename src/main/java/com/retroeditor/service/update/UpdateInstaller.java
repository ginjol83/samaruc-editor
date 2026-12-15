package com.retroeditor.service.update;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Lanza la instalación de un {@code .msi} ya verificado.
 * <p>
 * Samaruc no puede sustituirse a sí mismo mientras corre, así que arranca un proceso
 * auxiliar de PowerShell que espera a que el proceso actual termine y entonces ejecuta
 * {@code msiexec /i <msi> /passive /norestart /l*v <log>}. {@code /passive} solo muestra la
 * barra de progreso; Windows pide permiso de administrador porque el MSI es por máquina.
 * El llamador debe cerrar Samaruc en cuanto {@link #launch} devuelva {@link Result.Started}.
 */
public class UpdateInstaller {

    /** Arranca procesos; separado para poder probar sin lanzar nada. */
    @FunctionalInterface
    public interface ProcessStarter {
        Process start(List<String> command) throws IOException;
    }

    public sealed interface Result permits Result.Started, Result.Failed {
        record Started(Path log) implements Result {
            public Started {
                Objects.requireNonNull(log, "log");
            }
        }

        record Failed(String detail) implements Result {
            public Failed {
                detail = detail == null ? "" : detail;
            }
        }
    }

    /** Tiempo máximo que el auxiliar espera a que Samaruc se cierre antes de instalar igualmente. */
    static final Duration EXIT_WAIT = Duration.ofMinutes(2);
    /** Tiempo durante el que se vigila que el auxiliar no muera nada más arrancar. */
    private static final Duration STARTUP_GRACE = Duration.ofMillis(800);

    private final ProcessStarter starter;
    private final Path systemRoot;

    public UpdateInstaller() {
        this(UpdateInstaller::startDetached, defaultSystemRoot());
    }

    UpdateInstaller(ProcessStarter starter, Path systemRoot) {
        this.starter = Objects.requireNonNull(starter, "starter");
        this.systemRoot = Objects.requireNonNull(systemRoot, "systemRoot");
    }

    /** Fichero de log de msiexec, junto al instalador descargado. */
    public static Path logFileFor(Path msi) {
        String name = msi.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return msi.resolveSibling(base + "-install.log");
    }

    /**
     * Arranca el auxiliar que instalará {@code msi} cuando termine el proceso {@code pid}.
     * No bloquea más de un segundo.
     */
    public Result launch(Path msi, long pid) {
        Objects.requireNonNull(msi, "msi");
        Path log = logFileFor(msi);
        Process process;
        try {
            process = starter.start(helperCommand(msi, log, pid));
        } catch (IOException | RuntimeException ex) {
            return new Result.Failed(ex.getMessage());
        }
        try {
            if (process.waitFor(STARTUP_GRACE.toMillis(), TimeUnit.MILLISECONDS) && process.exitValue() != 0) {
                return new Result.Failed("el proceso auxiliar terminó con código " + process.exitValue());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return new Result.Started(log);
    }

    /** Argumentos de msiexec, con las rutas entre comillas para que admitan espacios. */
    static List<String> msiexecArguments(Path msi, Path log) {
        return List.of("/i", quote(msi), "/passive", "/norestart", "/l*v", quote(log));
    }

    /** Script del auxiliar: espera a {@code pid} y lanza msiexec. */
    String helperScript(Path msi, Path log, long pid) {
        StringBuilder args = new StringBuilder();
        for (String arg : msiexecArguments(msi, log)) {
            if (args.length() > 0) {
                args.append(", ");
            }
            args.append(psLiteral(arg));
        }
        return "$ErrorActionPreference = 'SilentlyContinue'\n"
            + "Wait-Process -Id " + pid + " -Timeout " + EXIT_WAIT.toSeconds() + "\n"
            + "$ErrorActionPreference = 'Stop'\n"
            + "Start-Process -FilePath " + psLiteral(msiexec().toString())
            + " -ArgumentList @(" + args + ")\n";
    }

    List<String> helperCommand(Path msi, Path log, long pid) {
        String encoded = Base64.getEncoder()
            .encodeToString(helperScript(msi, log, pid).getBytes(StandardCharsets.UTF_16LE));
        return List.of(powershell().toString(),
            "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
            "-EncodedCommand", encoded);
    }

    private Path msiexec() {
        return systemRoot.resolve("System32").resolve("msiexec.exe");
    }

    private Path powershell() {
        return systemRoot.resolve("System32").resolve("WindowsPowerShell").resolve("v1.0").resolve("powershell.exe");
    }

    private static String quote(Path path) {
        return "\"" + path.toAbsolutePath() + "\"";
    }

    /** Cadena literal de PowerShell entre comillas simples (las simples se duplican). */
    static String psLiteral(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private static Path defaultSystemRoot() {
        String root = System.getenv("SystemRoot");
        return Path.of(root == null || root.isBlank() ? "C:\\Windows" : root);
    }

    private static Process startDetached(List<String> command) throws IOException {
        return new ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
    }
}
