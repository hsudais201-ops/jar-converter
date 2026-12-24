package com.vissmp.smartgen.generation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Builds a deterministic, nearest-first and bounded set of manual placement candidates. */
public final class ManualPlacementSearch {
    public record Offset(int x, int z, int distanceSquared) {}

    private ManualPlacementSearch() {}

    public static List<Offset> offsets(int radius, int step, int maxCandidates) {
        int boundedRadius = Math.max(0, Math.min(64, radius));
        int boundedStep = Math.max(1, Math.min(8, step));
        int boundedLimit = Math.max(1, Math.min(512, maxCandidates));
        List<Offset> candidates = new ArrayList<>();
        candidates.add(new Offset(0, 0, 0));
        for (int x = -boundedRadius; x <= boundedRadius; x += boundedStep) {
            for (int z = -boundedRadius; z <= boundedRadius; z += boundedStep) {
                if (x == 0 && z == 0) continue;
                int distanceSquared = x * x + z * z;
                if (distanceSquared <= boundedRadius * boundedRadius)
                    candidates.add(new Offset(x, z, distanceSquared));
            }
        }
        candidates.sort(Comparator.comparingInt(Offset::distanceSquared));
        if (candidates.size() > boundedLimit)
            candidates = new ArrayList<>(candidates.subList(0, boundedLimit));
        return List.copyOf(candidates);
    }
}
