package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BookmarkStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void keepsTheBookmarksOfEachFileBetweenSessions() throws IOException {
        Path storeFile = tempDir.resolve("state").resolve("bookmarks.properties");
        File main = Files.createFile(tempDir.resolve("main.c")).toFile();
        File other = Files.createFile(tempDir.resolve("other.asm")).toFile();

        BookmarkStore store = BookmarkStore.load(storeFile);
        store.put(main, List.of(12, 3, -1));
        store.put(other, List.of(0));
        store.save();
        assertTrue(Files.isRegularFile(storeFile));

        BookmarkStore reloaded = BookmarkStore.load(storeFile);
        assertEquals(Set.of(3, 12), reloaded.linesFor(main));
        assertEquals(Set.of(0), reloaded.linesFor(new File(tempDir.toFile(), "./other.asm")));

        reloaded.put(other, List.of());
        reloaded.save();
        assertTrue(BookmarkStore.load(storeFile).linesFor(other).isEmpty());
    }

    @Test
    void aMissingOrCorruptFileStartsEmpty() throws IOException {
        File source = tempDir.resolve("a.c").toFile();
        assertTrue(BookmarkStore.load(tempDir.resolve("nope.properties")).linesFor(source).isEmpty());

        Path corrupt = tempDir.resolve("corrupt.properties");
        Files.writeString(corrupt, source.getAbsolutePath().replace("\\", "\\\\").replace(":", "\\:") + "=x,4,,-2\n");
        assertEquals(Set.of(4), BookmarkStore.load(corrupt).linesFor(source));
        assertFalse(BookmarkStore.load(corrupt).linesFor(null).iterator().hasNext());
    }
}
