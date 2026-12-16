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
        return plan(List.of(source), rom, objDir, options, object -> true);
    }

    /**
     * Comandos para compilar varios fuentes y enlazarlos en {@code rom}.
     *
     * @param mustCompile dice, para cada par fuente/objeto, si hay que (re)compilarlo; los que
     *                    no, se enlazan con el objeto que ya existe
     */
    public List<List<String>> plan(List<File> sources, File rom, File objDir, GbdkOptions options,
                                   java.util.function.Predicate<SourceObject> mustCompile) {
        if (sources.isEmpty()) throw new IllegalArgumentException("Sin fuentes");
        File bankList = new File(objDir, baseName(rom) + ".lk");
        File ihx = new File(rom.getParentFile(), baseName(rom) + ".ihx");

        List<List<String>> commands = new ArrayList<>();
        List<File> objects = new ArrayList<>();
        for (SourceObject unit : objectsFor(sources, objDir)) {
            objects.add(unit.object());
            if (!mustCompile.test(unit)) continue;
            commands.add(isAssembly(unit.source())
                ? assemble(unit.source(), unit.object(), options)
                : compile(unit.source(), unit.object(), options));
        }
        if (options.autobank()) {
            List<String> bankpack = new ArrayList<>();
            bankpack.add(tool("bankpack"));
            bankpack.addAll(options.bankpackOptions());
            bankpack.add("-lkout=" + bankList.getAbsolutePath());
            objects.forEach(object -> bankpack.add(object.getAbsolutePath()));
            commands.add(bankpack);
        }
        commands.add(link(ihx, objects, bankList, options));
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

    /** Un fuente y el objeto en que se compila. */
    public record SourceObject(File source, File object) {
        /** El objeto existe y es posterior al fuente y a {@code dependenciesModified}. */
        public boolean isUpToDate(long dependenciesModified) {
            return object.isFile()
                && object.lastModified() >= source.lastModified()
                && object.lastModified() >= dependenciesModified;
        }
    }

    /**
     * Objeto de cada fuente en {@code objDir}. Se llama como el fuente; si dos fuentes de
     * carpetas distintas se llaman igual, el segundo lleva un sufijo numérico.
     */
    public static List<SourceObject> objectsFor(List<File> sources, File objDir) {
        List<SourceObject> result = new ArrayList<>();
        java.util.Set<String> used = new java.util.HashSet<>();
        for (File source : sources) {
            String base = baseName(source);
            String name = base;
            for (int i = 2; !used.add(name.toLowerCase(Locale.ROOT)); i++) name = base + "_" + i;
            result.add(new SourceObject(source, new File(objDir, name + ".o")));
        }
        return result;
    }

    private List<String> link(File ihx, List<File> objects, File bankList, GbdkOptions options) {
        List<String> cmd = new ArrayList<>();
        cmd.add(tool("sdldgb"));
        cmd.addAll(platform.linkerFlags());
        if (options.debug()) cmd.addAll(platform.linkerDebug());
        cmd.addAll(options.linkerOptions());
        // El .map (junto al .ihx) es para el informe de memoria; no cambia la ROM.
        if (!options.linkerOptions().contains("-m")) cmd.add("-m");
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
            objects.forEach(object -> cmd.add(object.getAbsolutePath()));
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
