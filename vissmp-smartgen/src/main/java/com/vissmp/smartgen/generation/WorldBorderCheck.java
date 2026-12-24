package com.vissmp.smartgen.generation;

/** Pure world-border footprint validation used before placing a structure. */
public final class WorldBorderCheck {
    private WorldBorderCheck() {}

    public static boolean contains(double centerX, double centerZ, double borderSize,
                                   double padding, int originX, int originZ,
                                   int width, int depth) {
        if (!Double.isFinite(centerX) || !Double.isFinite(centerZ)
                || !Double.isFinite(borderSize) || !Double.isFinite(padding)
                || borderSize <= 0 || padding < 0 || width < 1 || depth < 1) return false;
        double minX = centerX - borderSize / 2.0 + padding;
        double maxX = centerX + borderSize / 2.0 - padding;
        double minZ = centerZ - borderSize / 2.0 + padding;
        double maxZ = centerZ + borderSize / 2.0 - padding;
        return originX >= minX && originZ >= minZ
                // A footprint occupies [origin, origin + size); its far edge must
                // not cross the exclusive world-border boundary.
                && originX + (double) width <= maxX
                && originZ + (double) depth <= maxZ;
    }
}
