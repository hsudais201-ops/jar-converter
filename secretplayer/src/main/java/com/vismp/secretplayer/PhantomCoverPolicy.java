package com.vismp.secretplayer;

import java.util.List;

/** Pure selection rules for local hiding spots used by a stalking phantom. */
final class PhantomCoverPolicy {
    private PhantomCoverPolicy() {}

    record Candidate(double x, double z, double targetDistance,
                     boolean safe, boolean concealed, boolean recentlyUsed) {}

    /** Selects a concealed safe position, favouring a readable but not too-close distance. */
    static Candidate choose(List<Candidate> candidates) {
        if (candidates == null || candidates.isEmpty()) return null;
        Candidate best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Candidate candidate : candidates) {
            if (candidate == null || !candidate.safe() || !candidate.concealed()
                    || candidate.recentlyUsed() || !Double.isFinite(candidate.x())
                    || !Double.isFinite(candidate.z()) || !Double.isFinite(candidate.targetDistance())
                    || candidate.targetDistance() < 2.5 || candidate.targetDistance() > 9.0) continue;
            double score = 10.0 - Math.abs(candidate.targetDistance() - 5.0);
            if (score > bestScore || (score == bestScore && best != null
                    && (candidate.x() < best.x()
                    || (candidate.x() == best.x() && candidate.z() < best.z())))) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }
}
