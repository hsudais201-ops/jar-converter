package com.vismp.secretplayer;

/** Small deterministic rules for stalking reactions; contains no Bukkit dependencies. */
final class PhantomBehaviourPolicy {
    private PhantomBehaviourPolicy() {}

    /** Hide immediately when watched; reveal only after the required consecutive look-away samples. */
    static boolean shouldBeVisible(boolean watched, int consecutiveLookAway, int requiredLookAway) {
        if (requiredLookAway < 1 || consecutiveLookAway < 0) {
            throw new IllegalArgumentException("Look-away counters must be non-negative and threshold positive.");
        }
        return !watched && consecutiveLookAway >= requiredLookAway;
    }

    /** True when horizontal target movement is directed toward the phantom by the required cosine. */
    static boolean isMovingToward(double targetDeltaX, double targetDeltaZ,
                                  double actorFromTargetX, double actorFromTargetZ,
                                  double minimumMovement, double minimumAlignment) {
        if (!finite(targetDeltaX, targetDeltaZ, actorFromTargetX, actorFromTargetZ,
                minimumMovement, minimumAlignment) || minimumMovement < 0
                || minimumAlignment < -1 || minimumAlignment > 1) {
            throw new IllegalArgumentException("Movement values must be finite and thresholds valid.");
        }
        double movementLength = Math.hypot(targetDeltaX, targetDeltaZ);
        double actorLength = Math.hypot(actorFromTargetX, actorFromTargetZ);
        if (movementLength < minimumMovement || movementLength < 1.0E-9 || actorLength < 1.0E-9) return false;
        double alignment = (targetDeltaX * actorFromTargetX + targetDeltaZ * actorFromTargetZ)
                / (movementLength * actorLength);
        return alignment >= minimumAlignment;
    }

    static double preferredStalkDistance(boolean targetMoving, boolean recentlyDiscovered) {
        if (targetMoving && recentlyDiscovered) return 3.45;
        if (targetMoving) return 3.2;
        if (recentlyDiscovered) return 3.0;
        return 2.65;
    }

    static double[] orbitPoint(double targetX, double targetZ, double lastSeenX, double lastSeenZ,
                               int side, double radius) {
        return orbitPoint(targetX, targetZ, lastSeenX, lastSeenZ, side, radius, 0.0);
    }

    /** Selects a side orbit with a small learned angular variation around the last sighting line. */
    static double[] orbitPoint(double targetX, double targetZ, double lastSeenX, double lastSeenZ,
                               int side, double radius, double angleOffsetDegrees) {
        if (!finite(targetX, targetZ, lastSeenX, lastSeenZ, radius, angleOffsetDegrees)
                || radius <= 0 || Math.abs(angleOffsetDegrees) > 60
                || (side != -1 && side != 1)) {
            throw new IllegalArgumentException("Orbit coordinates, side, radius, and angle must be valid.");
        }
        double dx = lastSeenX - targetX;
        double dz = lastSeenZ - targetZ;
        double length = Math.hypot(dx, dz);
        if (length < 1.0E-9) { dx = 0; dz = 1; length = 1; }
        double baseAngle = Math.atan2(dz, dx);
        double angle = baseAngle + Math.toRadians(angleOffsetDegrees);
        double nx = Math.cos(angle), nz = Math.sin(angle);
        return new double[] { targetX + (-nz * side) * radius, targetZ + (nx * side) * radius };
    }

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }
}
