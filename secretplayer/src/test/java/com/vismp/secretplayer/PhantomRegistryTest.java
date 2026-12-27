package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PhantomRegistryTest {
    @Test
    void acceptsValidUniquePhantomName() {
        PhantomRegistry registry = new PhantomRegistry(10);
        assertEquals(PhantomRegistry.AddResult.ADDED, registry.add("SleepyyHedd", Set.of(), Set.of()));
        assertTrue(registry.contains("sleepyyhedd"));
    }

    @Test
    void rejectsInvalidMinecraftNames() {
        PhantomRegistry registry = new PhantomRegistry(10);
        assertEquals(PhantomRegistry.AddResult.INVALID_NAME, registry.add("ab", Set.of(), Set.of()));
        assertEquals(PhantomRegistry.AddResult.INVALID_NAME, registry.add("name with spaces", Set.of(), Set.of()));
        assertEquals(PhantomRegistry.AddResult.INVALID_NAME, registry.add("name-too-long-123", Set.of(), Set.of()));
    }

    @Test
    void rejectsNamesOfCurrentAndFormerPlayersCaseInsensitively() {
        PhantomRegistry registry = new PhantomRegistry(10);
        registry.recordJoined("RealPlayer");
        assertEquals(PhantomRegistry.AddResult.REAL_PLAYER_NAME, registry.add("realplayer", Set.of(), Set.of()));
        assertEquals(PhantomRegistry.AddResult.REAL_PLAYER_NAME, registry.add("AnotherPlayer", Set.of("anotherplayer"), Set.of()));
    }

    @Test
    void rejectsCommandNameCollisionsCaseInsensitively() {
        PhantomRegistry registry = new PhantomRegistry(10);
        assertEquals(PhantomRegistry.AddResult.COMMAND_COLLISION, registry.add("Essentials", Set.of(), Set.of("essentials")));
    }

    @Test
    void rejectsDuplicateAndEnforcesConfiguredLimit() {
        PhantomRegistry registry = new PhantomRegistry(1);
        assertEquals(PhantomRegistry.AddResult.ADDED, registry.add("PhantomOne", Set.of(), Set.of()));
        assertEquals(PhantomRegistry.AddResult.ALREADY_PHANTOM, registry.add("phantomone", Set.of(), Set.of()));
        assertEquals(PhantomRegistry.AddResult.LIMIT_REACHED, registry.add("PhantomTwo", Set.of(), Set.of()));
    }

    @Test
    void removesPhantomsWithoutErasingRealPlayerHistory() {
        PhantomRegistry registry = new PhantomRegistry(2);
        registry.recordJoined("FormerPlayer");
        registry.add("GhostName", Set.of(), Set.of());
        assertTrue(registry.remove("ghostname"));
        assertFalse(registry.contains("GhostName"));
        assertTrue(registry.everJoinedNames().contains("formerplayer"));
    }

    @Test
    void loadingPersistedNamesDoesNotExceedConfiguredLimit() {
        PhantomRegistry registry = new PhantomRegistry(2);
        registry.loadPhantoms(java.util.List.of("OneGhost", "TwoGhost", "ThreeGhost", "oneghost"));
        assertEquals(Set.of("OneGhost", "TwoGhost"), registry.names());
        assertEquals(PhantomRegistry.AddResult.LIMIT_REACHED,
                registry.add("FourthGhost", Set.of(), Set.of()));
    }

    @Test
    void rejectsInvalidLimits() {
        assertThrows(IllegalArgumentException.class, () -> new PhantomRegistry(0));
        assertThrows(IllegalArgumentException.class, () -> new PhantomRegistry(101));
    }
}
