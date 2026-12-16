package com.retroeditor.service.gameboy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;

import org.junit.jupiter.api.Test;

class TileFlipDeduplicationTest {

    /** Tile asimétrico: una "L" en la esquina superior izquierda (color 3). */
    private static GameBoyTile corner() {
        byte[] data = new byte[16];
        for (int row = 0; row < 8; row++) {
            int bits = row == 0 ? 0xFF : 0x80;
            data[row * 2] = (byte) bits;
            data[row * 2 + 1] = (byte) bits;
        }
        return new GameBoyTile(data);
    }

    @Test
    void flipsAreInvolutionsAndChangeAnAsymmetricTile() {
        GameBoyTile tile = corner();
        assertEquals(tile, tile.flipX().flipX());
        assertEquals(tile, tile.flipY().flipY());
        assertEquals(tile.flipX().flipY(), tile.flipY().flipX());
        assertTrue(!tile.equals(tile.flipX()) && !tile.equals(tile.flipY()));
        assertEquals((byte) 0x01, tile.flipX().getData()[2], "la fila 1 de la L pasa a la derecha");
        assertEquals((byte) 0xFF, tile.flipY().getData()[14], "la fila de arriba pasa abajo");
    }

    @Test
    void mirroredTilesReuseTheFirstWithTheirFlips() {
        TileDeduplicator dedup = new TileDeduplicator();
        GameBoyTile tile = corner();
        assertEquals(new TileDeduplicator.TileRef(0, false, false), dedup.registerTile(tile, true));
        assertEquals(new TileDeduplicator.TileRef(0, true, false), dedup.registerTile(tile.flipX(), true));
        assertEquals(new TileDeduplicator.TileRef(0, false, true), dedup.registerTile(tile.flipY(), true));
        assertEquals(new TileDeduplicator.TileRef(0, true, true), dedup.registerTile(tile.flipX().flipY(), true));
        assertEquals(1, dedup.getTileCount());
        assertEquals(0x60, new TileDeduplicator.TileRef(0, true, true).cgbAttribute());

        TileDeduplicator exactOnly = new TileDeduplicator();
        exactOnly.registerTile(tile, false);
        assertEquals(new TileDeduplicator.TileRef(1, false, false), exactOnly.registerTile(tile.flipX(), false));
    }

    /** Imagen 160×144 hecha de una "L" y sus tres espejos. */
    static BufferedImage mirroredImage() {
        BufferedImage image = new BufferedImage(160, 144, BufferedImage.TYPE_INT_RGB);
        for (int ty = 0; ty < 18; ty++) {
            for (int tx = 0; tx < 20; tx++) {
                boolean mirrorX = tx % 2 == 1;
                boolean mirrorY = ty % 2 == 1;
                for (int y = 0; y < 8; y++) {
                    for (int x = 0; x < 8; x++) {
                        int sx = mirrorX ? 7 - x : x;
                        int sy = mirrorY ? 7 - y : y;
                        boolean ink = sy == 0 || sx == 0;
                        image.setRGB(tx * 8 + x, ty * 8 + y, ink ? 0x000000 : 0xFFFFFF);
                    }
                }
            }
        }
        return image;
    }

    @Test
    void tilemapWithCgbFlipsNeedsOneTileInsteadOfFour() {
        PngToGameBoyTilemapConverter converter = new PngToGameBoyTilemapConverter();
        GameBoyTilemapResult plain = converter.convertImageToTilemap(mirroredImage(), 0, false, false, false);
        GameBoyTilemapResult flipped = converter.convertImageToTilemap(mirroredImage(), 0, false, false, true);

        assertEquals(4, plain.getTileCount());
        assertTrue(plain.getAttributeData().isEmpty());
        assertEquals(1, flipped.getTileCount());
        assertEquals(4, flipped.getTileCountWithoutFlips());
        byte[] attributes = flipped.getAttributeData().orElseThrow();
        assertEquals(0x00, attributes[0]);
        assertEquals(0x20, attributes[1]);
        assertEquals(0x40, attributes[20]);
        assertEquals(0x60, attributes[21]);

        GameBoyTilemapFormatter formatter = new GameBoyTilemapFormatter();
        assertTrue(formatter.generateSourceFile("fondo", flipped).contains("const unsigned char fondo_map_attr[] = {"));
        assertTrue(formatter.generateHeaderFile("fondo", flipped).contains("extern const unsigned char fondo_map_attr[];"));
        assertTrue(!formatter.generateHeaderFile("fondo", plain).contains("_map_attr"));
    }
}
