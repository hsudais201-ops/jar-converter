package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SceneEffectPolicyTest {
    @Test
    void sensoryOptOutSuppressesSceneEffectsWithoutDisablingSceneFlow() {
        assertTrue(SceneEffectPolicy.allowsSceneEffects(false));
        assertFalse(SceneEffectPolicy.allowsSceneEffects(true));
    }

    @Test
    void preservesConfiguredDurationInsideSafeBounds() {
        assertEquals(12, SceneEffectPolicy.boundedBlindnessTicks(12));
        assertEquals(1, SceneEffectPolicy.boundedBlindnessTicks(1));
        assertEquals(40, SceneEffectPolicy.boundedBlindnessTicks(40));
    }

    @Test
    void clampsTooShortAndTooLongDurations() {
        assertEquals(1, SceneEffectPolicy.boundedBlindnessTicks(0));
        assertEquals(1, SceneEffectPolicy.boundedBlindnessTicks(-500));
        assertEquals(40, SceneEffectPolicy.boundedBlindnessTicks(41));
        assertEquals(40, SceneEffectPolicy.boundedBlindnessTicks(Integer.MAX_VALUE));
    }
}
