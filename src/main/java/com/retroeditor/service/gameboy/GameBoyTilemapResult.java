package com.retroeditor.service.gameboy;

/**
 * Resultado de la conversión de PNG a tilemap para Game Boy.
 */
public class GameBoyTilemapResult {
    private final byte[] mapData;      // índices de tiles (20x18 = 360 bytes)
    private final byte[] tileData;     // datos de tiles (num_tiles * 16 bytes)
    private final int tileCount;       // número de tiles únicos
    private final int mapWidth;        // ancho en tiles (20)
    private final int mapHeight;       // alto en tiles (18)
    private final byte[] attributeData; // atributos de Game Boy Color (espejos), o null
    private final int tileCountWithoutFlips; // tiles únicos sin reutilizar espejados

    public GameBoyTilemapResult(byte[] mapData, byte[] tileData, int tileCount, int mapWidth, int mapHeight) {
        this(mapData, tileData, tileCount, mapWidth, mapHeight, null, tileCount);
    }

    public GameBoyTilemapResult(byte[] mapData, byte[] tileData, int tileCount, int mapWidth, int mapHeight,
                                byte[] attributeData, int tileCountWithoutFlips) {
        this.mapData = mapData;
        this.tileData = tileData;
        this.tileCount = tileCount;
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
        this.attributeData = attributeData;
        this.tileCountWithoutFlips = tileCountWithoutFlips;
    }

    /** Mapa de atributos de Game Boy Color (bit 5 espejo X, bit 6 espejo Y), si se reutilizan tiles espejados. */
    public java.util.Optional<byte[]> getAttributeData() {
        return java.util.Optional.ofNullable(attributeData);
    }

    /** Tiles únicos que harían falta sin reutilizar los espejados. */
    public int getTileCountWithoutFlips() {
        return tileCountWithoutFlips;
    }

    public byte[] getMapData() {
        return mapData;
    }

    public byte[] getTileData() {
        return tileData;
    }

    public int getTileCount() {
        return tileCount;
    }

    public int getMapWidth() {
        return mapWidth;
    }

    public int getMapHeight() {
        return mapHeight;
    }

    public int getMapDataSize() {
        return mapWidth * mapHeight;
    }

    public int getTileDataSize() {
        return tileCount * 16;
    }
}
