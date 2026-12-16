package com.retroeditor.service.build.memory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Ocupación de memoria de un programa compilado, por región (banco de ROM, RAM...). */
public record MemoryReport(List<Region> regions) {

    /** Umbral a partir del cual una región se considera casi llena. */
    public static final double NEARLY_FULL = 0.90;

    public MemoryReport {
        regions = List.copyOf(regions);
    }

    /**
     * Una región de memoria.
     *
     * @param name     nombre corto (ROM0, ROM1, WRAM...)
     * @param used     bytes ocupados
     * @param capacity bytes disponibles
     */
    public record Region(String name, long used, long capacity) {
        public Region {
            Objects.requireNonNull(name, "name");
            if (capacity <= 0) throw new IllegalArgumentException("capacity");
        }

        public double fraction() {
            return (double) used / capacity;
        }

        public boolean overflows() {
            return used > capacity;
        }
    }

    /** Regiones al {@value #NEARLY_FULL} o más (incluidas las desbordadas). */
    public List<Region> nearlyFull() {
        return regions.stream().filter(r -> r.fraction() >= NEARLY_FULL).toList();
    }

    /** Una línea por región: {@code ROM0   [#########-----------]  45 %   7412 / 16384 B}. */
    public List<String> lines() {
        int width = regions.stream().mapToInt(r -> r.name().length()).max().orElse(4);
        List<String> lines = new ArrayList<>();
        for (Region region : regions) {
            int filled = (int) Math.min(20, Math.round(region.fraction() * 20));
            String bar = "#".repeat(filled) + "-".repeat(20 - filled);
            lines.add(String.format(Locale.ROOT, "%-" + width + "s [%s] %3d %%  %6d / %d B",
                region.name(), bar, Math.round(region.fraction() * 100), region.used(), region.capacity()));
        }
        return lines;
    }
}
