package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class EncounterIntelligencePolicyTest {
    @Test void noGazeAndNoHistoryLeavesBasePolicyAlone() {
        assertNull(EncounterIntelligencePolicy.sceneOverride(false, 0, List.of(), new Random(1)));
    }
    @Test void watchedPlayersGetQuietScenesAndAvoidRecentChoice() {
        for (int i = 0; i < 50; i++) {
            assertEquals("doorstep", EncounterIntelligencePolicy.sceneOverride(
                    true, 0, List.of("watcher"), new Random(i)));
        }
    }
    @Test void repeatedEncountersMoveTowardQuietPool() {
        for (int i = 0; i < 50; i++) {
            assertTrue(List.of("watcher", "doorstep").contains(
                    EncounterIntelligencePolicy.sceneOverride(false, 2, List.of(), new Random(i))));
        }
    }
    @Test void familiarityIsCappedAndCooldownScales() {
        assertEquals(3, EncounterIntelligencePolicy.nextLevel(3));
        assertEquals(1.0, EncounterIntelligencePolicy.cooldownMultiplier(0));
        assertEquals(1.2, EncounterIntelligencePolicy.cooldownMultiplier(1));
        assertEquals(1.5, EncounterIntelligencePolicy.cooldownMultiplier(2));
        assertEquals(2.0, EncounterIntelligencePolicy.cooldownMultiplier(3));
    }
    @Test void familiarityDecaysInWholeIntervalsAndNeverBelowZero() {
        assertEquals(2, EncounterIntelligencePolicy.decayedLevel(3, 1_000, 11_000, 5_000));
        assertEquals(0, EncounterIntelligencePolicy.decayedLevel(1, 1_000, 100_000, 5_000));
        assertEquals(3, EncounterIntelligencePolicy.decayedLevel(3, 5_000, 4_000, 5_000));
    }
    @Test void invalidValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> EncounterIntelligencePolicy.nextLevel(4));
        assertThrows(IllegalArgumentException.class, () -> EncounterIntelligencePolicy.decayedLevel(1, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> EncounterIntelligencePolicy.sceneOverride(false, 0, List.of(), null));
    }
}
