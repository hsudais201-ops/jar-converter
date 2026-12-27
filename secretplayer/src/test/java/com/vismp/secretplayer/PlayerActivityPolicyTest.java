package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.List;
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
        assertEquals(List.of("knocker", "visitor_twice"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.MINING));
    }

    @Test
    void restingPrefersQuietScenes() {
        assertEquals(List.of("watcher", "doorstep"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.RESTING));
    }

    @Test
    void sleepingAndRestingPreferQuietScenes() {
        assertEquals(List.of("watcher", "whisper", "late_arrival", "doorstep"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.SLEEPING));
        assertEquals(List.of("watcher", "doorstep"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.RESTING));
    }

    @Test
    void eatingPrefersSubtleScenes() {
        assertEquals(List.of("visitor", "watcher"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.EATING));
    }

    @Test
    void openingContainersPrefersKnockingScenes() {
        assertEquals(List.of("knocker", "visitor_twice"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.USING_CONTAINER));
    }

    @Test
    void exploringAndTravellingCanReceiveFootstepsScene() {
        assertTrue(PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.EXPLORING)
                .contains("footsteps"));
        assertTrue(PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.TRAVELLING)
                .contains("footsteps"));
    }

    @Test
    void travellingUsesDistantObservationScenes() {
        assertEquals(List.of("watcher", "visitor", "footsteps"),
                PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.TRAVELLING));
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
    void avoidsRecentSceneWhenAnotherPreferredSceneExists() {
        for (int i = 0; i < 100; i++) {
            String id = PlayerActivityPolicy.chooseSceneId(PlayerActivityPolicy.Activity.MINING,
                    List.of("knocker"), new Random(i));
            assertEquals("visitor_twice", id);
        }
    }

    @Test
    void fallsBackToNonRecentBuiltInsWhenAllPreferredScenesWereRecent() {
        for (int i = 0; i < 100; i++) {
            String id = PlayerActivityPolicy.chooseSceneId(PlayerActivityPolicy.Activity.MINING,
                    List.of("knocker", "visitor_twice"), new Random(i));
            assertTrue(PhantomScene.builtIns().containsKey(id));
            assertFalse(List.of("knocker", "visitor_twice").contains(id));
        }
    }

    @Test
    void allScenesRecentFallsBackToPreferredPool() {
        String id = PlayerActivityPolicy.chooseSceneId(PlayerActivityPolicy.Activity.IDLE,
                PhantomScene.builtIns().keySet(), new Random(1));
        assertTrue(PlayerActivityPolicy.preferredScenes(PlayerActivityPolicy.Activity.IDLE).contains(id));
    }

    @Test
    void requiresRandomSource() {
        assertThrows(IllegalArgumentException.class,
                () -> PlayerActivityPolicy.chooseSceneId(PlayerActivityPolicy.Activity.IDLE, List.of(), null));
    }
}
