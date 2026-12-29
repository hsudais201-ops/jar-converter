package com.vismp.secretplayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Maintains the last known pose for each viewer-specific synthetic phantom.
 *
 * <p>This is deliberately a packet-transport-neutral state store. It does not
 * send packets; it provides atomic lifecycle decisions and immutable cleanup
 * snapshots for a future ProtocolLib transport.</p>
 */
public final class PhantomClientEntityStateRegistry {
    private final PhantomClientEntityRegistry ids;
    private final Map<UUID, Map<UUID, PhantomClientEntityPose>> posesByViewer = new HashMap<>();

    public PhantomClientEntityStateRegistry() {
        this(new PhantomClientEntityRegistry());
    }

    PhantomClientEntityStateRegistry(PhantomClientEntityRegistry ids) {
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    /** Registers a fresh client-side entity and its initial pose. */
    public synchronized Spawn spawn(UUID viewerId, UUID phantomId, PhantomClientEntityPose pose) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Objects.requireNonNull(pose, "pose");

        Map<UUID, PhantomClientEntityPose> viewerPoses =
                posesByViewer.computeIfAbsent(viewerId, ignored -> new HashMap<>());
        if (viewerPoses.containsKey(phantomId)) {
            throw new IllegalStateException("Phantom is already spawned for this viewer");
        }
        int entityId = ids.track(viewerId, phantomId);
        viewerPoses.put(phantomId, pose);
        return new Spawn(viewerId, phantomId, entityId, pose);
    }

    /**
     * Plans an update and advances the stored pose. Empty means the phantom is
     * not currently spawned for this viewer.
     */
    public synchronized Optional<EntityUpdate> update(
            UUID viewerId, UUID phantomId, PhantomClientEntityPose nextPose
    ) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Objects.requireNonNull(nextPose, "nextPose");

        Map<UUID, PhantomClientEntityPose> viewerPoses = posesByViewer.get(viewerId);
        if (viewerPoses == null) return Optional.empty();
        PhantomClientEntityPose previous = viewerPoses.get(phantomId);
        if (previous == null) return Optional.empty();

        OptionalInt entityId = ids.entityId(viewerId, phantomId);
        if (entityId.isEmpty()) {
            // Recover from an inconsistent ID map without creating an untracked pose.
            viewerPoses.remove(phantomId);
            if (viewerPoses.isEmpty()) posesByViewer.remove(viewerId);
            return Optional.empty();
        }

        PhantomClientEntityUpdate update = PhantomClientEntityUpdate.between(previous, nextPose);
        viewerPoses.put(phantomId, nextPose);
        return Optional.of(new EntityUpdate(entityId.getAsInt(), update));
    }

    /** Removes one client entity and returns its ID for a destroy packet. */
    public synchronized OptionalInt destroy(UUID viewerId, UUID phantomId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Map<UUID, PhantomClientEntityPose> viewerPoses = posesByViewer.get(viewerId);
        if (viewerPoses == null || !viewerPoses.containsKey(phantomId)) return OptionalInt.empty();

        viewerPoses.remove(phantomId);
        if (viewerPoses.isEmpty()) posesByViewer.remove(viewerId);
        return ids.untrack(viewerId, phantomId);
    }

    /** Removes all entities for one viewer, returning immutable phantom-to-ID data. */
    public synchronized Map<UUID, Integer> destroyViewer(UUID viewerId) {
        Objects.requireNonNull(viewerId, "viewerId");
        posesByViewer.remove(viewerId);
        return ids.untrackViewer(viewerId);
    }

    /** Removes one phantom for every viewer, returning immutable viewer-to-ID data. */
    public synchronized Map<UUID, Integer> destroyPhantom(UUID phantomId) {
        Objects.requireNonNull(phantomId, "phantomId");
        posesByViewer.values().forEach(poses -> poses.remove(phantomId));
        posesByViewer.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        return ids.untrackPhantom(phantomId);
    }

    /** Clears all active sessions and returns an immutable viewer/phantom/entity-ID snapshot. */
    public synchronized Map<UUID, Map<UUID, Integer>> clearAndSnapshot() {
        posesByViewer.clear();
        return ids.clearAndSnapshot();
    }

    public synchronized Optional<PhantomClientEntityPose> pose(UUID viewerId, UUID phantomId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        return Optional.ofNullable(posesByViewer.getOrDefault(viewerId, Map.of()).get(phantomId));
    }

    public synchronized OptionalInt entityId(UUID viewerId, UUID phantomId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Map<UUID, PhantomClientEntityPose> viewerPoses = posesByViewer.get(viewerId);
        if (viewerPoses == null || !viewerPoses.containsKey(phantomId)) return OptionalInt.empty();
        return ids.entityId(viewerId, phantomId);
    }

    public synchronized int trackedCount(UUID viewerId) {
        Objects.requireNonNull(viewerId, "viewerId");
        return posesByViewer.getOrDefault(viewerId, Map.of()).size();
    }

    public record Spawn(UUID viewerId, UUID phantomId, int entityId, PhantomClientEntityPose pose) {
        public Spawn {
            Objects.requireNonNull(viewerId, "viewerId");
            Objects.requireNonNull(phantomId, "phantomId");
            Objects.requireNonNull(pose, "pose");
            if (entityId >= 0) throw new IllegalArgumentException("Synthetic entity IDs must be negative");
        }
    }

    public record EntityUpdate(int entityId, PhantomClientEntityUpdate update) {
        public EntityUpdate {
            Objects.requireNonNull(update, "update");
            if (entityId >= 0) throw new IllegalArgumentException("Synthetic entity IDs must be negative");
        }
    }
}
