package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Assumptions;

import com.retroeditor.model.ConfigModel;

/**
 * Compilación real para los tests de integración: prepara el plan con
 * {@link CompileCommandService} y lo ejecuta con {@link CompilationRunner}, como el botón Compilar.
 */
public final class RealBuild {

    static final long TIMEOUT_SECONDS = 180;

    /** Resultado: código de salida, salida del compilador y plan ejecutado. */
    public record Result(int exitCode, List<String> output, CompilePlan.Ready plan) {
        public String describe() {
            StringBuilder sb = new StringBuilder();
            for (List<String> command : plan.commands()) {
                sb.append("> ").append(CompileCommandService.formatCommandForDisplay(command)).append('\n');
            }
            List<String> tail = new ArrayList<>(output);
            tail.subList(0, Math.max(0, tail.size() - 30)).clear();
            tail.forEach(line -> sb.append(line).append('\n'));
            return sb.toString();
        }
    }

    private RealBuild() {
    }

    /**
     * Raíz con {@code libs/devkits}: {@code -Dsamaruc.toolchains.root} o la del proyecto.
     * Sin devkits el test se omite, salvo que la raíz se haya pedido expresamente (CI de release).
     */
    public static Path toolchainsRoot() {
        Assumptions.assumeTrue(System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"),
            "los devkits integrados son ejecutables de Windows");
        String explicitRoot = System.getProperty("samaruc.toolchains.root");
        Path root = Path.of(explicitRoot != null ? explicitRoot : System.getProperty("user.dir"))
            .toAbsolutePath().normalize();
        boolean present = Files.isDirectory(root.resolve("libs/devkits"));
        if (explicitRoot != null && !present) fail("no hay libs/devkits en " + root);
        Assumptions.assumeTrue(present, "no hay libs/devkits en " + root);
        return root;
    }

    /** Configuración sin rutas propias (usa los devkits integrados) más {@code settings}. */
    public static ConfigModel config(Map<String, String> settings) {
        ConfigModel config = new ConfigModel();
        config.setConfigProperty("spectrum_bin", "");
        config.setConfigProperty("cc65_bin", "");
        settings.forEach(config::setConfigProperty);
        return config;
    }

    public static Result run(Path toolchainsRoot, File source, File projectDir, ConfigModel config, String compiler)
            throws IOException, InterruptedException {
        ToolchainLocator toolchains = new ToolchainLocator(toolchainsRoot, true, null);
        CompilePlan plan = new CompileCommandService(toolchains).plan(source, projectDir, config, compiler);
        CompilePlan.Ready ready = assertInstanceOf(CompilePlan.Ready.class, plan,
            () -> "no se pudo preparar la compilación: " + plan);
        // Como BuildController antes de compilar.
        Files.createDirectories(ready.outputDirectory().toPath());
        for (File directory : ready.extraDirectories()) Files.createDirectories(directory.toPath());

        List<String> output = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger exitCode = new AtomicInteger(Integer.MIN_VALUE);
        CountDownLatch done = new CountDownLatch(1);
        CompilationRunner runner = new CompilationRunner();
        runner.start(new CompilationRunner.Job(
                ready.commands(),
                ready.workingDirectory(),
                toolchains.compilerPathPrepend(compiler, config),
                Map.of()),
            "toolchain-test", new CompilationRunner.Listener() {
                @Override public void onLine(String line) { output.add(line); }
                @Override public void onFinished(int code) { exitCode.set(code); }
                @Override public void onFailed(Exception error) { output.add("ERROR: " + error); }
                @Override public void onCompleted() { done.countDown(); }
            });
        if (!done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            runner.cancel();
            Result partial = new Result(Integer.MIN_VALUE, output, ready);
            fail("la compilación no terminó en " + TIMEOUT_SECONDS + " s (¿se quedó esperando entrada?)\n"
                + partial.describe());
        }
        return new Result(exitCode.get(), new ArrayList<>(output), ready);
    }
}
