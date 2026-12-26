package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PlayerEnvironmentPolicyTest {
    @Test
    void classifiesUnloadedChunkAsUnknown() {
        assertEquals(PlayerEnvironmentPolicy.Environment.UNKNOWN,
                PlayerEnvironmentPolicy.classify(false, 50, 8));
    }

    @Test
    void classifiesSurfaceAsOutdoors() {
        assertEquals(PlayerEnvironmentPolicy.Environment.OUTDOORS,
                PlayerEnvironmentPolicy.classify(true, 0, 8));
        assertEquals(PlayerEnvironmentPolicy.Environment.OUTDOORS,
                PlayerEnvironmentPolicy.classify(true, -2, 8));
    }

    @Test
    void classifiesShallowCoverAsSheltered() {
        assertEquals(PlayerEnvironmentPolicy.Environment.SHELTERED,
                PlayerEnvironmentPolicy.classify(true, 7, 8));
    }

    @Test
    void classifiesDeepBelowSurfaceAsUnderground() {
        assertEquals(PlayerEnvironmentPolicy.Environment.UNDERGROUND,
                PlayerEnvironmentPolicy.classify(true, 8, 8));
    }

    @Test
    void rejectsInvalidThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> PlayerEnvironmentPolicy.classify(true, 0, 0));
    }

    @Test
    void choosesScenesThatFitEnvironment() {
        assertEquals(List.of("watcher", "visitor"),
                PlayerEnvironmentPolicy.preferredScenes(PlayerEnvironmentPolicy.Environment.OUTDOORS));
        assertEquals(List.of("knocker", "doorstep", "visitor"),
                PlayerEnvironmentPolicy.preferredScenes(PlayerEnvironmentPolicy.Environment.SHELTERED));
        assertEquals(List.of("visitor_twice", "knocker", "watcher"),
                PlayerEnvironmentPolicy.preferredScenes(PlayerEnvironmentPolicy.Environment.UNDERGROUND));
    }

    @Test
    void avoidsRecentEnvironmentalScenes() {
        for (int i = 0; i < 100; i++) {
            assertEquals("visitor",
                    PlayerEnvironmentPolicy.chooseSceneId(PlayerEnvironmentPolicy.Environment.OUTDOORS,
                            PlayerIsolationPolicy.Context.ALONE, PlayerActivityPolicy.Activity.MINING,
                            List.of("watcher"), new Random(i)));
        }
    }

    @Test
    void unknownEnvironmentFallsBackToIsolationAndActivityPolicy() {
        String expected = PlayerIsolationPolicy.chooseSceneId(PlayerIsolationPolicy.Context.GROUPED,
                PlayerActivityPolicy.Activity.IDLE, List.of(), new Random(42));
        String actual = PlayerEnvironmentPolicy.chooseSceneId(PlayerEnvironmentPolicy.Environment.UNKNOWN,
                PlayerIsolationPolicy.Context.GROUPED, PlayerActivityPolicy.Activity.IDLE,
                List.of(), new Random(42));
        assertEquals(expected, actual);
    }
}
