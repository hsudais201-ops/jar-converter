package com.vismp.secretplayer;

import java.util.LinkedHashSet;

/** Bounded, deterministic memory for compromised hiding spots and varied re-approaches. */
final class EncounterMemoryPolicy {
    private static final double[] APPROACH_OFFSETS = {-45.0, -25.0, 25.0, 45.0};

    private EncounterMemoryPolicy() {}

    /** Adds the newest location key and evicts the oldest entries beyond the supplied limit. */
    static void remember(LinkedHashSet<String> history, String locationKey, int maximum) {
        if (history == null || locationKey == null || locationKey.isBlank()
                || maximum < 1 || maximum > 32) {
            throw new IllegalArgumentException("History, location key, and a 1–32 limit are required.");
        }
        history.remove(locationKey);
        history.add(locationKey);
        while (history.size() > maximum) history.remove(history.iterator().next());
    }

    static boolean isCompromised(LinkedHashSet<String> history, String locationKey) {
        return history != null && locationKey != null && history.contains(locationKey);
    }

    /** Stable angle variation, selected from a small set away from the direct last-sighting line. */
    static double approachAngleDegrees(long seed, int discoveryNumber) {
        if (discoveryNumber < 1) throw new IllegalArgumentException("Discovery number must be positive.");
        long mixed = seed ^ (0x9E3779B97F4A7C15L * discoveryNumber);
        mixed ^= mixed >>> 30;
        mixed *= 0xBF58476D1CE4E5B9L;
        mixed ^= mixed >>> 27;
        mixed *= 0x94D049BB133111EBL;
        mixed ^= mixed >>> 31;
        return APPROACH_OFFSETS[(int) Math.floorMod(mixed, APPROACH_OFFSETS.length)];
    }
}
