package com.vissmp.smartgen.generation;

/** Horizontal (X/Z) spawn-distance validation, independent of placement height. */
public final class SpawnDistanceCheck {
    private SpawnDistanceCheck() {}

    public static boolean contains(double x, double z, double spawnX, double spawnZ,
                                   double minimum, double maximum) {
        if (!Double.isFinite(x) || !Double.isFinite(z)
                || !Double.isFinite(spawnX) || !Double.isFinite(spawnZ)
                || !Double.isFinite(minimum) || !Double.isFinite(maximum)
                || minimum < 0 || maximum < minimum) return false;
        double dx = x - spawnX;
        double dz = z - spawnZ;
        double distanceSquared = dx * dx + dz * dz;
        return Double.isFinite(distanceSquared)
                && distanceSquared >= minimum * minimum
                && distanceSquared <= maximum * maximum;
    }
}
