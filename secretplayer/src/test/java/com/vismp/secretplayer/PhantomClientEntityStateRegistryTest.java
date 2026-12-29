package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PhantomClientEntityStateRegistryTest {
    private static final UUID VIEWER_A = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID VIEWER_B = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PHANTOM = UUID.fromString("00000000-0000-0000-0000-000000000010");
    private static final UUID OTHER_PHANTOM = UUID.fromString("00000000-0000-0000-0000-000000000011");

    private static PhantomClientEntityPose pose(double x) {
        return new PhantomClientEntityPose("world", x, 64, 0, 0, 0, 0);
    }

    @Test
    void spawnAllocatesViewerScopedNegativeIdAndStoresInitialPose() {
        var registry = new PhantomClientEntityStateRegistry();
        var spawned = registry.spawn(VIEWER_A, PHANTOM, pose(1));

        assertTrue(spawned.entityId() < 0);
        assertEquals(pose(1), spawned.pose());
        assertEquals(pose(1), registry.pose(VIEWER_A, PHANTOM).orElseThrow());
        assertEquals(1, registry.trackedCount(VIEWER_A));
    }

    @Test
    void duplicateSpawnForSameViewerAndPhantomIsRejected() {
        var registry = new PhantomClientEntityStateRegistry();
        registry.spawn(VIEWER_A, PHANTOM, pose(1));

        assertThrows(IllegalStateException.class,
                () -> registry.spawn(VIEWER_A, PHANTOM, pose(2)));
        assertEquals(1, registry.trackedCount(VIEWER_A));
    }

    @Test
    void updateReturnsPacketPlanAndAdvancesPose() {
        var registry = new PhantomClientEntityStateRegistry();
        int id = registry.spawn(VIEWER_A, PHANTOM, pose(1)).entityId();

        var result = registry.update(VIEWER_A, PHANTOM, pose(1.25)).orElseThrow();

        assertEquals(id, result.entityId());
        assertEquals(1024, result.update().relativeMove().orElseThrow().deltaX());
        assertEquals(pose(1.25), registry.pose(VIEWER_A, PHANTOM).orElseThrow());
    }

    @Test
    void updateOfUnspawnedEntityIsEmpty() {
        var registry = new PhantomClientEntityStateRegistry();
        assertTrue(registry.update(VIEWER_A, PHANTOM, pose(2)).isEmpty());
    }

    @Test
    void destroyReturnsIdAndIsIdempotent() {
        var registry = new PhantomClientEntityStateRegistry();
        int id = registry.spawn(VIEWER_A, PHANTOM, pose(1)).entityId();

        assertEquals(id, registry.destroy(VIEWER_A, PHANTOM).orElseThrow());
        assertTrue(registry.destroy(VIEWER_A, PHANTOM).isEmpty());
        assertTrue(registry.pose(VIEWER_A, PHANTOM).isEmpty());
        assertEquals(0, registry.trackedCount(VIEWER_A));
    }

    @Test
    void viewerCleanupDoesNotAffectOtherViewers() {
        var registry = new PhantomClientEntityStateRegistry();
        int first = registry.spawn(VIEWER_A, PHANTOM, pose(1)).entityId();
        int second = registry.spawn(VIEWER_B, PHANTOM, pose(2)).entityId();

        var removed = registry.destroyViewer(VIEWER_A);

        assertEquals(first, removed.get(PHANTOM));
        assertTrue(registry.pose(VIEWER_A, PHANTOM).isEmpty());
        assertEquals(pose(2), registry.pose(VIEWER_B, PHANTOM).orElseThrow());
        assertEquals(second, registry.destroy(VIEWER_B, PHANTOM).orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> removed.put(OTHER_PHANTOM, -99));
    }

    @Test
    void phantomCleanupReturnsIdsForEveryViewer() {
        var registry = new PhantomClientEntityStateRegistry();
        int first = registry.spawn(VIEWER_A, PHANTOM, pose(1)).entityId();
        int second = registry.spawn(VIEWER_B, PHANTOM, pose(2)).entityId();
        registry.spawn(VIEWER_A, OTHER_PHANTOM, pose(3));

        var removed = registry.destroyPhantom(PHANTOM);

        assertEquals(first, removed.get(VIEWER_A));
        assertEquals(second, removed.get(VIEWER_B));
        assertTrue(registry.pose(VIEWER_A, PHANTOM).isEmpty());
        assertEquals(pose(3), registry.pose(VIEWER_A, OTHER_PHANTOM).orElseThrow());
    }

    @Test
    void clearReturnsImmutableSnapshotAndClearsPoses() {
        var registry = new PhantomClientEntityStateRegistry();
        int first = registry.spawn(VIEWER_A, PHANTOM, pose(1)).entityId();
        registry.spawn(VIEWER_B, OTHER_PHANTOM, pose(2));

        var snapshot = registry.clearAndSnapshot();

        assertEquals(first, snapshot.get(VIEWER_A).get(PHANTOM));
        assertTrue(registry.pose(VIEWER_A, PHANTOM).isEmpty());
        assertEquals(0, registry.trackedCount(VIEWER_B));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.put(VIEWER_A, java.util.Map.of()));
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.get(VIEWER_A).put(OTHER_PHANTOM, -99));
    }
    @Test
    void samePhantomUsesDifferentEntityIdsForDifferentViewers() {
        var registry = new PhantomClientEntityStateRegistry();
        int first = registry.spawn(VIEWER_A, PHANTOM, pose(1)).entityId();
        int second = registry.spawn(VIEWER_B, PHANTOM, pose(1)).entityId();

        assertNotEquals(first, second);
        assertTrue(first < 0);
        assertTrue(second < 0);
    }

    @Test
    void rotationOnlyUpdateDoesNotInventPositionMovement() {
        var registry = new PhantomClientEntityStateRegistry();
        registry.spawn(VIEWER_A, PHANTOM, pose(1));
        var rotated = new PhantomClientEntityPose("world", 1, 64, 0, 90, 0, 90);

        var update = registry.update(VIEWER_A, PHANTOM, rotated).orElseThrow().update();

        assertTrue(update.bodyRotationChanged());
        assertTrue(update.headRotationChanged());
        assertTrue(update.relativeMove().isEmpty());
        assertFalse(update.teleport());
    }

}
