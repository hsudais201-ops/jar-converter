package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StalkTargetRegistryTest {
    @Test
    void calmCanIdentifyOnlyPhantomsStalkingTheSelectedPlayer() {
        StalkTargetRegistry registry = new StalkTargetRegistry();
        UUID firstPlayer = UUID.randomUUID();
        UUID secondPlayer = UUID.randomUUID();

        registry.track("PhantomOne", firstPlayer);
        registry.track("PhantomTwo", secondPlayer);
        registry.track("PhantomThree", firstPlayer);

        assertEquals(java.util.Set.of("phantomone", "phantomthree"), registry.matching(firstPlayer));
        assertEquals(java.util.Set.of("phantomtwo"), registry.matching(secondPlayer));
    }

    @Test
    void clearingOnePhantomDoesNotClearOtherTargets() {
        StalkTargetRegistry registry = new StalkTargetRegistry();
        UUID target = UUID.randomUUID();
        registry.track("PhantomOne", target);
        registry.track("PhantomTwo", target);

        registry.clear("PHANTOMONE");

        assertEquals(java.util.Set.of("phantomtwo"), registry.matching(target));
    }

    @Test
    void targetOfReturnsCurrentTargetAndNullAfterClear() {
        StalkTargetRegistry registry = new StalkTargetRegistry();
        UUID target = UUID.randomUUID();
        registry.track("Watcher", target);
        assertEquals(target, registry.targetOf("WATCHER"));
        registry.clear("watcher");
        assertNull(registry.targetOf("watcher"));
    }

    @Test
    void clearAllRemovesEveryStalkingTarget() {
        StalkTargetRegistry registry = new StalkTargetRegistry();
        UUID target = UUID.randomUUID();
        registry.track("PhantomOne", target);
        registry.clearAll();
        assertTrue(registry.matching(target).isEmpty());
    }
}
