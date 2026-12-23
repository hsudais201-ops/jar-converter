package com.vissmp.smartgen.generation;

import java.util.List;

/** Read-only placement diagnostics for the administrator test command. */
public record PlacementReport(
        boolean valid,
        int width,
        int height,
        int depth,
        int minSurfaceY,
        int maxSurfaceY,
        int blockedBlocks,
        int protectedLiquidBlocks,
        List<String> issues
) {
    public PlacementReport {
        issues = List.copyOf(issues);
    }

    public int terrainDelta() {
        return maxSurfaceY - minSurfaceY;
    }
}
