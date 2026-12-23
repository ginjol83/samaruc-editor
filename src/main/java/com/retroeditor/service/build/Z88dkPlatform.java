package com.retroeditor.service.build;

import com.retroeditor.model.ConfigModel;

/**
 * Plataformas que se compilan con z88dk, con las claves de configuración donde
 * cada una guarda sus opciones y sus valores por defecto.
 */
public enum Z88dkPlatform {
    SPECTRUM("spectrum", "ZX Spectrum", "spectrum_bin", "z88dk_", "+zx", ConfigModel.Z88DK_CLIB_NEW, true, true),
    CPC("cpc", "Amstrad CPC", "cpc_bin", "z88dk_cpc_", "+cpc", ConfigModel.Z88DK_CLIB_DEFAULT, true, false),
    SMS("sms", "Master System", "sms_bin", "z88dk_sms_", "+sms", ConfigModel.Z88DK_CLIB_DEFAULT, false, false),
    GAME_GEAR("gg", "Game Gear", "gg_bin", "z88dk_gg_", ConfigModel.Z88DK_TARGET_GAME_GEAR_DEFAULT,
        ConfigModel.Z88DK_CLIB_DEFAULT, false, false),
    MSX("msx", "MSX", "msx_bin", "z88dk_msx_", "+msx", ConfigModel.Z88DK_CLIB_DEFAULT, false, false);

    private final String profile;
    private final String displayName;
    private final String binKey;
    private final String keyPrefix;
    private final String defaultTarget;
    private final String defaultClib;
    private final boolean crtOrgCodeSupported;
    private final boolean defaultCrtOrgCode;

    Z88dkPlatform(String profile, String displayName, String binKey, String keyPrefix, String defaultTarget,
                  String defaultClib, boolean crtOrgCodeSupported, boolean defaultCrtOrgCode) {
        this.profile = profile;
        this.displayName = displayName;
        this.binKey = binKey;
        this.keyPrefix = keyPrefix;
        this.defaultTarget = defaultTarget;
        this.defaultClib = defaultClib;
        this.crtOrgCodeSupported = crtOrgCodeSupported;
        this.defaultCrtOrgCode = defaultCrtOrgCode;
    }

    /** Plataforma del valor de {@code z88dk_profile}; si no se reconoce, Spectrum. */
    public static Z88dkPlatform fromProfile(String profile) {
        for (Z88dkPlatform platform : values()) {
            if (platform.profile.equalsIgnoreCase(profile == null ? "" : profile.trim())) return platform;
        }
        return SPECTRUM;
    }

    /** Si {@code profile} es uno de los valores válidos de {@code z88dk_profile}. */
    public static boolean isKnownProfile(String profile) {
        return profile != null && fromProfile(profile).profile.equalsIgnoreCase(profile.trim());
    }

    public String profile() { return profile; }

    /** Nombre propio de la máquina: igual en todos los idiomas. */
    public String displayName() { return displayName; }

    /** Clave de la carpeta bin de z88dk de esta plataforma. */
    public String binKey() { return binKey; }

    public String defaultTarget() { return defaultTarget; }

    public String defaultClib() { return defaultClib; }

    /** Si tiene la opción {@code -pragma-define:CRT_ORG_CODE=32768}. */
    public boolean crtOrgCodeSupported() { return crtOrgCodeSupported; }

    public boolean defaultCrtOrgCode() { return defaultCrtOrgCode; }

    String key(String option) { return keyPrefix + option; }
}
