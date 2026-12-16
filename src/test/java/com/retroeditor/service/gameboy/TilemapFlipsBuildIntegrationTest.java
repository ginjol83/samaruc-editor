package com.retroeditor.service.gameboy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.service.build.CompileCommandService;
import com.retroeditor.service.build.ProjectBuildService;
import com.retroeditor.service.build.RealBuild;

/** El .c/.h del tilemap con espejos de Game Boy Color compila con GBDK en una ROM de GBC. */
class TilemapFlipsBuildIntegrationTest {

    @TempDir
    Path project;

    @Test
    void generatedTilemapWithAttributesBuildsForGameBoyColor() throws Exception {
        GameBoyTilemapResult result = new PngToGameBoyTilemapConverter()
            .convertImageToTilemap(TileFlipDeduplicationTest.mirroredImage(), 0, false, false, true);
        GameBoyTilemapFormatter formatter = new GameBoyTilemapFormatter();

        Files.writeString(project.resolve(ProjectBuildService.PROJECT_FILE), ProjectBuildService.defaultProjectFile("espejos"));
        Path src = Files.createDirectories(project.resolve("src"));
        Files.writeString(src.resolve("fondo.h"), formatter.generateHeaderFile("fondo", result));
        Files.writeString(src.resolve("fondo.c"), formatter.generateSourceFile("fondo", result));
        Files.writeString(src.resolve("main.c"), String.join("\n",
            "#include <gb/gb.h>",
            "#include \"fondo.h\"",
            "void main(void) {",
            "    set_bkg_data(0, 1, fondo_tile_data);",
            "    VBK_REG = VBK_ATTRIBUTES;",
            "    set_bkg_tiles(0, 0, 20, 18, fondo_map_attr);",
            "    VBK_REG = VBK_TILES;",
            "    set_bkg_tiles(0, 0, 20, 18, fondo_map_data);",
            "    SHOW_BKG;",
            "    while (1) { wait_vbl_done(); }",
            "}", ""));

        RealBuild.Result build = RealBuild.run(RealBuild.toolchainsRoot(), src.resolve("main.c").toFile(), project.toFile(),
            RealBuild.config(Map.of("gbdk_extra_args", "-Wm-yc")), CompileCommandService.COMPILER_GBDK);
        assertEquals(0, build.exitCode(), build::describe);
        File rom = new File(project.toFile(), "out/espejos.gb");
        assertTrue(rom.isFile(), build::describe);
        byte[] header = Files.readAllBytes(rom.toPath());
        assertEquals((byte) 0x80, header[0x143], "cabecera de ROM compatible con Game Boy Color");
    }
}
