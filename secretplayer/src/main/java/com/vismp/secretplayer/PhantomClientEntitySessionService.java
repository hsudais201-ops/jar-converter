package com.vismp.secretplayer;

import java.util.HashSet;
import java.util.EnumMap;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * Coordinates viewer-specific phantom sessions with a packet transport.
 *
 * <p>Failed destroy packets are retained per viewer and can be retried. This
 * matters because a failed network write must not silently discard the only
 * entity ID capable of removing a client-side phantom.</p>
 */
public final class PhantomClientEntitySessionService {
    private final PhantomClientEntityStateRegistry states;
    private final Transport transport;
    private final Map<UUID, Set<Integer>> pendingDestroyByViewer = new java.util.HashMap<>();

    public PhantomClientEntitySessionService(Transport transport) {
        this(new PhantomClientEntityStateRegistry(), transport);
    }

    PhantomClientEntitySessionService(PhantomClientEntityStateRegistry states, Transport transport) {
        this.states = Objects.requireNonNull(states, "states");
        this.transport = Objects.requireNonNull(transport, "transport");
    }

    public synchronized PhantomClientEntityStateRegistry.Spawn spawn(
            UUID viewerId, UUID phantomId, PhantomClientEntityPose pose
    ) {
        PhantomClientEntityStateRegistry.Spawn spawn = states.spawn(viewerId, phantomId, pose);
        try {
            transport.spawn(spawn);
            return spawn;
        } catch (RuntimeException | LinkageError failure) {
            states.destroy(viewerId, phantomId);
            // A transport may have sent the packet before throwing. Retain a
            // failed cleanup so the caller can retry it later.
            try {
                sendDestroy(viewerId, spawn.entityId());
            } catch (RuntimeException | LinkageError cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    public synchronized Optional<PhantomClientEntityStateRegistry.EntityUpdate> update(
            UUID viewerId, UUID phantomId, PhantomClientEntityPose nextPose
    ) {
        Optional<PhantomClientEntityStateRegistry.EntityUpdate> planned =
                states.update(viewerId, phantomId, nextPose);
        if (planned.isEmpty()) return planned;
        try {
            transport.update(viewerId, planned.get());
            return planned;
        } catch (RuntimeException | LinkageError failure) {
            OptionalInt entityId = states.destroy(viewerId, phantomId);
            if (entityId.isPresent()) {
                try {
                    sendDestroy(viewerId, entityId.getAsInt());
                } catch (RuntimeException | LinkageError cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            throw failure;
        }
    }

    public synchronized boolean destroy(UUID viewerId, UUID phantomId) {
        OptionalInt entityId = states.destroy(viewerId, phantomId);
        if (entityId.isEmpty()) return false;
        sendDestroy(viewerId, entityId.getAsInt());
        return true;
    }

    public synchronized int destroyViewer(UUID viewerId) {
        Map<UUID, Integer> removed = states.destroyViewer(viewerId);
        destroyAll(viewerId, removed.values());
        return removed.size();
    }

    public synchronized int destroyPhantom(UUID phantomId) {
        Map<UUID, Integer> removed = states.destroyPhantom(phantomId);
        RuntimeException failure = null;
        for (Map.Entry<UUID, Integer> entry : removed.entrySet()) {
            try {
                sendDestroy(entry.getKey(), entry.getValue());
            } catch (RuntimeException | LinkageError cleanupFailure) {
                failure = accumulate(failure, cleanupFailure);
            }
        }
        rethrow(failure);
        return removed.size();
    }

    public synchronized int clear() {
        Map<UUID, Map<UUID, Integer>> removed = states.clearAndSnapshot();
        RuntimeException failure = null;
        int count = 0;
        for (Map.Entry<UUID, Map<UUID, Integer>> viewer : removed.entrySet()) {
            for (int entityId : viewer.getValue().values()) {
                try {
                    sendDestroy(viewer.getKey(), entityId);
                } catch (RuntimeException | LinkageError cleanupFailure) {
                    failure = accumulate(failure, cleanupFailure);
                }
                count++;
            }
        }
        rethrow(failure);
        return count;
    }

    /**
     * Retries all destroy packets previously rejected by the transport for this
     * viewer. Successful IDs are removed; failed IDs remain queued for another try.
     */
    public synchronized int retryPendingDestroy(UUID viewerId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Set<Integer> pending = pendingDestroyByViewer.get(viewerId);
        if (pending == null || pending.isEmpty()) return 0;

        int sent = 0;
        RuntimeException failure = null;
        for (int entityId : Set.copyOf(pending)) {
            try {
                transport.destroy(viewerId, entityId);
                pending.remove(entityId);
                sent++;
            } catch (RuntimeException | LinkageError cleanupFailure) {
                failure = accumulate(failure, cleanupFailure);
            }
        }
        if (pending.isEmpty()) pendingDestroyByViewer.remove(viewerId);
        rethrow(failure);
        return sent;
    }

    /** Drops retry state after the viewer has disconnected and can no longer retain client entities. */
    public synchronized int forgetViewer(UUID viewerId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Set<Integer> removed = pendingDestroyByViewer.remove(viewerId);
        return removed == null ? 0 : removed.size();
    }

    public synchronized int pendingDestroyCount(UUID viewerId) {
        Objects.requireNonNull(viewerId, "viewerId");
        return pendingDestroyByViewer.getOrDefault(viewerId, Set.of()).size();
    }

    public synchronized boolean setEquipment(
            UUID viewerId, UUID phantomId, Map<EquipmentSlot, ItemStack> equipment
    ) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Objects.requireNonNull(equipment, "equipment");
        OptionalInt entityId = states.entityId(viewerId, phantomId);
        if (entityId.isEmpty()) return false;
        Map<EquipmentSlot, ItemStack> copy = new EnumMap<>(EquipmentSlot.class);
        equipment.forEach((slot, item) -> {
            Objects.requireNonNull(slot, "equipment slot");
            copy.put(slot, item == null ? null : item.clone());
        });
        transport.equipment(viewerId, entityId.getAsInt(), java.util.Collections.unmodifiableMap(copy));
        return true;
    }

    /** Sends one of the vanilla player animation IDs (0..5) to a tracked viewer. */
    public synchronized boolean animate(UUID viewerId, UUID phantomId, int animationId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        if (animationId < 0 || animationId > 5) {
            throw new IllegalArgumentException("animationId must be between 0 and 5");
        }
        OptionalInt entityId = states.entityId(viewerId, phantomId);
        if (entityId.isEmpty()) return false;
        transport.animate(viewerId, entityId.getAsInt(), animationId);
        return true;
    }

    public synchronized int trackedCount(UUID viewerId) {
        return states.trackedCount(viewerId);
    }

    private void sendDestroy(UUID viewerId, int entityId) {
        try {
            transport.destroy(viewerId, entityId);
            Set<Integer> pending = pendingDestroyByViewer.get(viewerId);
            if (pending != null) {
                pending.remove(entityId);
                if (pending.isEmpty()) pendingDestroyByViewer.remove(viewerId);
            }
        } catch (RuntimeException | LinkageError failure) {
            pendingDestroyByViewer.computeIfAbsent(viewerId, ignored -> new HashSet<>()).add(entityId);
            throw failure;
        }
    }

    private void destroyAll(UUID viewerId, Iterable<Integer> entityIds) {
        RuntimeException failure = null;
        for (int entityId : entityIds) {
            try {
                sendDestroy(viewerId, entityId);
            } catch (RuntimeException | LinkageError cleanupFailure) {
                failure = accumulate(failure, cleanupFailure);
            }
        }
        rethrow(failure);
    }

    private static RuntimeException accumulate(RuntimeException aggregate, Throwable next) {
        RuntimeException result = aggregate == null
                ? new IllegalStateException("One or more phantom client entities could not be destroyed.")
                : aggregate;
        result.addSuppressed(next);
        return result;
    }

    private static void rethrow(RuntimeException failure) {
        if (failure != null) throw failure;
    }

    public interface Transport {
        void spawn(PhantomClientEntityStateRegistry.Spawn spawn);
        void update(UUID viewerId, PhantomClientEntityStateRegistry.EntityUpdate update);
        void destroy(UUID viewerId, int entityId);
        default void equipment(UUID viewerId, int entityId, Map<EquipmentSlot, ItemStack> equipment) { }
        default void animate(UUID viewerId, int entityId, int animationId) { }
    }
}
