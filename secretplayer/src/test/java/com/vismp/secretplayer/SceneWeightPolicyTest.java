package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class SceneWeightPolicyTest {
    private PhantomScene scene(String id) {
        return new PhantomScene(id, List.of(new PhantomScene.Step(PhantomScene.Action.VANISH, 0, null)));
    }

    @Test
    void avoidsRecentlyPlayedCustomSceneWhenAlternativeExists() {
        var scenes = Map.of("alpha", scene("alpha"), "bravo", scene("bravo"));
        for (int i = 0; i < 50; i++) {
            assertEquals("bravo", SceneWeightPolicy.choose(scenes, Map.of(), List.of("alpha"), new Random(i)).id());
        }
    }

    @Test
    void fallsBackToRecentScenesWhenEverySceneWasUsed() {
        var scenes = Map.of("alpha", scene("alpha"), "bravo", scene("bravo"));
        assertNotNull(SceneWeightPolicy.choose(scenes, Map.of(), List.of("alpha", "bravo"), new Random(1)));
    }

    @Test
    void respectsConfiguredWeights() {
        var scenes = Map.of("alpha", scene("alpha"), "bravo", scene("bravo"));
        int alpha = 0;
        for (int i = 0; i < 1_000; i++) {
            if (SceneWeightPolicy.choose(scenes, Map.of("alpha", 100, "bravo", 1), List.of(), new Random(i))
                    .id().equals("alpha")) alpha++;
        }
        assertTrue(alpha > 950);
    }

    @Test
    void boundsWeightsAndDefaultsMissingValues() {
        assertEquals(1, SceneWeightPolicy.boundedWeight(null));
        assertEquals(1, SceneWeightPolicy.boundedWeight(-5));
        assertEquals(100, SceneWeightPolicy.boundedWeight(500));
    }
}
