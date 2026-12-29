package com.vismp.secretplayer;

/** Stable per-phantom stalking variation; pure and deterministic for repeatable tests. */
final class StalkPersonalityPolicy {
    private StalkPersonalityPolicy() {}

    record Profile(double distanceOffset, int pauseChanceBonus, int watchChancePercent,
                   int minimumWatchUpdates, int maximumWatchUpdates) {}

    static Profile profile(int identityHash) {
        long mixed = mix(identityHash * 0x9E3779B97F4A7C15L);
        int style = (int) Long.remainderUnsigned(mixed, 5L);
        return switch (style) {
            case 0 -> new Profile(-0.30, -3, 5, 2, 4);
            case 1 -> new Profile(-0.10, 0, 8, 2, 5);
            case 2 -> new Profile(0.00, 2, 11, 3, 6);
            case 3 -> new Profile(0.20, 4, 14, 3, 7);
            default -> new Profile(0.35, 5, 17, 4, 8);
        };
    }

    static double preferredDistance(double baseDistance, Profile profile) {
        if (!Double.isFinite(baseDistance) || profile == null) {
            throw new IllegalArgumentException("Distance and personality must be valid.");
        }
        return Math.max(2.1, Math.min(3.6, baseDistance + profile.distanceOffset()));
    }

    /** A deterministic chance to hold position and watch from the 4–8 block band. */
    static int distantWatchDuration(long seed, int sample, Profile profile) {
        if (sample < 0 || profile == null) {
            throw new IllegalArgumentException("Sample and personality must be valid.");
        }
        long value = mix(seed ^ (0xD1B54A32D192ED03L * (sample + 1L)));
        if (Long.remainderUnsigned(value, 100L) >= profile.watchChancePercent()) return 0;
        long duration = mix(value ^ 0x94D049BB133111EBL);
        int span = profile.maximumWatchUpdates() - profile.minimumWatchUpdates() + 1;
        return profile.minimumWatchUpdates() + (int) Long.remainderUnsigned(duration, span);
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
