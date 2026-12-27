package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TargetLifecyclePolicyTest {
    @Test
    void collectsFollowStalkAndSceneBehavioursForOneTarget() {
        assertEquals(Set.of("watcher", "follower", "knocker"),
                TargetLifecyclePolicy.collectAssigned(
                        Set.of("watcher", "follower"), Set.of("watcher", "knocker")));
    }

    @Test
    void handlesTargetsWithOnlyScenesOrNoBehaviours() {
        assertEquals(Set.of("visitor"),
                TargetLifecyclePolicy.collectAssigned(Set.of(), Set.of("visitor")));
        assertTrue(TargetLifecyclePolicy.collectAssigned(Set.of(), Set.of()).isEmpty());
    }
}
