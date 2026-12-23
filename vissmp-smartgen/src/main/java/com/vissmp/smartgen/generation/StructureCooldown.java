package com.vissmp.smartgen.generation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Pure helper for avoiding repetitive structure choices without changing rarity weights. */
public final class StructureCooldown {
    private StructureCooldown() {}

    /**
     * Excludes candidates used in the last {@code cooldown} successful placements.
     * If filtering would remove every candidate, returns the original pool so that
     * a small structure library can still generate.
     */
    public static <T> List<T> filter(List<T> candidates, Function<T, String> name,
                                     Collection<String> recentOldestFirst, int cooldown) {
        if (candidates == null || name == null || recentOldestFirst == null)
            throw new IllegalArgumentException("Candidates, name resolver and history are required.");
        if (cooldown <= 0 || candidates.size() <= 1) return new ArrayList<>(candidates);

        List<String> history = new ArrayList<>(recentOldestFirst);
        int from = Math.max(0, history.size() - cooldown);
        Set<String> excluded = new HashSet<>(history.subList(from, history.size()));
        if (excluded.isEmpty()) return new ArrayList<>(candidates);

        List<T> filtered = new ArrayList<>();
        for (T candidate : candidates) {
            String candidateName = name.apply(candidate);
            if (candidateName != null && !excluded.contains(candidateName)) filtered.add(candidate);
        }
        return filtered.isEmpty() ? new ArrayList<>(candidates) : filtered;
    }
}
