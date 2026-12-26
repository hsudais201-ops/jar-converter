package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PhantomTargetRegistryTest {
    @Test
    void findsAllBehavioursAssignedToDisconnectingPlayer() {
        PhantomTargetRegistry registry = new PhantomTargetRegistry();
        UUID target = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        registry.track("Watcher", target);
        registry.track("Follower", target);
        registry.track("Other", other);
        assertEquals(java.util.Set.of("watcher", "follower"), registry.matching(target));
    }

    @Test
    void replacingTargetAndClearingAreCaseInsensitive() {
        PhantomTargetRegistry registry = new PhantomTargetRegistry();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        registry.track("Watcher", first);
        registry.track("WATCHER", second);
        assertTrue(registry.matching(first).isEmpty());
        assertEquals(java.util.Set.of("watcher"), registry.matching(second));
        registry.clear("wAtChEr");
        assertTrue(registry.matching(second).isEmpty());
    }

    @Test
    void clearAllRemovesEveryTarget() {
        PhantomTargetRegistry registry = new PhantomTargetRegistry();
        registry.track("One", UUID.randomUUID());
        registry.track("Two", UUID.randomUUID());
        registry.clearAll();
        assertTrue(registry.matching(UUID.randomUUID()).isEmpty());
    }
}
