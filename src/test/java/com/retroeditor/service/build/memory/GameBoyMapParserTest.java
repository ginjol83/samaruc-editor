package com.retroeditor.service.build.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class GameBoyMapParserTest {

    private static String area(String name, long address, long size, String attributes) {
        return String.format("%-22s %08X    %08X = %11d. bytes (%s)", name, address, size, size, attributes);
    }

    /** Extracto real de sdldgb -m con autobank: código en ROM0 y en el banco 1, datos en WRAM. */
    private static final List<String> BANKED = List.of(
        "ASxxxx Linker V03.00/V05.40 + sdld,  page 1.",
        "Area                       Addr        Size        Decimal Bytes (Attributes)",
        "--------------------       ----        ----        ------- ----- ------------",
        ".  .ABS.               00000000    00000000 =           0. bytes (ABS,CON)",
        area("_CODE", 0x200, 5026, "REL,CON"),
        "     00000200  _main    ",
        area("_CODE_1", 0x14000, 3024, "REL,CON"),
        area("_DATA", 0xC0A0, 617, "REL,CON"),
        area("_GSFINAL", 0x1606, 1, "REL,CON"),
        area("_GSINIT", 0x15FA, 12, "REL,CON"),
        area("_HEADER0", 0, 1, "ABS,CON"),
        area("_HEADER4", 0, 92, "ABS,CON"),
        area("_HOME", 0x15A2, 88, "REL,CON"),
        area("_HRAM12", 0, 3, "ABS,CON"),
        // Cabecera repetida en la página siguiente: no se cuenta dos veces.
        area("_CODE", 0x200, 5026, "REL,CON"),
        area("_BSS", 0xC309, 0, "REL,CON"));

    @Test
    void splitsAreasIntoBanksAndRam() {
        MemoryReport report = new GameBoyMapParser().parse(BANKED);
        assertEquals(List.of(
                new MemoryReport.Region("ROM0", 5026 + 1 + 12 + 1 + 92 + 88, 0x4000),
                new MemoryReport.Region("ROM1", 3024, 0x4000),
                new MemoryReport.Region("WRAM", 617 + 0xA0, 0x2000),
                new MemoryReport.Region("HRAM", 3, 0x7F)),
            report.regions());
        assertTrue(report.nearlyFull().isEmpty());
    }

    @Test
    void sramAndHigherBanksAreReportedPerBank() {
        MemoryReport report = new GameBoyMapParser().parse(List.of(
            area("_CODE", 0x200, 100, "REL,CON"),
            area("_CODE_3", 0x34000, 0x3F00, "REL,CON"),
            area("_DATA_S", 0x1A000, 512, "REL,CON")));
        assertEquals(List.of("ROM0", "ROM3", "WRAM", "SRAM1"),
            report.regions().stream().map(MemoryReport.Region::name).toList());
        assertEquals(List.of("ROM3"), report.nearlyFull().stream().map(MemoryReport.Region::name).toList());
    }

    @Test
    void somethingThatIsNotAMapGivesNoRegions() {
        assertTrue(new GameBoyMapParser().parse(List.of("hola", "")).regions().isEmpty());
    }

    @Test
    void linesShowABarAndThePercentage() {
        MemoryReport report = new MemoryReport(List.of(
            new MemoryReport.Region("ROM0", 0x2000, 0x4000),
            new MemoryReport.Region("WRAM", 0x2100, 0x2000)));
        assertEquals(List.of(
                "ROM0 [##########----------]  50 %    8192 / 16384 B",
                "WRAM [####################] 103 %    8448 / 8192 B"),
            report.lines());
        assertTrue(report.regions().get(1).overflows());
    }
}
