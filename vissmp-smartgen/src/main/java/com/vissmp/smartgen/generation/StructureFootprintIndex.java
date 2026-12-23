package com.vissmp.smartgen.generation;

import java.util.*;

/** Tracks placed structure rectangles and detects horizontal footprint intersections. */
public final class StructureFootprintIndex {
    private final Map<String, List<Footprint>> byWorld = new HashMap<>();

    public void add(String world, int minX, int minZ, int width, int depth) {
        if (world == null || world.isBlank()) throw new IllegalArgumentException("World is required.");
        if (width < 1 || depth < 1) throw new IllegalArgumentException("Footprint dimensions must be positive.");
        byWorld.computeIfAbsent(world, ignored -> new ArrayList<>())
                .add(new Footprint(minX, minZ, Math.addExact(minX, width), Math.addExact(minZ, depth)));
    }

    /** Coordinates use half-open bounds, matching block footprints [min, min + size). */
    public boolean overlaps(String world, int minX, int minZ, int width, int depth) {
        if (width < 1 || depth < 1) throw new IllegalArgumentException("Footprint dimensions must be positive.");
        List<Footprint> existing = byWorld.get(world);
        if (existing == null) return false;
        int maxX = Math.addExact(minX, width), maxZ = Math.addExact(minZ, depth);
        for (Footprint footprint : existing) {
            if (minX < footprint.maxX && maxX > footprint.minX
                    && minZ < footprint.maxZ && maxZ > footprint.minZ) return true;
        }
        return false;
    }

    public void clear() { byWorld.clear(); }

    public int size() {
        return byWorld.values().stream().mapToInt(List::size).sum();
    }

    private record Footprint(int minX, int minZ, int maxX, int maxZ) {}
}
