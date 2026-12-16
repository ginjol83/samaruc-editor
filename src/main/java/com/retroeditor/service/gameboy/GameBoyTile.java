package com.retroeditor.service.gameboy;

import java.util.Objects;
import java.util.Arrays;

/**
 * Representa un tile de 8x8 píxeles en formato 2bpp de Game Boy.
 * Almacena 16 bytes de datos del tile.
 */
public class GameBoyTile {
    private static final int TILE_SIZE_BYTES = 16;
    private final byte[] data;

    public GameBoyTile(byte[] data) {
        if (data == null || data.length != TILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Tile data must be exactly 16 bytes");
        }
        this.data = data.clone();
    }

    public byte[] getData() {
        return data.clone();
    }

    /** El tile espejado en horizontal (cada fila al revés). */
    public GameBoyTile flipX() {
        byte[] flipped = new byte[TILE_SIZE_BYTES];
        for (int i = 0; i < TILE_SIZE_BYTES; i++) {
            flipped[i] = (byte) (Integer.reverse(data[i] & 0xFF) >>> 24);
        }
        return new GameBoyTile(flipped);
    }

    /** El tile espejado en vertical (filas en orden inverso; cada fila son 2 bytes). */
    public GameBoyTile flipY() {
        byte[] flipped = new byte[TILE_SIZE_BYTES];
        for (int row = 0; row < 8; row++) {
            flipped[row * 2] = data[(7 - row) * 2];
            flipped[row * 2 + 1] = data[(7 - row) * 2 + 1];
        }
        return new GameBoyTile(flipped);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GameBoyTile)) return false;
        GameBoyTile tile = (GameBoyTile) o;
        return Arrays.equals(data, tile.data);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(data);
    }

    @Override
    public String toString() {
        return "Tile(" + Arrays.hashCode(data) + ")";
    }
}
