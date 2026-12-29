package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PhantomClientEntityRegistryTest {
    private final UUID viewerA = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID viewerB = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final UUID phantomA = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private final UUID phantomB = UUID.fromString("10000000-0000-0000-0000-000000000002");

    @Test
    void repeatedTrackingReturnsStableIdForSameViewerAndPhantom() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int first = registry.track(viewerA, phantomA);
        assertEquals(first, registry.track(viewerA, phantomA));
        assertEquals(first, registry.entityId(viewerA, phantomA).orElseThrow());
        assertEquals(1, registry.trackedCount(viewerA));
    }

    @Test
    void allocatesNegativeDistinctIdsAcrossViewersAndPhantoms() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int first = registry.track(viewerA, phantomA);
        int second = registry.track(viewerA, phantomB);
        int third = registry.track(viewerB, phantomA);

        assertTrue(first < 0);
        assertTrue(second < 0);
        assertTrue(third < 0);
        assertEquals(3, java.util.Set.of(first, second, third).size());
    }

    @Test
    void untrackIsIdempotentAndDoesNotRecycleEntityIds() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int first = registry.track(viewerA, phantomA);

        assertEquals(first, registry.untrack(viewerA, phantomA).orElseThrow());
        assertTrue(registry.untrack(viewerA, phantomA).isEmpty());
        int next = registry.track(viewerA, phantomB);
        assertNotEquals(first, next);
        assertTrue(registry.entityId(viewerA, phantomA).isEmpty());
    }

    @Test
    void disconnectCleanupOnlyRemovesThatViewersEntities() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int a = registry.track(viewerA, phantomA);
        int b = registry.track(viewerB, phantomA);

        assertEquals(java.util.Map.of(phantomA, a), registry.untrackViewer(viewerA));
        assertTrue(registry.entityId(viewerA, phantomA).isEmpty());
        assertEquals(b, registry.entityId(viewerB, phantomA).orElseThrow());
        assertEquals(1, registry.viewerCount());
    }

    @Test
    void disconnectSnapshotIsImmutableAndDoesNotAffectOtherViewers() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int removedId = registry.track(viewerA, phantomA);
        int retainedId = registry.track(viewerB, phantomA);

        var removed = registry.untrackViewer(viewerA);

        assertEquals(java.util.Map.of(phantomA, removedId), removed);
        assertThrows(UnsupportedOperationException.class,
                () -> removed.put(phantomB, -99));
        assertTrue(registry.untrackViewer(viewerA).isEmpty());
        assertEquals(retainedId, registry.entityId(viewerB, phantomA).orElseThrow());
        assertEquals(1, registry.viewerCount());
    }

    @Test
    void clearRemovesMappingsButKeepsAllocatorMonotonic() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int first = registry.track(viewerA, phantomA);
        registry.clear();
        int next = registry.track(viewerA, phantomA);

        assertTrue(registry.entityId(viewerA, phantomA).isPresent());
        assertNotEquals(first, next);
        assertEquals(1, registry.viewerCount());
    }

    @Test
    void clearAndSnapshotReturnsImmutablePerViewerIdsAndEmptiesRegistry() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int viewerAId = registry.track(viewerA, phantomA);
        int viewerBId = registry.track(viewerB, phantomB);

        var snapshot = registry.clearAndSnapshot();

        assertEquals(java.util.Map.of(
                viewerA, java.util.Map.of(phantomA, viewerAId),
                viewerB, java.util.Map.of(phantomB, viewerBId)), snapshot);
        assertEquals(0, registry.viewerCount());
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.put(UUID.randomUUID(), java.util.Map.of()));
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.get(viewerA).put(phantomB, -100));
        int next = registry.track(viewerA, phantomA);
        assertNotEquals(viewerAId, next, "cleared IDs must remain retired");
    }

    @Test
    void concurrentTrackingNeverAllocatesDuplicateIds() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        java.util.Set<Integer> allocated = java.util.concurrent.ConcurrentHashMap.newKeySet();

        java.util.stream.IntStream.range(0, 2_000).parallel().forEach(index -> {
            UUID phantom = UUID.nameUUIDFromBytes(
                    ("parallel-phantom-" + index).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            allocated.add(registry.track(viewerA, phantom));
        });

        assertEquals(2_000, allocated.size());
        assertEquals(2_000, registry.trackedCount(viewerA));
        assertTrue(allocated.stream().allMatch(id -> id < 0));
    }

    @Test
    void allocatesIntegerMinimumOnceThenFailsWithoutWrapping() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry(Integer.MIN_VALUE);
        assertEquals(Integer.MIN_VALUE, registry.track(viewerA, phantomA));
        assertThrows(IllegalStateException.class, () -> registry.track(viewerA, phantomB));
        assertTrue(registry.entityId(viewerA, phantomA).isPresent());
        assertTrue(registry.entityId(viewerA, phantomB).isEmpty());
        assertEquals(1, registry.viewerCount(),
                "failed allocation must not create an empty viewer registry");
        assertEquals(1, registry.trackedCount(viewerA));
    }

    @Test
    void rejectsInvalidInitialAllocatorValues() {
        assertThrows(IllegalArgumentException.class, () -> new PhantomClientEntityRegistry(0));
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomClientEntityRegistry((long) Integer.MIN_VALUE - 1));
    }

    @Test
    void untrackPhantomRemovesItFromEveryViewerWithoutTouchingOtherPhantoms() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        int viewerAId = registry.track(viewerA, phantomA);
        int viewerBId = registry.track(viewerB, phantomA);
        int unrelatedId = registry.track(viewerB, phantomB);

        assertEquals(java.util.Map.of(viewerA, viewerAId, viewerB, viewerBId),
                registry.untrackPhantom(phantomA));
        assertTrue(registry.entityId(viewerA, phantomA).isEmpty());
        assertTrue(registry.entityId(viewerB, phantomA).isEmpty());
        assertEquals(unrelatedId, registry.entityId(viewerB, phantomB).orElseThrow());
        assertEquals(1, registry.viewerCount());
        assertEquals(1, registry.trackedCount(viewerB));
    }

    @Test
    void untrackPhantomReturnsImmutableSnapshotAndIsIdempotent() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        registry.track(viewerA, phantomA);

        var removed = registry.untrackPhantom(phantomA);
        assertThrows(UnsupportedOperationException.class,
                () -> removed.put(viewerB, -99));
        assertTrue(registry.untrackPhantom(phantomA).isEmpty());
        assertEquals(0, registry.viewerCount());
    }

    @Test
    void rejectsNullIdentityParts() {
        PhantomClientEntityRegistry registry = new PhantomClientEntityRegistry();
        assertThrows(NullPointerException.class, () -> registry.track(null, phantomA));
        assertThrows(NullPointerException.class, () -> registry.track(viewerA, null));
        assertThrows(NullPointerException.class, () -> registry.entityId(viewerA, null));
        assertThrows(NullPointerException.class, () -> registry.untrackViewer(null));
    }
}
