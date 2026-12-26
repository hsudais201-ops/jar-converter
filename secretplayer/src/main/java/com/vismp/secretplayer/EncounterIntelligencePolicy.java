package com.vismp.secretplayer;

import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/** Bounded, deterministic adaptation to player gaze and repeated encounters. */
public final class EncounterIntelligencePolicy {
    private EncounterIntelligencePolicy() {}

    public static int decayedLevel(int level, long lastEncounterAt, long now,
                                   long decayIntervalMillis) {
        if (level < 0 || level > 3) throw new IllegalArgumentException("level must be 0..3");
        if (decayIntervalMillis < 1) throw new IllegalArgumentException("decay interval must be positive");
        if (lastEncounterAt <= 0 || now <= lastEncounterAt) return level;
        long elapsed = now - lastEncounterAt;
        long decay = elapsed / decayIntervalMillis;
        return (int) Math.max(0, level - Math.min(3, decay));
    }

    public static int nextLevel(int currentLevel) {
        if (currentLevel < 0 || currentLevel > 3) throw new IllegalArgumentException("level must be 0..3");
        return Math.min(3, currentLevel + 1);
    }

    public static double cooldownMultiplier(int familiarityLevel) {
        return switch (familiarityLevel) {
            case 0 -> 1.0;
            case 1 -> 1.2;
            case 2 -> 1.5;
            case 3 -> 2.0;
            default -> throw new IllegalArgumentException("level must be 0..3");
        };
    }

    /** Returns null when the base world/activity policy should remain authoritative. */
    public static String sceneOverride(boolean targetWatching, int familiarityLevel,
                                        Collection<String> recentScenes, RandomGenerator random) {
        if (random == null) throw new IllegalArgumentException("random is required");
        if (familiarityLevel < 0 || familiarityLevel > 3) throw new IllegalArgumentException("level must be 0..3");
        if (!targetWatching && familiarityLevel == 0) return null;
        List<String> preferred = targetWatching || familiarityLevel >= 2
                ? List.of("watcher", "doorstep") : List.of("watcher", "visitor");
        List<String> recent = recentScenes == null ? List.of() : List.copyOf(recentScenes);
        List<String> candidates = preferred.stream().filter(id -> !recent.contains(id)).toList();
        if (candidates.isEmpty()) candidates = preferred;
        return candidates.get(random.nextInt(candidates.size()));
    }
}
