package com.retroeditor.service.build.gbdk;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Driver de Samaruc para GBDK: genera la misma secuencia de herramientas que ejecuta
 * {@code lcc} para la Game Boy (sdcc o sdasgb → [bankpack] → sdldgb → ihxcheck → makebin),
 * sin pasar por lcc. Solo construye los comandos; los ejecuta {@code CompilationRunner}.
 *
 * <p>Ficheros: el objeto y la lista de bankpack van a {@code objDir}; el {@code .ihx}, junto a
 * la ROM y con su mismo nombre, como hace lcc, para que {@code .map}, {@code .noi} y
 * {@code .sym} salgan con el nombre de la ROM.</p>
 */
public final class GbdkBuildPlanner {

    private final File gbdkRoot;
    private final GbdkPlatform platform;
    private final boolean windows;

    /**
     * @param gbdkRoot raíz de GBDK (la que contiene {@code bin/}, {@code lib/} e {@code include/})
     * @param platform valores fijos de la plataforma
     * @param windows  si los ejecutables llevan {@code .exe}
     */
    public GbdkBuildPlanner(File gbdkRoot, GbdkPlatform platform, boolean windows) {
        this.gbdkRoot = Objects.requireNonNull(gbdkRoot, "gbdkRoot");
        this.platform = Objects.requireNonNull(platform, "platform");
        this.windows = windows;
    }

    /** Si el fuente se ensambla con sdasgb en lugar de compilarse con sdcc. */
    public static boolean isAssembly(File source) {
        String name = source.getName().toLowerCase(Locale.ROOT);
        return name.endsWith(".s") || name.endsWith(".asm");
    }

    /**
     * Comandos para compilar {@code source} a la ROM {@code rom}.
     *
     * @param objDir carpeta para el objeto y la lista de bankpack (debe existir al ejecutar)
     */
    public List<List<String>> plan(File source, File rom, File objDir, GbdkOptions options) {
        String base = baseName(source);
        File object = new File(objDir, base + ".o");
        File bankList = new File(objDir, base + ".lk");
        File ihx = new File(rom.getParentFile(), baseName(rom) + ".ihx");

        List<List<String>> commands = new ArrayList<>();
        commands.add(isAssembly(source)
            ? assemble(source, object, options)
            : compile(source, object, options));
        if (options.autobank()) {
            List<String> bankpack = new ArrayList<>();
            bankpack.add(tool("bankpack"));
            bankpack.addAll(options.bankpackOptions());
            bankpack.add("-lkout=" + bankList.getAbsolutePath());
            bankpack.add(object.getAbsolutePath());
            commands.add(bankpack);
        }
        commands.add(link(ihx, object, bankList, options));
        commands.add(List.of(tool("ihxcheck"), ihx.getAbsolutePath()));

        List<String> makebin = new ArrayList<>();
        makebin.add(tool("makebin"));
        makebin.addAll(platform.makebinFlags());
        makebin.addAll(options.makebinOptions());
        if (options.autobank()) makebin.addAll(platform.makebinAutobank());
        makebin.add(ihx.getAbsolutePath());
        makebin.add(rom.getAbsolutePath());
        commands.add(makebin);
        return commands;
    }

    private List<String> compile(File source, File object, GbdkOptions options) {
        List<String> cmd = new ArrayList<>();
        cmd.add(tool("sdcc"));
        cmd.addAll(platform.sdccFlags());
        cmd.add("-I" + path(platform.portInclude()));
        cmd.addAll(options.compilerOptions());
        cmd.add("-I" + path(platform.gbdkInclude()));
        cmd.add("-c");
        cmd.add(source.getAbsolutePath());
        cmd.add("-o");
        cmd.add(object.getAbsolutePath());
        return cmd;
    }

    private List<String> assemble(File source, File object, GbdkOptions options) {
        List<String> cmd = new ArrayList<>();
        cmd.add(tool("sdasgb"));
        cmd.addAll(platform.asmFlags());
        cmd.add("-I" + path(platform.asmInclude()));
        cmd.addAll(options.assemblerOptions());
        cmd.add(object.getAbsolutePath());
        cmd.add(source.getAbsolutePath());
        return cmd;
    }

    private List<String> link(File ihx, File object, File bankList, GbdkOptions options) {
        List<String> cmd = new ArrayList<>();
        cmd.add(tool("sdldgb"));
        cmd.addAll(platform.linkerFlags());
        if (options.debug()) cmd.addAll(platform.linkerDebug());
        cmd.addAll(options.linkerOptions());
        cmd.addAll(platform.linkerSymbols());
        for (GbdkPlatform.Library library : platform.libraries()) {
            cmd.add("-k");
            cmd.add(path(library.directory()) + File.separator);
            cmd.add("-l");
            cmd.add(library.name());
        }
        cmd.add(ihx.getAbsolutePath());
        cmd.add(path(platform.crt0()));
        if (options.autobank()) {
            // Con bankpack, la lista .lk ya nombra los objetos: pasarlos también los duplica.
            cmd.add("-f");
            cmd.add(bankList.getAbsolutePath());
        } else {
            cmd.add(object.getAbsolutePath());
        }
        return cmd;
    }

    private String tool(String name) {
        return new File(new File(gbdkRoot, "bin"), windows ? name + ".exe" : name).getAbsolutePath();
    }

    private String path(String relative) {
        String trimmed = relative.endsWith("/") ? relative.substring(0, relative.length() - 1) : relative;
        return new File(gbdkRoot, trimmed.replace('/', File.separatorChar)).getAbsolutePath();
    }

    private static String baseName(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
