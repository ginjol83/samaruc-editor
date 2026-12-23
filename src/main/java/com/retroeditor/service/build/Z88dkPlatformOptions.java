package com.retroeditor.service.build;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BinaryOperator;

/**
 * Opciones de compilación de z88dk de una plataforma, tal y como se editan en
 * Configuración. Los textos se guardan sin espacios en los extremos.
 */
public record Z88dkPlatformOptions(
        String clib,
        boolean crtOrgCode,
        String target,
        boolean createApp,
        String defines,
        String includes,
        String extraArgs
) {
    private static final String CLIB = "clib_option";
    private static final String CRT_ORG_CODE = "use_pragma_crt_org_code_32768";
    private static final String TARGET = "target";
    private static final String CREATE_APP = "create_app";
    private static final String DEFINES = "defines";
    private static final String INCLUDES = "includes";
    private static final String EXTRA_ARGS = "extra_args";

    public Z88dkPlatformOptions {
        clib = trim(clib);
        target = trim(target);
        defines = trim(defines);
        includes = trim(includes);
        extraArgs = trim(extraArgs);
    }

    /**
     * Lee las opciones de {@code platform}.
     *
     * @param settings lectura de una clave con su valor por defecto
     */
    public static Z88dkPlatformOptions load(Z88dkPlatform platform, BinaryOperator<String> settings) {
        return new Z88dkPlatformOptions(
            settings.apply(platform.key(CLIB), platform.defaultClib()),
            platform.crtOrgCodeSupported() && Boolean.parseBoolean(
                settings.apply(platform.key(CRT_ORG_CODE), Boolean.toString(platform.defaultCrtOrgCode()))),
            settings.apply(platform.key(TARGET), platform.defaultTarget()),
            Boolean.parseBoolean(settings.apply(platform.key(CREATE_APP), "true")),
            settings.apply(platform.key(DEFINES), ""),
            settings.apply(platform.key(INCLUDES), ""),
            settings.apply(platform.key(EXTRA_ARGS), ""));
    }

    /** Claves y valores con los que se guardan estas opciones para {@code platform}. */
    public Map<String, String> toSettings(Z88dkPlatform platform) {
        Map<String, String> settings = new LinkedHashMap<>();
        settings.put(platform.key(CLIB), clib.isEmpty() ? platform.defaultClib() : clib);
        if (platform.crtOrgCodeSupported()) settings.put(platform.key(CRT_ORG_CODE), Boolean.toString(crtOrgCode));
        settings.put(platform.key(TARGET), target);
        settings.put(platform.key(CREATE_APP), Boolean.toString(createApp));
        settings.put(platform.key(DEFINES), defines);
        settings.put(platform.key(INCLUDES), includes);
        settings.put(platform.key(EXTRA_ARGS), extraArgs);
        return settings;
    }

    /** Los targets de zcc empiezan siempre por {@code +} (por ejemplo, {@code +zx}). */
    public boolean hasValidTarget() {
        return target.startsWith("+") && target.length() > 1;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
