package com.retroeditor.service.build.gbdk;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Opciones de compilación de GBDK escritas como para {@code lcc}, repartidas entre las
 * herramientas igual que hace lcc:
 * <ul>
 *   <li>{@code -D}, {@code -I}, {@code -Wf<x>} → sdcc (solo fuentes C).</li>
 *   <li>{@code -Wa<x>} → sdasgb (solo fuentes en ensamblador).</li>
 *   <li>{@code -Wl-y<x>} y {@code -Wm-y<x>} → makebin, separando opción y valor
 *       ({@code -yt0x1B} → {@code -yt 0x1B}); {@code -yt} va también a bankpack.</li>
 *   <li>Resto de {@code -Wl<x>} → sdldgb; {@code -Wm<x>} → makebin; {@code -Wb<x>} → bankpack.</li>
 *   <li>{@code -autobank} añade bankpack; {@code -debug} añade {@code --debug} y {@code -y -j}.</li>
 *   <li>{@code -O<n>}: lcc lo pasa al enlazador, que lo ignora; no cambia la ROM y aquí se descarta.</li>
 * </ul>
 * Cualquier otra opción no se reconoce: {@link #parse} devuelve vacío y hay que usar lcc.
 */
public record GbdkOptions(List<String> compilerOptions,
                          List<String> assemblerOptions,
                          List<String> linkerOptions,
                          List<String> makebinOptions,
                          List<String> bankpackOptions,
                          boolean autobank,
                          boolean debug) {

    /** Opciones de makebin que llevan valor: lcc las separa en dos argumentos. */
    private static final String MAKEBIN_OPTIONS_WITH_VALUE = "oatlknp";

    public GbdkOptions {
        compilerOptions = List.copyOf(compilerOptions);
        assemblerOptions = List.copyOf(assemblerOptions);
        linkerOptions = List.copyOf(linkerOptions);
        makebinOptions = List.copyOf(makebinOptions);
        bankpackOptions = List.copyOf(bankpackOptions);
    }

    /** Sin opciones. */
    public static GbdkOptions none() {
        return new GbdkOptions(List.of(), List.of(), List.of(), List.of(), List.of(), false, false);
    }

    /**
     * Reparte {@code args} (estilo lcc) entre las herramientas.
     *
     * @return vacío si hay alguna opción que este driver no sabe traducir
     */
    public static Optional<GbdkOptions> parse(List<String> args) {
        List<String> compiler = new ArrayList<>();
        List<String> assembler = new ArrayList<>();
        List<String> linker = new ArrayList<>();
        List<String> makebin = new ArrayList<>();
        List<String> bankpack = new ArrayList<>();
        boolean autobank = false;
        boolean debug = false;

        for (String arg : args) {
            if (arg == null || arg.isEmpty()) continue;
            if (arg.equals("-autobank")) {
                autobank = true;
            } else if (arg.equals("-debug")) {
                debug = true;
                compiler.add("--debug");
            } else if (arg.matches("-O\\d*")) {
                // lcc lo pasa a sdldgb, que no hace nada con él.
            } else if (isValued(arg, "-D") || isValued(arg, "-I")) {
                compiler.add(arg);
            } else if (isValued(arg, "-Wf")) {
                compiler.add(arg.substring(3));
            } else if (isValued(arg, "-Wa")) {
                assembler.add(arg.substring(3));
            } else if (isValued(arg, "-Wb")) {
                bankpack.add(arg.substring(3));
            } else if (arg.startsWith("-Wl-y") || arg.startsWith("-Wm-y")) {
                if (!addMakebinOption(arg.substring(5), makebin, bankpack)) return Optional.empty();
            } else if (isValued(arg, "-Wl")) {
                linker.add(arg.substring(3));
            } else if (isValued(arg, "-Wm")) {
                makebin.add(arg.substring(3));
            } else {
                return Optional.empty();
            }
        }
        return Optional.of(new GbdkOptions(compiler, assembler, linker, makebin, bankpack, autobank, debug));
    }

    private static boolean isValued(String arg, String prefix) {
        return arg.startsWith(prefix) && arg.length() > prefix.length();
    }

    /** {@code rest} es lo que va detrás de {@code -y}: letra de opción y, si la lleva, valor. */
    private static boolean addMakebinOption(String rest, List<String> makebin, List<String> bankpack) {
        if (rest.isEmpty()) return false;
        char option = rest.charAt(0);
        String value = rest.substring(1);
        if (MAKEBIN_OPTIONS_WITH_VALUE.indexOf(option) >= 0 && !value.isEmpty()) {
            makebin.add("-y" + option);
            makebin.add(value);
            if (option == 't') bankpack.add("-yt" + value);
        } else {
            makebin.add("-y" + rest);
        }
        return true;
    }
}
