package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EncounterResetPolicyTest {
    @Test void abandonmentThresholdIsAppliedAtAndAboveBoundary() {
        assertFalse(EncounterResetPolicy.shouldAbandon(1, 3));
        assertFalse(EncounterResetPolicy.shouldAbandon(2, 3));
        assertTrue(EncounterResetPolicy.shouldAbandon(3, 3));
        assertTrue(EncounterResetPolicy.shouldAbandon(8, 3));
    }

    @Test void delayIsDeterministicAndUsesTenTickUpdates() {
        int delay = EncounterResetPolicy.abandonmentUpdates(1234L, 3, 8, 16);
        assertEquals(delay, EncounterResetPolicy.abandonmentUpdates(1234L, 3, 8, 16));
        assertTrue(delay >= 16 && delay <= 32);
    }

    @Test void delayChangesAcrossEncounterSeeds() {
        assertNotEquals(EncounterResetPolicy.abandonmentUpdates(1L, 3, 8, 16),
                EncounterResetPolicy.abandonmentUpdates(2L, 3, 8, 16));
    }

    @Test void rejectsInvalidBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> EncounterResetPolicy.abandonmentUpdates(1L, 0, 8, 16));
        assertThrows(IllegalArgumentException.class,
                () -> EncounterResetPolicy.abandonmentUpdates(1L, 1, 10, 9));
        assertThrows(IllegalArgumentException.class,
                () -> EncounterResetPolicy.abandonmentUpdates(1L, 1, 1, 121));
        assertThrows(IllegalArgumentException.class,
                () -> EncounterResetPolicy.shouldAbandon(-1, 3));
    }
}
