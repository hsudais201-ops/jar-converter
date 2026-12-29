package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import static org.junit.jupiter.api.Assertions.*;

class PhantomClientEntitySessionServiceTest {
    private static final UUID VIEWER_A = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID VIEWER_B = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PHANTOM = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Test
    void spawnSendsAllocatedSessionToTransport() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);

        var spawn = service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));

        assertEquals(-1, spawn.entityId());
        assertEquals(List.of("spawn:-1"), transport.events);
        assertEquals(1, service.trackedCount(VIEWER_A));
    }

    @Test
    void duplicateSpawnDoesNotSendSecondPacket() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));

        assertThrows(IllegalStateException.class,
                () -> service.spawn(VIEWER_A, PHANTOM, pose(4, 5, 6)));
        assertEquals(1, transport.events.size());
    }

    @Test
    void updateSendsOnlyTrackedSession() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));

        Optional<PhantomClientEntityStateRegistry.EntityUpdate> result =
                service.update(VIEWER_A, PHANTOM, pose(1.25, 2, 3));

        assertTrue(result.isPresent());
        assertEquals("update:-1", transport.events.get(1));
        assertTrue(service.update(VIEWER_B, PHANTOM, pose(2, 3, 4)).isEmpty());
    }

    @Test
    void equipmentAndAnimationAreSentOnlyForTrackedClientPlayers() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));

        assertTrue(service.setEquipment(VIEWER_A, PHANTOM,
                Map.of(EquipmentSlot.HAND, new ItemStack(Material.DIAMOND_SWORD))));
        assertTrue(service.animate(VIEWER_A, PHANTOM, 0));
        assertFalse(service.setEquipment(VIEWER_B, PHANTOM, Map.of()));
        assertFalse(service.animate(VIEWER_B, PHANTOM, 0));
        assertEquals(List.of("spawn:-1", "equipment:-1:DIAMOND_SWORD", "animate:-1:0"), transport.events);
    }

    @Test
    void equipmentIsDefensivelyCopiedBeforeTransport() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);

        service.setEquipment(VIEWER_A, PHANTOM, Map.of(EquipmentSlot.HAND, sword));
        sword.setType(Material.STICK);

        assertEquals(Material.DIAMOND_SWORD, transport.lastEquipment.get(EquipmentSlot.HAND).getType());
    }

    @Test
    void animationRejectsUnknownVanillaAnimationIds() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);

        assertThrows(IllegalArgumentException.class, () -> service.animate(VIEWER_A, PHANTOM, -1));
        assertThrows(IllegalArgumentException.class, () -> service.animate(VIEWER_A, PHANTOM, 6));
        assertTrue(transport.events.isEmpty());
    }

    @Test
    void destroyViewerIsolatedFromOtherViewers() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        service.spawn(VIEWER_B, PHANTOM, pose(1, 2, 3));

        assertEquals(1, service.destroyViewer(VIEWER_A));
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(1, service.trackedCount(VIEWER_B));
        assertEquals("destroy:" + VIEWER_A + ":-1", transport.events.get(2));
    }

    @Test
    void destroyPhantomCleansEveryViewer() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        service.spawn(VIEWER_B, PHANTOM, pose(1, 2, 3));

        assertEquals(2, service.destroyPhantom(PHANTOM));
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(0, service.trackedCount(VIEWER_B));
        assertEquals(4, transport.events.size());
    }

    @Test
    void failedSpawnRollsBackSession() {
        RecordingTransport transport = new RecordingTransport();
        transport.failSpawn = true;
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);

        assertThrows(IllegalStateException.class,
                () -> service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3)));
        assertEquals(0, service.trackedCount(VIEWER_A));
    }

    @Test
    void failedUpdateDestroysSessionToAvoidStaleClientEntity() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        transport.failUpdate = true;

        assertThrows(IllegalStateException.class,
                () -> service.update(VIEWER_A, PHANTOM, pose(2, 2, 3)));
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals("destroy:" + VIEWER_A + ":-1", transport.events.get(2));
    }

    @Test
    void failedSpawnAttemptsBestEffortDestroy() {
        RecordingTransport transport = new RecordingTransport();
        transport.failSpawn = true;
        transport.failDestroy = true;
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3)));
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(2, transport.events.size());
        assertEquals("destroy:" + VIEWER_A + ":-1", transport.events.get(1));
        assertEquals(1, failure.getSuppressed().length);
    }

    @Test
    void destroyViewerAttemptsEveryEntityWhenOneDestroyFails() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        UUID secondPhantom = UUID.fromString("00000000-0000-0000-0000-000000000004");
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        service.spawn(VIEWER_A, secondPhantom, pose(4, 5, 6));
        transport.failDestroy = true;

        assertThrows(IllegalStateException.class, () -> service.destroyViewer(VIEWER_A));
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(4, transport.events.size());
        assertTrue(transport.events.get(2).startsWith("destroy:"));
        assertTrue(transport.events.get(3).startsWith("destroy:"));
    }

    @Test
    void destroyPhantomAttemptsEveryViewerWhenOneDestroyFails() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        service.spawn(VIEWER_B, PHANTOM, pose(1, 2, 3));
        transport.failDestroy = true;

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> service.destroyPhantom(PHANTOM));
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(0, service.trackedCount(VIEWER_B));
        assertEquals(4, transport.events.size());
        assertEquals(2, failure.getSuppressed().length);
    }

    @Test
    void clearAttemptsEveryViewerWhenOneDestroyFails() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        service.spawn(VIEWER_B, PHANTOM, pose(1, 2, 3));
        transport.failDestroy = true;

        IllegalStateException failure = assertThrows(IllegalStateException.class, service::clear);
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(0, service.trackedCount(VIEWER_B));
        assertEquals(4, transport.events.size());
        assertEquals(2, failure.getSuppressed().length);
    }

    @Test
    void repeatedDestroyIsIdempotent() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));

        assertTrue(service.destroy(VIEWER_A, PHANTOM));
        assertFalse(service.destroy(VIEWER_A, PHANTOM));
        assertEquals(2, transport.events.size());
    }

    @Test
    void clearDestroysEveryTrackedClientEntity() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        service.spawn(VIEWER_B, PHANTOM, pose(1, 2, 3));

        assertEquals(2, service.clear());
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(0, service.trackedCount(VIEWER_B));
        assertEquals(4, transport.events.size());
    }

    @Test
    void failedDestroyIsRetainedAndCanBeRetried() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        transport.failDestroy = true;

        assertThrows(IllegalStateException.class, () -> service.destroy(VIEWER_A, PHANTOM));
        assertEquals(0, service.trackedCount(VIEWER_A));
        assertEquals(1, service.pendingDestroyCount(VIEWER_A));

        transport.failDestroy = false;
        assertEquals(1, service.retryPendingDestroy(VIEWER_A));
        assertEquals(0, service.pendingDestroyCount(VIEWER_A));
        assertEquals(3, transport.events.size());
        assertEquals("destroy:" + VIEWER_A + ":-1", transport.events.get(2));
    }

    @Test
    void failedSpawnCleanupIsRetainedForRetry() {
        RecordingTransport transport = new RecordingTransport();
        transport.failSpawn = true;
        transport.failDestroy = true;
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);

        assertThrows(IllegalStateException.class,
                () -> service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3)));
        assertEquals(1, service.pendingDestroyCount(VIEWER_A));

        transport.failSpawn = false;
        transport.failDestroy = false;
        assertEquals(1, service.retryPendingDestroy(VIEWER_A));
        assertEquals(0, service.pendingDestroyCount(VIEWER_A));
    }

    @Test
    void forgetViewerDropsPendingCleanupAfterDisconnect() {
        RecordingTransport transport = new RecordingTransport();
        PhantomClientEntitySessionService service = new PhantomClientEntitySessionService(transport);
        service.spawn(VIEWER_A, PHANTOM, pose(1, 2, 3));
        transport.failDestroy = true;

        assertThrows(IllegalStateException.class, () -> service.destroy(VIEWER_A, PHANTOM));
        assertEquals(1, service.forgetViewer(VIEWER_A));
        assertEquals(0, service.pendingDestroyCount(VIEWER_A));
        assertEquals(0, service.forgetViewer(VIEWER_A));
    }

    private static PhantomClientEntityPose pose(double x, double y, double z) {
        return new PhantomClientEntityPose("minecraft:overworld", x, y, z, 0, 0, 0);
    }

    private static final class RecordingTransport implements PhantomClientEntitySessionService.Transport {
        private final List<String> events = new ArrayList<>();
        private boolean failSpawn;
        private boolean failUpdate;
        private boolean failDestroy;
        private Map<EquipmentSlot, ItemStack> lastEquipment = Map.of();

        @Override
        public void spawn(PhantomClientEntityStateRegistry.Spawn spawn) {
            events.add("spawn:" + spawn.entityId());
            if (failSpawn) throw new IllegalStateException("spawn failed");
        }

        @Override
        public void update(UUID viewerId, PhantomClientEntityStateRegistry.EntityUpdate update) {
            events.add("update:" + update.entityId());
            if (failUpdate) throw new IllegalStateException("update failed");
        }

        @Override
        public void destroy(UUID viewerId, int entityId) {
            events.add("destroy:" + viewerId + ":" + entityId);
            if (failDestroy) throw new IllegalStateException("destroy failed");
        }

        @Override
        public void equipment(UUID viewerId, int entityId, Map<EquipmentSlot, ItemStack> equipment) {
            Map<EquipmentSlot, ItemStack> copy = new java.util.EnumMap<>(EquipmentSlot.class);
            equipment.forEach((slot, item) -> copy.put(slot, item == null ? null : item.clone()));
            lastEquipment = java.util.Collections.unmodifiableMap(copy);
            ItemStack hand = equipment.get(EquipmentSlot.HAND);
            events.add("equipment:" + entityId + ":" +
                    (hand == null ? "AIR" : hand.getType().name()));
        }

        @Override
        public void animate(UUID viewerId, int entityId, int animationId) {
            events.add("animate:" + entityId + ":" + animationId);
        }
    }
}
