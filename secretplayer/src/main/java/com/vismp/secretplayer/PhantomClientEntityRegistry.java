package com.vismp.secretplayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Tracks synthetic entity IDs allocated for each viewer's client-side phantom entities.
 *
 * <p>IDs are negative and monotonically allocated so they cannot collide with the
 * positive entity IDs allocated by the vanilla server. IDs are deliberately not
 * recycled during this service's lifetime: a delayed destroy/teleport packet must
 * never target a newer phantom that reused an old client entity ID.</p>
 *
 * <p>This registry is packet-lifecycle infrastructure only. It does not send
 * packets or create a Bukkit entity.</p>
 */
public final class PhantomClientEntityRegistry {
    private long nextEntityId = -1L;
    private final Map<UUID, Map<UUID, Integer>> entitiesByViewer = new HashMap<>();

    public PhantomClientEntityRegistry() {
    }

    /** Package-private allocator seam for testing the signed integer boundary. */
    PhantomClientEntityRegistry(long firstEntityId) {
        if (firstEntityId < Integer.MIN_VALUE || firstEntityId > -1L) {
            throw new IllegalArgumentException("First client entity ID must be a negative integer");
        }
        this.nextEntityId = firstEntityId;
    }

    /** Returns the existing client entity ID, or allocates a new one for this viewer/profile pair. */
    public synchronized int track(UUID viewerId, UUID phantomId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Map<UUID, Integer> viewerEntities = entitiesByViewer.get(viewerId);
        if (viewerEntities != null) {
            Integer existing = viewerEntities.get(phantomId);
            if (existing != null) return existing;
        }

        if (nextEntityId < Integer.MIN_VALUE) {
            throw new IllegalStateException("Client phantom entity ID space exhausted");
        }
        int allocated = (int) nextEntityId--;
        if (viewerEntities == null) {
            viewerEntities = new HashMap<>();
            entitiesByViewer.put(viewerId, viewerEntities);
        }
        viewerEntities.put(phantomId, allocated);
        return allocated;
    }

    public synchronized OptionalInt entityId(UUID viewerId, UUID phantomId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Integer id = entitiesByViewer.getOrDefault(viewerId, Map.of()).get(phantomId);
        return id == null ? OptionalInt.empty() : OptionalInt.of(id);
    }

    public synchronized OptionalInt untrack(UUID viewerId, UUID phantomId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Objects.requireNonNull(phantomId, "phantomId");
        Map<UUID, Integer> viewerEntities = entitiesByViewer.get(viewerId);
        if (viewerEntities == null) return OptionalInt.empty();
        Integer removed = viewerEntities.remove(phantomId);
        if (viewerEntities.isEmpty()) entitiesByViewer.remove(viewerId);
        return removed == null ? OptionalInt.empty() : OptionalInt.of(removed);
    }

    /** Removes every synthetic entity belonging to a viewer, e.g. on disconnect. */
    public synchronized Map<UUID, Integer> untrackViewer(UUID viewerId) {
        Objects.requireNonNull(viewerId, "viewerId");
        Map<UUID, Integer> removed = entitiesByViewer.remove(viewerId);
        return removed == null ? Map.of() : Map.copyOf(removed);
    }

    /**
     * Removes one phantom profile from every viewer and returns the client entity IDs
     * that callers must destroy for those viewers.
     */
    public synchronized Map<UUID, Integer> untrackPhantom(UUID phantomId) {
        Objects.requireNonNull(phantomId, "phantomId");
        Map<UUID, Integer> removed = new HashMap<>();
        var viewers = entitiesByViewer.entrySet().iterator();
        while (viewers.hasNext()) {
            Map.Entry<UUID, Map<UUID, Integer>> entry = viewers.next();
            Integer entityId = entry.getValue().remove(phantomId);
            if (entityId != null) removed.put(entry.getKey(), entityId);
            if (entry.getValue().isEmpty()) viewers.remove();
        }
        return Map.copyOf(removed);
    }

    /**
     * Removes all viewer mappings and returns an immutable snapshot of the IDs that
     * a packet transport must destroy for each viewer before discarding its state.
     * Allocated IDs remain retired and are never recycled.
     */
    public synchronized Map<UUID, Map<UUID, Integer>> clearAndSnapshot() {
        Map<UUID, Map<UUID, Integer>> snapshot = new HashMap<>();
        entitiesByViewer.forEach((viewerId, entities) ->
                snapshot.put(viewerId, Map.copyOf(entities)));
        entitiesByViewer.clear();
        return Map.copyOf(snapshot);
    }

    /** Removes all viewer mappings without recycling IDs that may still be in client packet queues. */
    public synchronized void clear() {
        clearAndSnapshot();
    }

    public synchronized int trackedCount(UUID viewerId) {
        Objects.requireNonNull(viewerId, "viewerId");
        return entitiesByViewer.getOrDefault(viewerId, Map.of()).size();
    }

    public synchronized int viewerCount() {
        return entitiesByViewer.size();
    }
}
