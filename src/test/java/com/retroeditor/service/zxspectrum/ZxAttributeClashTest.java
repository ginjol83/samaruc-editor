package com.retroeditor.service.zxspectrum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ZxAttributeClashTest {

    /** Paleta ZX sin brillo: negro, azul, rojo, magenta, verde, cian, amarillo, blanco. */
    private static final int[] PALETTE = {
        0, 0, 0, 255,  0, 0, 215, 255,  215, 0, 0, 255,  215, 0, 215, 255,
        0, 215, 0, 255,  0, 215, 215, 255,  215, 215, 0, 255,  215, 215, 215, 255};

    private static ZxColorImage image(int width, int height, int fill) {
        byte[] pixels = new byte[width * height];
        java.util.Arrays.fill(pixels, (byte) fill);
        return new ZxColorImage(pixels, PALETTE, width, height, false);
    }

    private static void set(ZxColorImage image, int x, int y, int color) {
        image.pixelData()[y * image.width() + x] = (byte) color;
    }

    @Test
    void twoColoursPerBlockIsNotAClash() {
        ZxColorImage image = image(16, 8, 7);
        set(image, 1, 1, 0);
        set(image, 9, 1, 2);
        assertTrue(new ZxAttributeClash().analyze(image).isEmpty());
    }

    @Test
    void reportsTheBlockWithThreeColoursAndProposesTheTwoMostFrequent() {
        ZxColorImage image = image(16, 16, 7);   // papel blanco
        for (int x = 8; x < 16; x++) set(image, x, 9, 1);   // una línea azul en el bloque (1,1)
        set(image, 10, 12, 6);                              // y un píxel amarillo
        assertEquals(List.of(new ZxAttributeClash.Block(1, 1, 3, 7, 1)), new ZxAttributeClash().analyze(image));
    }

    @Test
    void fixLeavesTwoColoursPerBlockUsingTheNearestOne() {
        ZxColorImage image = image(8, 8, 7);
        for (int x = 0; x < 8; x++) set(image, x, 0, 1);    // azul (tinta)
        set(image, 3, 4, 6);                               // amarillo: más cerca del blanco que del azul
        set(image, 5, 5, 0);                               // negro: más cerca del azul

        ZxColorImage fixed = new ZxAttributeClash().fix(image);
        assertTrue(new ZxAttributeClash().analyze(fixed).isEmpty());
        assertEquals(7, fixed.getPixelColor(3, 4));
        assertEquals(1, fixed.getPixelColor(5, 5));
        assertEquals(6, image.getPixelColor(3, 4), "la imagen original no cambia");
    }

    @Test
    void partialBlocksAtTheBottomAreAnalysed() {
        ZxColorImage image = image(8, 12, 7);
        set(image, 0, 9, 1);
        set(image, 1, 10, 2);
        assertEquals(List.of(new ZxAttributeClash.Block(0, 1, 3, 7, 1)), new ZxAttributeClash().analyze(image));
    }
}
