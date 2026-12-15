package com.retroeditor.service.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class VersionTest {

    @Test
    void parsesTagsAndPlainVersions() {
        assertEquals(Optional.of(new Version(1, 3, 8)), Version.parse("v1.3.8"));
        assertEquals(Optional.of(new Version(1, 3, 8)), Version.parse("1.3.8"));
        assertEquals(Optional.of(new Version(10, 0, 12)), Version.parse(" v10.0.12 "));
        assertEquals("1.3.8", new Version(1, 3, 8).toString());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "dev", "${project.version}", "1.3", "1.3.8.1", "1.3.8-beta", "V1.3.8", "v1..8", "x1.3.8", "1.3.9999999" })
    void rejectsAnythingThatIsNotXyz(String text) {
        assertEquals(Optional.empty(), Version.parse(text));
    }

    @Test
    void ordersNumerically() {
        List<Version> versions = new ArrayList<>(List.of(
            new Version(1, 10, 0), new Version(1, 2, 10), new Version(2, 0, 0), new Version(1, 2, 9), new Version(0, 9, 99)));
        Collections.shuffle(versions);
        Collections.sort(versions);
        assertEquals(List.of(
            new Version(0, 9, 99), new Version(1, 2, 9), new Version(1, 2, 10), new Version(1, 10, 0), new Version(2, 0, 0)), versions);
    }

    @Test
    void newerThanIsStrict() {
        assertTrue(new Version(1, 3, 8).isNewerThan(new Version(1, 3, 7)));
        assertFalse(new Version(1, 3, 7).isNewerThan(new Version(1, 3, 7)));
        assertFalse(new Version(1, 3, 6).isNewerThan(new Version(1, 3, 7)));
    }

    @Test
    void rejectsNegativeComponents() {
        assertThrows(IllegalArgumentException.class, () -> new Version(1, -1, 0));
    }
}
