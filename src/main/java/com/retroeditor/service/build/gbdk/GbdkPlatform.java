package com.retroeditor.service.build.gbdk;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/**
 * Valores fijos que {@code lcc} usa para la Game Boy en la versión de GBDK integrada: flags de
 * sdcc, símbolos y bases del enlazador, librerías, crt0 y flags de makebin. Se leen de
 * {@code /gbdk/platform-gb.properties} para poder actualizarlos sin tocar código.
 *
 * @param gbdkVersion    versión de GBDK de la que salen los valores
 * @param sdccFlags      flags fijos de sdcc (puerto, defines de plataforma, -Wa)
 * @param portInclude    include de la plataforma (relativo a la raíz de GBDK)
 * @param gbdkInclude    include general de GBDK (relativo)
 * @param asmFlags       flags fijos de sdasgb
 * @param asmInclude     include de sdasgb (relativo)
 * @param linkerFlags    flags fijos de sdldgb
 * @param linkerDebug    flags que añade {@code -debug} al enlazador
 * @param linkerSymbols  {@code -g}/{@code -b} de la plataforma
 * @param libraries      pares carpeta/librería (relativos), en orden
 * @param crt0           objeto de arranque (relativo)
 * @param makebinFlags   flags fijos de makebin
 * @param makebinAutobank flags que añade {@code -autobank} a makebin
 */
public record GbdkPlatform(String gbdkVersion,
                           List<String> sdccFlags,
                           String portInclude,
                           String gbdkInclude,
                           List<String> asmFlags,
                           String asmInclude,
                           List<String> linkerFlags,
                           List<String> linkerDebug,
                           List<String> linkerSymbols,
                           List<Library> libraries,
                           String crt0,
                           List<String> makebinFlags,
                           List<String> makebinAutobank) {

    /** Una librería del enlazador: carpeta ({@code -k}) y nombre ({@code -l}). */
    public record Library(String directory, String name) {
    }

    public GbdkPlatform {
        sdccFlags = List.copyOf(sdccFlags);
        asmFlags = List.copyOf(asmFlags);
        linkerFlags = List.copyOf(linkerFlags);
        linkerDebug = List.copyOf(linkerDebug);
        linkerSymbols = List.copyOf(linkerSymbols);
        libraries = List.copyOf(libraries);
        makebinFlags = List.copyOf(makebinFlags);
        makebinAutobank = List.copyOf(makebinAutobank);
    }

    private static final String RESOURCE = "/gbdk/platform-gb.properties";

    /** La plataforma Game Boy de la versión de GBDK integrada. */
    public static GbdkPlatform gameBoy() {
        try (InputStream in = GbdkPlatform.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("No existe el recurso " + RESOURCE);
            Properties p = new Properties();
            p.load(in);
            return fromProperties(p);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static GbdkPlatform fromProperties(Properties p) {
        List<Library> libraries = new ArrayList<>();
        for (String entry : list(p, "linker.libraries")) {
            int colon = entry.lastIndexOf(':');
            if (colon <= 0 || colon == entry.length() - 1) {
                throw new IllegalArgumentException("Librería mal formada (carpeta:nombre): " + entry);
            }
            libraries.add(new Library(entry.substring(0, colon), entry.substring(colon + 1)));
        }
        return new GbdkPlatform(
            required(p, "gbdk.version"),
            list(p, "sdcc.flags"),
            required(p, "sdcc.include.port"),
            required(p, "sdcc.include.gbdk"),
            list(p, "asm.flags"),
            required(p, "asm.include"),
            list(p, "linker.flags"),
            list(p, "linker.debug"),
            list(p, "linker.symbols"),
            libraries,
            required(p, "crt0"),
            list(p, "makebin.flags"),
            list(p, "makebin.autobank"));
    }

    private static String required(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Falta " + key);
        return value.trim();
    }

    private static List<String> list(Properties p, String key) {
        String value = p.getProperty(key, "").trim();
        return value.isEmpty() ? List.of() : Arrays.asList(value.split("\\s+"));
    }
}
