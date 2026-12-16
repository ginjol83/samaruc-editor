package com.retroeditor.service.build.memory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee el {@code .map} de {@code sdldgb -m} (GBDK) y reparte el tamaño de cada área entre las
 * regiones de la Game Boy.
 *
 * <p>Las áreas relocalizables llevan la dirección con el banco en los bits altos
 * ({@code _CODE_1} en {@code 0x14000} es el banco 1 en {@code 0x4000}). Las absolutas aparecen en
 * la dirección 0: las {@code _HEADER*} son los vectores del banco 0 y las {@code _HRAM*}, HRAM.
 */
public final class GameBoyMapParser {

    static final long ROM_BANK = 0x4000;
    static final long WRAM = 0x2000;
    static final long SRAM_BANK = 0x2000;
    static final long HRAM = 0x7F;
    /** Copia de la OAM que GBDK reserva al principio de WRAM ({@code _shadow_OAM}, 0xC000-0xC09F). */
    static final long SHADOW_OAM = 0xA0;

    private static final Pattern AREA = Pattern.compile(
        "^(\\S+)\\s+([0-9A-Fa-f]{8})\\s+([0-9A-Fa-f]{8})\\s+=\\s+\\d+\\.\\s+bytes\\s+\\(([^)]*)\\)");

    private record Area(String name, long address, long size, boolean absolute) {
    }

    public MemoryReport parse(List<String> lines) {
        // Un área larga repite su cabecera en cada página del mapa.
        Map<String, Area> areas = new LinkedHashMap<>();
        for (String line : lines) {
            Matcher m = AREA.matcher(line);
            if (!m.find()) continue;
            String name = m.group(1);
            areas.putIfAbsent(name, new Area(name, Long.parseLong(m.group(2), 16),
                Long.parseLong(m.group(3), 16), m.group(4).contains("ABS")));
        }

        long rom0 = 0;
        TreeMap<Integer, Long> romBanks = new TreeMap<>();
        TreeMap<Integer, Long> sramBanks = new TreeMap<>();
        long wram = 0;
        long hram = 0;
        for (Area area : areas.values()) {
            if (area.size() == 0) continue;
            if (area.absolute()) {
                if (area.name().startsWith("_HEADER")) rom0 += area.size();
                else if (area.name().startsWith("_HRAM")) hram += area.size();
                continue;
            }
            int bank = (int) (area.address() >>> 16);
            long address = area.address() & 0xFFFF;
            if (address < 0x4000) {
                rom0 += area.size();
            } else if (address < 0x8000) {
                romBanks.merge(Math.max(bank, 1), area.size(), Long::sum);
            } else if (address >= 0xA000 && address < 0xC000) {
                sramBanks.merge(bank, area.size(), Long::sum);
            } else if (address >= 0xC000 && address < 0xE000) {
                wram += area.size();
            } else if (address >= 0xFF80) {
                hram += area.size();
            }
        }

        List<MemoryReport.Region> regions = new ArrayList<>();
        if (areas.isEmpty()) return new MemoryReport(regions);
        regions.add(new MemoryReport.Region("ROM0", rom0, ROM_BANK));
        romBanks.forEach((bank, used) -> regions.add(new MemoryReport.Region("ROM" + bank, used, ROM_BANK)));
        regions.add(new MemoryReport.Region("WRAM", wram + SHADOW_OAM, WRAM));
        sramBanks.forEach((bank, used) -> regions.add(new MemoryReport.Region("SRAM" + bank, used, SRAM_BANK)));
        if (hram > 0) regions.add(new MemoryReport.Region("HRAM", hram, HRAM));
        return new MemoryReport(regions);
    }
}
