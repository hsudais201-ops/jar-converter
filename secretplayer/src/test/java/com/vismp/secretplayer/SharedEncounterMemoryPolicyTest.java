package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.LinkedHashMap;
import static org.junit.jupiter.api.Assertions.*;

class SharedEncounterMemoryPolicyTest {
    private static final long TTL = 1_000L;

    @Test void recentlyExposedSectorIsAvoidedWhenAnOlderSectorExists() {
        LinkedHashMap<Integer, Long> memory = new LinkedHashMap<>();
        memory.put(2, 100L);
        memory.put(5, 900L);
        int selected = SharedEncounterMemoryPolicy.chooseSector(memory, 950L, TTL, 1L, 0);
        assertNotEquals(5, selected);
    }

    @Test void expiredMemoryDoesNotInfluenceSelection() {
        LinkedHashMap<Integer, Long> memory = new LinkedHashMap<>();
        memory.put(3, 10L);
        int selected = SharedEncounterMemoryPolicy.chooseSector(memory, 2_000L, TTL, 1L, 0);
        assertEquals(0, memory.size());
        assertTrue(selected >= 0 && selected <= 7);
    }

    @Test void rememberingRefreshesSectorAndBoundsCapacity() {
        LinkedHashMap<Integer, Long> memory = new LinkedHashMap<>();
        for (int i = 0; i < 8; i++) SharedEncounterMemoryPolicy.remember(memory, i, 100L + i, TTL, 8);
        SharedEncounterMemoryPolicy.remember(memory, 0, 200L, TTL, 8);
        SharedEncounterMemoryPolicy.remember(memory, 1, 201L, TTL, 8);
        assertEquals(8, memory.size());
        assertFalse(memory.containsKey(2));
        assertEquals(200L, memory.get(0));
    }

    @Test void selectionIsDeterministicForSameMemoryAndRole() {
        LinkedHashMap<Integer, Long> memory = new LinkedHashMap<>();
        memory.put(1, 10L);
        memory.put(4, 20L);
        assertEquals(SharedEncounterMemoryPolicy.chooseSector(memory, 30L, TTL, 77L, 2),
                SharedEncounterMemoryPolicy.chooseSector(memory, 30L, TTL, 77L, 2));
    }

    @Test void differentRolesCanResolveTiesDifferently() {
        LinkedHashMap<Integer, Long> memory = new LinkedHashMap<>();
        boolean foundDifference = false;
        for (long seed = 0; seed < 20 && !foundDifference; seed++) {
            int first = SharedEncounterMemoryPolicy.chooseSector(memory, 1L, TTL, seed, 0);
            int second = SharedEncounterMemoryPolicy.chooseSector(memory, 1L, TTL, seed, 1);
            foundDifference = first != second;
        }
        assertTrue(foundDifference);
    }

    @Test void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> SharedEncounterMemoryPolicy.remember(null, 1, 1L, TTL, 8));
        assertThrows(IllegalArgumentException.class,
                () -> SharedEncounterMemoryPolicy.remember(new LinkedHashMap<>(), 8, 1L, TTL, 8));
        assertThrows(IllegalArgumentException.class,
                () -> SharedEncounterMemoryPolicy.chooseSector(null, 1L, TTL, 1L, 0));
    }
}
