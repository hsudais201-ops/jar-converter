package com.vismp.secretplayer;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Coordinates viewer-specific phantom sessions with a packet transport.
 *
 * <p>The transport is intentionally injected: tests can verify lifecycle and
 * failure handling without requiring a live Minecraft server. A concrete
 * ProtocolLib implementation must still translate these plans into packets.</p>
 */
public final class PhantomClientEntitySessionService {
    private final PhantomClientEntityStateRegistry states;
    private final Transport transport;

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
                    transport.destroy(viewerId, entityId.getAsInt());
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
        transport.destroy(viewerId, entityId.getAsInt());
        return true;
    }

    public synchronized int destroyViewer(UUID viewerId) {
        Map<UUID, Integer> removed = states.destroyViewer(viewerId);
        removed.values().forEach(entityId -> transport.destroy(viewerId, entityId));
        return removed.size();
    }

    public synchronized int destroyPhantom(UUID phantomId) {
        Map<UUID, Integer> removed = states.destroyPhantom(phantomId);
        removed.forEach((viewerId, entityId) -> transport.destroy(viewerId, entityId));
        return removed.size();
    }

    public synchronized int clear() {
        Map<UUID, Map<UUID, Integer>> removed = states.clearAndSnapshot();
        int count = 0;
        for (Map.Entry<UUID, Map<UUID, Integer>> viewer : removed.entrySet()) {
            for (int entityId : viewer.getValue().values()) {
                transport.destroy(viewer.getKey(), entityId);
                count++;
            }
        }
        return count;
    }

    public synchronized int trackedCount(UUID viewerId) {
        return states.trackedCount(viewerId);
    }

    public interface Transport {
        void spawn(PhantomClientEntityStateRegistry.Spawn spawn);
        void update(UUID viewerId, PhantomClientEntityStateRegistry.EntityUpdate update);
        void destroy(UUID viewerId, int entityId);
    }
}
