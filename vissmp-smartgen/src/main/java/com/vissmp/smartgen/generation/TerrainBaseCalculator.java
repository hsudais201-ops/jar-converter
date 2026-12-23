package com.vissmp.smartgen.generation;

import java.util.Arrays;
import java.util.OptionalInt;

/** Chooses a stable structure base from the median surface height of its footprint. */
public final class TerrainBaseCalculator {
    private TerrainBaseCalculator() {}

    /**
     * @param surfaceHeights highest solid-block Y values for every footprint column
     * @param maxDelta maximum permitted difference between the lowest and highest columns
     * @return median surface height plus one, or empty when the footprint is too uneven
     */
    public static OptionalInt baseY(int[] surfaceHeights, int maxDelta) {
        if (surfaceHeights == null) throw new IllegalArgumentException("Surface heights are required.");
        if (maxDelta < 0) throw new IllegalArgumentException("Maximum terrain delta cannot be negative.");
        if (surfaceHeights.length == 0) return OptionalInt.empty();

        int[] sorted = surfaceHeights.clone();
        Arrays.sort(sorted);
        long delta = (long) sorted[sorted.length - 1] - sorted[0];
        if (delta > maxDelta) return OptionalInt.empty();

        int middle = sorted.length / 2;
        int median = sorted.length % 2 == 1
                ? sorted[middle]
                : (int) (((long) sorted[middle - 1] + sorted[middle]) / 2L);
        return OptionalInt.of(Math.addExact(median, 1));
    }
}
