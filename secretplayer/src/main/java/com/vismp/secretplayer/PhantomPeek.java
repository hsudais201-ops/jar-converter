package com.vismp.secretplayer;

import java.util.List;

/** Pure geometry and bounded candidate scoring for cover peeks. */
final class PhantomPeek {
    private PhantomPeek() {}
    record Offset(double x, double z) {}
    record Candidate(double x, double z, double targetDistance,
                     boolean safe, boolean clearView, boolean recentlyUsed) {}

    static Offset[] sideOffsets(double fromX, double fromZ, double targetX, double targetZ, double distance) {
        if (!Double.isFinite(fromX) || !Double.isFinite(fromZ) || !Double.isFinite(targetX)
                || !Double.isFinite(targetZ) || !Double.isFinite(distance) || distance <= 0) {
            throw new IllegalArgumentException("Peek coordinates must be finite and distance positive.");
        }
        double dx=targetX-fromX, dz=targetZ-fromZ;
        double length=Math.hypot(dx,dz);
        if(length<1.0E-6){dx=0;dz=1;length=1;}
        double sideX=-dz/length, sideZ=dx/length;
        return new Offset[]{new Offset(sideX*distance,sideZ*distance),
                new Offset(-sideX*distance,-sideZ*distance)};
    }

    /** Chooses a safe, visible, non-recent candidate nearest the preferred viewing distance. */
    static Candidate choose(List<Candidate> candidates) {
        if (candidates == null || candidates.isEmpty()) return null;
        Candidate best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Candidate candidate : candidates) {
            if (candidate == null || !candidate.safe() || !candidate.clearView()
                    || !Double.isFinite(candidate.x()) || !Double.isFinite(candidate.z())
                    || !Double.isFinite(candidate.targetDistance()) || candidate.targetDistance() < 0
                    || candidate.recentlyUsed()) continue;
            double score = 10.0 - Math.abs(candidate.targetDistance() - 3.5);
            if (score > bestScore || (score == bestScore && best != null
                    && (candidate.x() < best.x() || (candidate.x() == best.x() && candidate.z() < best.z())))) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }
}
