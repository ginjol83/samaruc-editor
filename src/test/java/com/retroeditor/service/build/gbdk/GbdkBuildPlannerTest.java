package com.retroeditor.service.build.gbdk;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.Test;

/** La secuencia de comandos es la que muestra {@code lcc -v} con la plataforma Game Boy. */
class GbdkBuildPlannerTest {

    private final File root = new File("gbdk").getAbsoluteFile();
    private final File out = new File("project/out").getAbsoluteFile();
    private final File obj = new File(out, "obj");
    private final GbdkBuildPlanner planner = new GbdkBuildPlanner(root, GbdkPlatform.gameBoy(), true);

    private String p(String relative) {
        return new File(root, relative.replace('/', File.separatorChar)).getAbsolutePath();
    }

    private String o(String name) {
        return new File(out, name).getAbsolutePath();
    }

    private String b(String name) {
        return new File(obj, name).getAbsolutePath();
    }

    private List<String> linkWith(List<String> extraFlags, List<String> inputs) {
        java.util.ArrayList<String> cmd = new java.util.ArrayList<>(List.of(p("bin/sdldgb.exe"), "-n", "-i"));
        cmd.addAll(extraFlags);
        cmd.add("-m"); // mapa para el informe de memoria
        cmd.addAll(List.of("-g", "_shadow_OAM=0xC000", "-g", ".STACK=0xE000", "-g", ".refresh_OAM=0xFF80",
            "-b", "_DATA=0xC0A0", "-b", "_CODE=0x0200",
            "-k", p("lib/sm83") + File.separator, "-l", "sm83.lib",
            "-k", p("lib/gb") + File.separator, "-l", "gb.lib",
            o("main.ihx"), p("lib/gb/crt0.o")));
        cmd.addAll(inputs);
        return cmd;
    }

    @Test
    void cSourceFollowsTheLccPipeline() {
        File source = new File("project/src/main.c").getAbsoluteFile();
        List<List<String>> commands = planner.plan(source, new File(out, "main.gb"), obj,
            GbdkOptions.parse(List.of("-DX=1", "-Wf--opt-code-size")).orElseThrow());

        assertEquals(List.of(
            List.of(p("bin/sdcc.exe"), "-msm83", "--no-std-crt0", "--fsigned-char", "--use-stdout",
                "-D__PORT_sm83", "-D__TARGET_gb", "-Wa-pogn", "-I" + p("lib/gb"),
                "-DX=1", "--opt-code-size", "-I" + p("include"),
                "-c", source.getAbsolutePath(), "-o", b("main.o")),
            linkWith(List.of(), List.of(b("main.o"))),
            List.of(p("bin/ihxcheck.exe"), o("main.ihx")),
            List.of(p("bin/makebin.exe"), "-yN", "-Z", o("main.ihx"), o("main.gb"))
        ), commands);
    }

    @Test
    void autobankLinksThroughTheBankpackListInsteadOfTheObject() {
        File source = new File("project/src/main.c").getAbsoluteFile();
        List<List<String>> commands = planner.plan(source, new File(out, "main.gb"), obj,
            GbdkOptions.parse(List.of("-Wl-yt0x1B", "-autobank", "-Wm-yC")).orElseThrow());

        assertEquals(5, commands.size());
        assertEquals(List.of(p("bin/bankpack.exe"), "-yt0x1B", "-lkout=" + b("main.lk"), b("main.o")), commands.get(1));
        assertEquals(linkWith(List.of(), List.of("-f", b("main.lk"))), commands.get(2));
        assertEquals(List.of(p("bin/makebin.exe"), "-yN", "-Z", "-yt", "0x1B", "-yC", "-yo", "A",
            o("main.ihx"), o("main.gb")), commands.get(4));
    }

    @Test
    void assemblySourceUsesSdasgbAndIgnoresCompilerOptions() {
        File source = new File("project/src/main.s").getAbsoluteFile();
        List<List<String>> commands = planner.plan(source, new File(out, "main.gb"), obj,
            GbdkOptions.parse(List.of("-Iinc", "-Wa-l", "-debug")).orElseThrow());

        assertEquals(List.of(p("bin/sdasgb.exe"), "-pogn", "-I" + p("lib/gb"), "-l", b("main.o"),
            source.getAbsolutePath()), commands.get(0));
        assertEquals(linkWith(List.of("-y", "-j"), List.of(b("main.o"))), commands.get(1));
    }
}
