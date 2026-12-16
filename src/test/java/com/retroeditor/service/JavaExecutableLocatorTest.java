package com.retroeditor.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

class JavaExecutableLocatorTest {

    @Test
    void usesTheRuntimeExecutableWhenItExists(@TempDir Path javaHome) throws IOException {
        Path bin = Files.createDirectories(javaHome.resolve("bin"));
        Path exe = Files.createFile(bin.resolve("java.exe"));

        Assertions.assertEquals(exe.toString(), JavaExecutableLocator.locate(javaHome.toString(), true));
    }

    @Test
    void usesTheUnixNameOutsideWindows(@TempDir Path javaHome) throws IOException {
        Path bin = Files.createDirectories(javaHome.resolve("bin"));
        Path exe = Files.createFile(bin.resolve("java"));

        Assertions.assertEquals(exe.toString(), JavaExecutableLocator.locate(javaHome.toString(), false));
    }

    @Test
    void fallsBackToThePathWhenTheRuntimeHasNoExecutable(@TempDir Path javaHome) {
        // Runtime de jpackage con --strip-native-commands: no hay bin/java.exe.
        Assertions.assertEquals("java", JavaExecutableLocator.locate(javaHome.toString(), true));
    }

    @Test
    void fallsBackToThePathWithoutJavaHome() {
        Assertions.assertEquals("java", JavaExecutableLocator.locate(null, true));
        Assertions.assertEquals("java", JavaExecutableLocator.locate("  ", true));
    }

    @Test
    void theCurrentRuntimeResolvesToAnExistingExecutable() {
        String located = JavaExecutableLocator.locate();
        Assertions.assertTrue(Files.isRegularFile(Path.of(located)), located);
    }
}
