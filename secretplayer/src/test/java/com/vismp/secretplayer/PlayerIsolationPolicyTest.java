package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PlayerIsolationPolicyTest {
    @Test
    void classifiesAloneAndGroupedUsingConfiguredThreshold() {
        assertEquals(PlayerIsolationPolicy.Context.ALONE, PlayerIsolationPolicy.classify(0, 1));
        assertEquals(PlayerIsolationPolicy.Context.ALONE, PlayerIsolationPolicy.classify(1, 2));
        assertEquals(PlayerIsolationPolicy.Context.GROUPED, PlayerIsolationPolicy.classify(2, 2));
    }

    @Test
    void rejectsInvalidCountsAndThresholds() {
        assertThrows(IllegalArgumentException.class, () -> PlayerIsolationPolicy.classify(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> PlayerIsolationPolicy.classify(0, 0));
    }

    @Test
    void groupedPlayersReceiveQuieterScenePool() {
        assertEquals(List.of("watcher", "visitor"),
                PlayerIsolationPolicy.preferredScenes(PlayerIsolationPolicy.Context.GROUPED,
                        PlayerActivityPolicy.Activity.MINING));
    }

    @Test
    void alonePlayersKeepActivityMatchedScenePool() {
        assertEquals(PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.MINING),
                PlayerIsolationPolicy.preferredScenes(PlayerIsolationPolicy.Context.ALONE,
                        PlayerActivityPolicy.Activity.MINING));
    }

    @Test
    void groupedSceneSelectionAvoidsRecentScenes() {
        for (int i = 0; i < 100; i++) {
            String selected = PlayerIsolationPolicy.chooseSceneId(PlayerIsolationPolicy.Context.GROUPED,
                    PlayerActivityPolicy.Activity.IDLE, List.of("watcher"), new Random(i));
            assertEquals("visitor", selected);
        }
    }

    @Test
    void allRecentScenesFallBackToAnyBuiltInScene() {
        String selected = PlayerIsolationPolicy.chooseSceneId(PlayerIsolationPolicy.Context.GROUPED,
                PlayerActivityPolicy.Activity.IDLE, PhantomScene.builtIns().keySet(), new Random(4));
        assertTrue(PlayerIsolationPolicy.preferredScenes(PlayerIsolationPolicy.Context.GROUPED,
                PlayerActivityPolicy.Activity.IDLE).contains(selected));
    }
}
