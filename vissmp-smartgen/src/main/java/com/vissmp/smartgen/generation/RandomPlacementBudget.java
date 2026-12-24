package com.vissmp.smartgen.generation;

/** Bounds random-area placement work by both a candidate cap and terrain-sample budget. */
public final class RandomPlacementBudget {
    private RandomPlacementBudget() {}

    public static int maxAttempts(int requestedStructures, int configuredCandidates,
                                  long configuredSampleBudget, long footprintColumns) {
        if (requestedStructures < 1) return 0;
        long requestedAttempts = Math.min(2_000L, (long) requestedStructures * 40L);
        long candidateLimit = Math.max(1L, Math.min(512L, configuredCandidates));
        long sampleBudget = Math.max(1L, Math.min(50_000_000L, configuredSampleBudget));
        long columns = Math.max(1L, footprintColumns);
        long affordableCandidates = Math.max(1L, sampleBudget / columns);
        return (int) Math.min(requestedAttempts, Math.min(candidateLimit, affordableCandidates));
    }
}
