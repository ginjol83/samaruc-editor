package com.retroeditor.service.gameboy;

import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/**
 * Deduplicador de tiles.
 * Mantiene un registro de tiles únicos y mapea índices de posición a índices de tile.
 */
public class TileDeduplicator {
    private final Map<GameBoyTile, Integer> tileToIndex = new HashMap<>();
    private final List<GameBoyTile> uniqueTiles = new ArrayList<>();

    /**
     * Registra un tile y retorna su índice (reutilizando si existe).
     */
    public int registerTile(GameBoyTile tile) {
        if (tileToIndex.containsKey(tile)) {
            return tileToIndex.get(tile);
        }

        int index = uniqueTiles.size();
        uniqueTiles.add(tile);
        tileToIndex.put(tile, index);
        return index;
    }

    /**
     * Tile del mapa: índice en el tileset y si se dibuja espejado.
     *
     * @param index índice del tile
     * @param flipX espejado en horizontal
     * @param flipY espejado en vertical
     */
    public record TileRef(int index, boolean flipX, boolean flipY) {
        /** Byte de atributos de fondo de Game Boy Color: bit 5 = espejo X, bit 6 = espejo Y. */
        public int cgbAttribute() {
            return (flipX ? 0x20 : 0) | (flipY ? 0x40 : 0);
        }
    }

    /**
     * Registra un tile reutilizando también los espejados si {@code allowFlips}: si el tile es un
     * espejo de otro ya registrado, devuelve ese con los espejos que hay que aplicarle.
     */
    public TileRef registerTile(GameBoyTile tile, boolean allowFlips) {
        Integer exact = tileToIndex.get(tile);
        if (exact != null) return new TileRef(exact, false, false);
        if (allowFlips) {
            // Los espejos son involuciones y conmutan: tile = espejo(T) <=> T = espejo(tile).
            GameBoyTile x = tile.flipX();
            GameBoyTile y = tile.flipY();
            GameBoyTile xy = x.flipY();
            Integer found;
            if ((found = tileToIndex.get(x)) != null) return new TileRef(found, true, false);
            if ((found = tileToIndex.get(y)) != null) return new TileRef(found, false, true);
            if ((found = tileToIndex.get(xy)) != null) return new TileRef(found, true, true);
        }
        return new TileRef(registerTile(tile), false, false);
    }

    /**
     * Retorna la lista de tiles únicos.
     */
    public List<GameBoyTile> getUniqueTiles() {
        return new ArrayList<>(uniqueTiles);
    }

    /**
     * Retorna el número de tiles únicos.
     */
    public int getTileCount() {
        return uniqueTiles.size();
    }

    /**
     * Valida que no haya más de 256 tiles únicos.
     */
    public void validate() {
        if (uniqueTiles.size() > 256) {
            throw new IllegalArgumentException(
                "Too many unique tiles: " + uniqueTiles.size() + " (max 256)"
            );
        }
    }
}
