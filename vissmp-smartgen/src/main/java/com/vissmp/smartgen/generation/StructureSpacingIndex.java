package com.vissmp.smartgen.generation;

import java.util.*;

/**
 * Spatial hash for successful structure locations. Nearby checks inspect only
 * adjacent buckets instead of scanning the complete generation ledger.
 */
public final class StructureSpacingIndex {
    private static final int CELL_SIZE = 256;
    private static final int MAX_NEIGHBOR_CELLS = 32;
    private final Map<String, Map<Long, List<Point>>> worlds = new HashMap<>();
    private int size;

    /** Adds the actual structure origin, rather than approximating it by chunk center. */
    public void addLocation(String world, double x, double z) {
        if (world == null || world.isBlank()) throw new IllegalArgumentException("World is required.");
        if (!Double.isFinite(x) || !Double.isFinite(z))
            throw new IllegalArgumentException("Location coordinates must be finite.");
        int cellX = cell(x), cellZ = cell(z);
        worlds.computeIfAbsent(world, ignored -> new HashMap<>())
                .computeIfAbsent(key(cellX, cellZ), ignored -> new ArrayList<>())
                .add(new Point(x, z));
        size++;
    }

    /** Legacy ledger entries only contain chunk coordinates, so reserve their centers. */
    public void addChunk(String world, int chunkX, int chunkZ) {
        addLocation(world, (double) chunkX * 16.0 + 8.0, (double) chunkZ * 16.0 + 8.0);
    }

    public boolean isTooClose(String world, double x, double z, double minimumDistance) {
        // Validate before the empty-index / zero-distance fast paths. Invalid values
        // must never silently disable spacing checks, even before the first placement.
        if (world == null || world.isBlank() || !Double.isFinite(x) || !Double.isFinite(z)
                || !Double.isFinite(minimumDistance) || minimumDistance < 0) return true;
        if (minimumDistance == 0 || size == 0) return false;

        Map<Long, List<Point>> buckets = worlds.get(world);
        if (buckets == null || buckets.isEmpty()) return false;
        final int centerX;
        final int centerZ;
        try {
            centerX = cell(x);
            centerZ = cell(z);
        } catch (IllegalArgumentException outOfRange) {
            return true;
        }
        double minimumSquared = minimumDistance * minimumDistance;
        if (!Double.isFinite(minimumSquared)) return true;
        double radiusValue = Math.ceil(minimumDistance / CELL_SIZE);

        // Large radii and bucket-edge coordinates use a direct scan. This avoids
        // overflow in integer neighborhood bounds while remaining bounded by entries.
        if (radiusValue > MAX_NEIGHBOR_CELLS || radiusValue > Integer.MAX_VALUE
                || centerX < Integer.MIN_VALUE + radiusValue
                || centerX > Integer.MAX_VALUE - radiusValue
                || centerZ < Integer.MIN_VALUE + radiusValue
                || centerZ > Integer.MAX_VALUE - radiusValue) {
            for (List<Point> points : buckets.values())
                for (Point point : points)
                    if (distanceSquared(x, z, point) < minimumSquared) return true;
            return false;
        }
        int radius = (int) radiusValue;
        for (int cx = centerX - radius; cx <= centerX + radius; cx++) {
            for (int cz = centerZ - radius; cz <= centerZ + radius; cz++) {
                List<Point> points = buckets.get(key(cx, cz));
                if (points == null) continue;
                for (Point point : points)
                    if (distanceSquared(x, z, point) < minimumSquared) return true;
            }
        }
        return false;
    }

    public void clear() {
        worlds.clear();
        size = 0;
    }

    public int size() { return size; }

    private static int cell(double coordinate) {
        double value = Math.floor(coordinate / CELL_SIZE);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Location is outside the supported spatial-index range.");
        return (int) value;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static double distanceSquared(double x, double z, Point point) {
        double dx = point.x - x, dz = point.z - z;
        return dx * dx + dz * dz;
    }

    private record Point(double x, double z) {}
}
