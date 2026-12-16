package com.retroeditor.service.build.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.service.build.CompileCommandService;
import com.retroeditor.service.build.CompilePlan;
import com.retroeditor.service.build.ProjectBuildService;
import com.retroeditor.service.build.RealBuild;

/** Compila de verdad un proyecto de Game Boy con un banco y lee el informe de su .map. */
class MemoryReportIntegrationTest {

    @TempDir
    Path project;

    @Test
    void gameBoyBuildReportsEveryBankItUses() throws Exception {
        Files.writeString(project.resolve(ProjectBuildService.PROJECT_FILE), ProjectBuildService.defaultProjectFile("bancos"));
        Path src = Files.createDirectories(project.resolve("src"));
        Files.writeString(src.resolve("banked.c"), String.join("\n",
            "#pragma bank 255",
            "#include <gb/gb.h>",
            "const unsigned char big[3000] = {1, 2, 3};",
            "BANKREF(banked_fn)",
            "int banked_fn(int x) BANKED { return big[x] + x; }", ""));
        Files.writeString(src.resolve("main.c"), String.join("\n",
            "#include <gb/gb.h>",
            "BANKREF_EXTERN(banked_fn)",
            "int banked_fn(int x) BANKED;",
            "unsigned char buffer[600];",
            "const unsigned char table[5000] = {9};",
            "void main(void) { buffer[0] = table[1] + banked_fn(2); while (1) { } }", ""));

        RealBuild.Result result = RealBuild.run(RealBuild.toolchainsRoot(), src.resolve("main.c").toFile(), project.toFile(),
            RealBuild.config(Map.of("gbdk_extra_args", "-autobank -Wl-yt0x19 -Wl-yo4")), CompileCommandService.COMPILER_GBDK);
        assertEquals(0, result.exitCode(), result::describe);

        CompilePlan.MemoryMap map = result.plan().memoryMap().orElseThrow();
        assertEquals(new File(project.toFile(), "out/bancos.map"), map.map());
        MemoryReport report = new MemoryReportService().read(map)
            .orElseThrow(() -> new AssertionError(result.describe()));

        MemoryReport.Region rom0 = region(report, "ROM0");
        MemoryReport.Region rom1 = region(report, "ROM1");
        MemoryReport.Region wram = region(report, "WRAM");
        assertTrue(rom0.used() > 5000 && rom0.used() < 0x4000, () -> String.join("\n", report.lines()));
        assertTrue(rom1.used() >= 3000 && rom1.used() < 4000, () -> String.join("\n", report.lines()));
        assertTrue(wram.used() >= 600 + GameBoyMapParser.SHADOW_OAM, () -> String.join("\n", report.lines()));
    }

    private static MemoryReport.Region region(MemoryReport report, String name) {
        return report.regions().stream().filter(r -> r.name().equals(name)).findFirst()
            .orElseThrow(() -> new AssertionError(name + " no está en " + report.lines()));
    }
}
