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

    /** Records a meaningful player-facing sector, keeping the most recently investigated sectors. */
    static void rememberSearchDirection(LinkedHashSet<Integer> history, int sector, int maximum) {
        if (history == null || sector < 0 || sector > 7 || maximum < 1 || maximum > 16) {
            throw new IllegalArgumentException("Search history, sector 0–7, and a 1–16 limit are required.");
        }
        history.remove(sector);
        history.add(sector);
        while (history.size() > maximum) history.remove(history.iterator().next());
    }

    /** Converts a horizontal direction vector into one of eight compass sectors. */
    static int directionSector(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z) || Math.hypot(x, z) < 1.0E-9) {
            throw new IllegalArgumentException("A finite, non-zero horizontal direction is required.");
        }
        double degrees = Math.toDegrees(Math.atan2(z, x));
        return Math.floorMod((int) Math.round(degrees / 45.0), 8);
    }

    /**
     * Chooses an orbit offset whose resulting approach sector is least recently investigated.
     * baseBearingDegrees is the target-to-orbit bearing before the offset is applied.
     */
    static double chooseApproachOffset(double baseBearingDegrees, int side,
                                       LinkedHashSet<Integer> recentSearchDirections,
                                       long seed, int discoveryNumber) {
        if (!Double.isFinite(baseBearingDegrees) || (side != -1 && side != 1)
                || discoveryNumber < 1) {
            throw new IllegalArgumentException("Bearing, orbit side, and discovery number must be valid.");
        }
        long mixed = seed ^ (0x9E3779B97F4A7C15L * discoveryNumber);
        mixed ^= mixed >>> 30;
        mixed *= 0xBF58476D1CE4E5B9L;
        mixed ^= mixed >>> 27;
        mixed *= 0x94D049BB133111EBL;
        mixed ^= mixed >>> 31;
        int start = (int) Math.floorMod(mixed, APPROACH_OFFSETS.length);
        double bestOffset = APPROACH_OFFSETS[start];
        int bestRecency = Integer.MAX_VALUE;
        for (int i = 0; i < APPROACH_OFFSETS.length; i++) {
            double offset = APPROACH_OFFSETS[(start + i) % APPROACH_OFFSETS.length];
            double finalBearing = baseBearingDegrees + offset + side * 90.0;
            int sector = Math.floorMod((int) Math.round(finalBearing / 45.0), 8);
            int recency = recentSearchDirections == null ? -1
                    : indexOf(recentSearchDirections, sector);
            if (recency < 0) recency = -1;
            if (recency < bestRecency) {
                bestRecency = recency;
                bestOffset = offset;
            }
            if (bestRecency == -1) break;
        }
        return bestOffset;
    }

    private static int indexOf(LinkedHashSet<Integer> history, int value) {
        int index = 0;
        for (int item : history) {
            if (item == value) return index;
            index++;
        }
        return -1;
    }

    /** Legacy deterministic variation retained for callers that do not have search observations. */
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
