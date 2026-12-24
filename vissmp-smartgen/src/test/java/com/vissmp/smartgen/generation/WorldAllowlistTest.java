package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class WorldAllowlistTest {
    @Test void emptyAllowlistAllowsEveryNamedWorld() {
        assertTrue(WorldAllowlist.isAllowed(List.of(), "world"));
    }

    @Test void matchesWorldNamesWithoutCaseSensitivity() {
        assertTrue(WorldAllowlist.isAllowed(List.of("World", "WORLD_NETHER"), "world"));
        assertTrue(WorldAllowlist.isAllowed(List.of("World", "WORLD_NETHER"), "world_nether"));
    }

    @Test void trimsWhitespaceAroundConfiguredAndRequestedWorldNames() {
        assertTrue(WorldAllowlist.isAllowed(List.of(" world ", " WORLD_NETHER "), "world"));
        assertTrue(WorldAllowlist.isAllowed(List.of("world"), " world "));
    }

    @Test void rejectsWorldsOutsideConfiguredAllowlist() {
        assertFalse(WorldAllowlist.isAllowed(List.of("world"), "world_nether"));
    }

    @Test void rejectsMissingWorldNames() {
        assertFalse(WorldAllowlist.isAllowed(List.of(), null));
        assertFalse(WorldAllowlist.isAllowed(List.of(), " "));
    }

    @Test void ignoresBlankEntriesInConfiguredAllowlist() {
        assertFalse(WorldAllowlist.isAllowed(List.of(" ", "\t"), "world_nether"));
    }
}
