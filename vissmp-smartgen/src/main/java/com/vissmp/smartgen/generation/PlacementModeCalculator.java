package com.vissmp.smartgen.generation;

import java.util.OptionalInt;

/** Computes a safe Y coordinate for a complete structure footprint. */
public final class PlacementModeCalculator {
    private PlacementModeCalculator() {}

    public enum Mode { LAND, SKY, UNDERGROUND }

    public static OptionalInt baseY(int[] surfaceHeights, int structureHeight, int maxDelta,
                                    Mode mode, int skyClearance, int undergroundCover) {
        if (surfaceHeights == null) throw new IllegalArgumentException("Surface heights are required.");
        if (structureHeight < 1) throw new IllegalArgumentException("Structure height must be positive.");
        if (maxDelta < 0 || skyClearance < 0 || undergroundCover < 1)
            throw new IllegalArgumentException("Placement distances are invalid.");
        if (mode == null) throw new IllegalArgumentException("Placement mode is required.");
        if (surfaceHeights.length == 0) return OptionalInt.empty();

        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int height : surfaceHeights) {
            min = Math.min(min, height);
            max = Math.max(max, height);
        }
        if ((long) max - min > maxDelta) return OptionalInt.empty();

        try {
            return switch (mode) {
                case LAND -> TerrainBaseCalculator.baseY(surfaceHeights, maxDelta);
                case SKY -> OptionalInt.of(Math.addExact(max, skyClearance));
                // Keep the complete structure below the lowest surface column, leaving a
                // continuous natural roof even when the footprint crosses uneven terrain.
                case UNDERGROUND -> OptionalInt.of(Math.subtractExact(
                        Math.subtractExact(min, structureHeight), undergroundCover));
            };
        } catch (ArithmeticException ex) {
            return OptionalInt.empty();
        }
    }
}
