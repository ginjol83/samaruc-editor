package com.retroeditor.service.zxspectrum;

import java.util.ArrayList;
import java.util.List;

/**
 * Attribute clash del ZX Spectrum: cada bloque de 8×8 píxeles solo puede tener dos colores,
 * tinta y papel. Detecta los bloques de una {@link ZxColorImage} con más colores y propone,
 * para cada bloque, la pareja que menos píxeles cambia.
 */
public final class ZxAttributeClash {

    public static final int BLOCK = 8;

    /**
     * Un bloque con más de dos colores.
     *
     * @param column columna del bloque (x / 8)
     * @param row    fila del bloque (y / 8)
     * @param colors colores distintos que tiene
     * @param paper  color propuesto como papel (el más frecuente)
     * @param ink    color propuesto como tinta (el segundo más frecuente)
     */
    public record Block(int column, int row, int colors, int paper, int ink) {
    }

    /** Bloques con más de dos colores, por filas. */
    public List<Block> analyze(ZxColorImage image) {
        List<Block> clashes = new ArrayList<>();
        for (int row = 0; row * BLOCK < image.height(); row++) {
            for (int column = 0; column * BLOCK < image.width(); column++) {
                int[] counts = counts(image, column, row);
                int colors = 0;
                for (int count : counts) if (count > 0) colors++;
                if (colors > 2) {
                    int[] pair = mostFrequent(counts);
                    clashes.add(new Block(column, row, colors, pair[0], pair[1]));
                }
            }
        }
        return clashes;
    }

    /**
     * La imagen con cada bloque reducido a dos colores: los dos más frecuentes, y cada píxel de
     * otro color pasa al más parecido de los dos.
     */
    public ZxColorImage fix(ZxColorImage image) {
        byte[] pixels = image.pixelData().clone();
        for (Block block : analyze(image)) {
            int paperRgb = image.getColorRgb(block.paper());
            int inkRgb = image.getColorRgb(block.ink());
            for (int y = block.row() * BLOCK; y < Math.min(image.height(), (block.row() + 1) * BLOCK); y++) {
                for (int x = block.column() * BLOCK; x < Math.min(image.width(), (block.column() + 1) * BLOCK); x++) {
                    int color = image.getPixelColor(x, y);
                    if (color == block.paper() || color == block.ink()) continue;
                    int rgb = image.getColorRgb(color);
                    pixels[y * image.width() + x] = (byte) (distance(rgb, paperRgb) <= distance(rgb, inkRgb)
                        ? block.paper() : block.ink());
                }
            }
        }
        return new ZxColorImage(pixels, image.paletteRgb(), image.width(), image.height(), image.isBrightPalette());
    }

    private static int[] counts(ZxColorImage image, int column, int row) {
        int[] counts = new int[8];
        for (int y = row * BLOCK; y < Math.min(image.height(), (row + 1) * BLOCK); y++) {
            for (int x = column * BLOCK; x < Math.min(image.width(), (column + 1) * BLOCK); x++) {
                counts[image.getPixelColor(x, y) & 7]++;
            }
        }
        return counts;
    }

    /** Los dos índices con más píxeles; a igualdad, el menor. */
    private static int[] mostFrequent(int[] counts) {
        int first = -1;
        int second = -1;
        for (int i = 0; i < counts.length; i++) {
            if (first < 0 || counts[i] > counts[first]) {
                second = first;
                first = i;
            } else if (second < 0 || counts[i] > counts[second]) {
                second = i;
            }
        }
        return new int[] {first, second};
    }

    private static int distance(int a, int b) {
        int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
        int dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
        int db = (a & 0xFF) - (b & 0xFF);
        return dr * dr + dg * dg + db * db;
    }
}
