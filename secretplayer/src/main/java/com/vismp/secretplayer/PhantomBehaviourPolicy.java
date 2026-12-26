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

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }
}
