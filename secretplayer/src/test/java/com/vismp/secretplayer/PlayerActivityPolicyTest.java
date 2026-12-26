package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PlayerActivityPolicyTest {
    @Test
    void eachActivityHasOnlyRegisteredBuiltInScenes() {
        for (PlayerActivityPolicy.Activity activity : PlayerActivityPolicy.Activity.values()) {
            assertFalse(PlayerActivityPolicy.preferredScenes(activity).isEmpty());
            for (String id : PlayerActivityPolicy.preferredScenes(activity)) {
                assertTrue(PhantomScene.builtIns().containsKey(id), "Unknown scene: " + id);
            }
        }
    }

    @Test
    void miningPrefersKnockingScenes() {
        assertEquals(java.util.List.of("knocker", "visitor_twice"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.MINING));
    }

    @Test
    void restingPrefersQuietScenes() {
        assertEquals(java.util.List.of("watcher", "doorstep"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.RESTING));
    }

    @Test
    void nullActivityFallsBackToIdleAndSelectionIsInRange() {
        assertEquals(PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.IDLE),
                PlayerActivityPolicy.preferredScenes(null));
        for (int i = 0; i < 100; i++) {
            String id = PlayerActivityPolicy.chooseSceneId(PlayerActivityPolicy.Activity.BUILDING, new Random(i));
            assertTrue(PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.BUILDING).contains(id));
        }
    }

    @Test
    void requiresRandomSource() {
        assertThrows(IllegalArgumentException.class,
                () -> PlayerActivityPolicy.chooseSceneId(PlayerActivityPolicy.Activity.IDLE, null));
    }
}
