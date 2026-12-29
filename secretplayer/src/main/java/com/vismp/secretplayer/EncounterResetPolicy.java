package com.vismp.secretplayer;

/** Pure, deterministic timing rules for ending stale stalking encounters. */
final class EncounterResetPolicy {
    private EncounterResetPolicy() {}

    /**
     * Returns a bounded delay in 10-tick updates (two updates per second).
     * The delay is deterministic for the same session seed and discovery count.
     */
    static int abandonmentUpdates(long seed, int discoveries, int minimumSeconds, int maximumSeconds) {
        if (discoveries < 1 || minimumSeconds < 1 || maximumSeconds < minimumSeconds
                || maximumSeconds > 120) {
            throw new IllegalArgumentException("Invalid encounter abandonment bounds.");
        }
        long mixed = mix(seed ^ (0x9E3779B97F4A7C15L * discoveries));
        int seconds = minimumSeconds
                + (int) Long.remainderUnsigned(mixed, maximumSeconds - minimumSeconds + 1L);
        return seconds * 2;
    }

    static boolean shouldAbandon(int discoveries, int threshold) {
        if (discoveries < 0 || threshold < 1) {
            throw new IllegalArgumentException("Discovery count and threshold must be valid.");
        }
        return discoveries >= threshold;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
