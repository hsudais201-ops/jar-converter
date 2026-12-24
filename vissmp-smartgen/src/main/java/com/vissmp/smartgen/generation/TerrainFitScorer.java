package com.vissmp.smartgen.generation;

/**
 * Ranks candidate footprints by how gently they meet the surrounding terrain.
 * Lower scores are better. The score is intentionally deterministic so tests and
 * debug output can explain why one candidate wins over another.
 */
public final class TerrainFitScorer {
    private TerrainFitScorer() {}

    public static double score(int[] heights, int width, int depth,
                               int[] surroundingHeights, int wetColumns) {
        if (heights == null || surroundingHeights == null || width < 1 || depth < 1
                || heights.length != Math.multiplyExact(width, depth)
                || wetColumns < 0) {
            throw new IllegalArgumentException("Invalid terrain sample.");
        }
        if (surroundingHeights.length == 0) {
            throw new IllegalArgumentException("Surrounding terrain sample is required.");
        }

        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        double roughness = 0;
        int edges = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                int h = heights[x * depth + z];
                min = Math.min(min, h);
                max = Math.max(max, h);
                if (x + 1 < width) roughness += Math.abs(h - heights[(x + 1) * depth + z]);
                if (z + 1 < depth) roughness += Math.abs(h - heights[x * depth + z + 1]);
                if (x == 0 || z == 0 || x == width - 1 || z == depth - 1) edges += h;
            }
        }

        int perimeterCells = width == 1 ? depth : depth == 1 ? width : 2 * width + 2 * depth - 4;
        double edgeAverage = edges / (double) Math.max(1, perimeterCells);
        double outsideAverage = 0;
        for (int height : surroundingHeights) outsideAverage += height;
        outsideAverage /= surroundingHeights.length;

        // Penalize abrupt perimeter steps more than small internal variation.
        // Wet surface columns are strongly discouraged for ordinary land placement.
        return (max - min) * 12.0
                + roughness * 1.5
                + Math.abs(edgeAverage - outsideAverage) * 8.0
                + wetColumns * 100.0;
    }
}
