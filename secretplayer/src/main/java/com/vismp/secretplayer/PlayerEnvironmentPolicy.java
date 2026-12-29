package com.vismp.secretplayer;

import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/** Pure scene-selection rules for coarse player surroundings. */
public final class PlayerEnvironmentPolicy {
    public enum Environment { OUTDOORS, SHELTERED, UNDERGROUND, UNKNOWN }

    private PlayerEnvironmentPolicy() {}

    public static Environment classify(boolean chunkLoaded, int surfaceGapBlocks, int undergroundThreshold) {
        if (undergroundThreshold < 1) {
            throw new IllegalArgumentException("undergroundThreshold must be at least 1");
        }
        if (!chunkLoaded) return Environment.UNKNOWN;
        if (surfaceGapBlocks <= 0) return Environment.OUTDOORS;
        if (surfaceGapBlocks >= undergroundThreshold) return Environment.UNDERGROUND;
        return Environment.SHELTERED;
    }

    public static List<String> preferredScenes(Environment environment) {
        if (environment == null) environment = Environment.UNKNOWN;
        return switch (environment) {
            case OUTDOORS -> List.of("watcher", "visitor");
            case SHELTERED -> List.of("knocker", "doorstep", "visitor");
            case UNDERGROUND -> List.of("visitor_twice", "knocker", "watcher");
            case UNKNOWN -> List.of();
        };
    }

    public static String chooseSceneId(Environment environment,
                                       PlayerIsolationPolicy.Context isolation,
                                       PlayerActivityPolicy.Activity activity,
                                       Collection<String> recentSceneIds,
                                       RandomGenerator random) {
        if (random == null) throw new IllegalArgumentException("random is required");
        if (environment == null || environment == Environment.UNKNOWN) {
            return PlayerIsolationPolicy.chooseSceneId(isolation, activity, recentSceneIds, random);
        }
        List<String> recent = recentSceneIds == null ? List.of() : List.copyOf(recentSceneIds);
        List<String> preferred = preferredScenes(environment);
        List<String> candidates = preferred.stream().filter(id -> !recent.contains(id)).toList();
        if (candidates.isEmpty()) {
            candidates = PhantomScene.builtIns().keySet().stream()
                    .filter(id -> !recent.contains(id)).sorted().toList();
        }
        if (candidates.isEmpty()) candidates = preferred;
        return candidates.get(random.nextInt(candidates.size()));
    }
}
