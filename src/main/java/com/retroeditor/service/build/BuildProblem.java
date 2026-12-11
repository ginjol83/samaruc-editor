package com.retroeditor.service.build;

/** Motivos por los que no se puede preparar una compilación. El controlador decide cómo mostrarlos. */
public enum BuildProblem {
    /** No hay carpeta bin de z88dk configurada ni copia integrada; el detalle es la etiqueta del perfil. */
    Z88DK_NOT_CONFIGURED,
    /** No hay ruta de GCC configurada y {@code gcc} no está en el PATH. */
    GCC_NOT_FOUND,
    /** No hay ruta de cc65 configurada ni copia integrada en {@code libs/devkits/cc65/bin}. */
    CC65_NOT_FOUND,
    /** Falta {@code <cc65>/cfg/atari-asm-xex.cfg} para ensamblar código de Atari. */
    CC65_ATARI_ASM_CONFIG_MISSING,
    /** No hay copia integrada de GBDK en {@code libs/devkits/gbdk/bin}. */
    GBDK_NOT_FOUND,
    /** No hay Makefile en la carpeta de trabajo; el detalle es esa carpeta (vacío si no hay). */
    MAKEFILE_NOT_FOUND,
    /** No hay {@code make} configurado ni disponible en el PATH. */
    MAKE_NOT_FOUND
}
