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
        if (minimumDistance <= 0 || size == 0) return false;
        Map<Long, List<Point>> buckets = worlds.get(world);
        if (buckets == null || buckets.isEmpty()) return false;
        int centerX = cell(x), centerZ = cell(z);
        int radius = (int) Math.ceil(minimumDistance / CELL_SIZE);
        double minimumSquared = minimumDistance * minimumDistance;

        // Extremely large spacing settings would make a bucket-neighborhood scan
        // more expensive than a direct scan, so use the smaller of the two.
        long cellsToVisit = (2L * radius + 1) * (2L * radius + 1);
        if (cellsToVisit > MAX_NEIGHBOR_CELLS * MAX_NEIGHBOR_CELLS
                && cellsToVisit > buckets.size()) {
            for (List<Point> points : buckets.values())
                for (Point point : points)
                    if (distanceSquared(x, z, point) < minimumSquared) return true;
            return false;
        }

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
        return (int) Math.floor(coordinate / CELL_SIZE);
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
