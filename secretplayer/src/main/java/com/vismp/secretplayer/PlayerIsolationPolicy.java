package com.vismp.secretplayer;

import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/** Pure rules for adapting encounters to whether a player is alone or accompanied. */
public final class PlayerIsolationPolicy {
    public enum Context { ALONE, GROUPED }

    private PlayerIsolationPolicy() {}

    public static Context classify(int nearbyPlayers, int groupedThreshold) {
        if (nearbyPlayers < 0) throw new IllegalArgumentException("nearbyPlayers cannot be negative");
        if (groupedThreshold < 1) throw new IllegalArgumentException("groupedThreshold must be at least 1");
        return nearbyPlayers >= groupedThreshold ? Context.GROUPED : Context.ALONE;
    }

    public static List<String> preferredScenes(Context context, PlayerActivityPolicy.Activity activity) {
        if (context == Context.GROUPED) {
            // In a group, favour quieter scenes that do not rely on a private doorstep encounter.
            return List.of("watcher", "visitor");
        }
        return PlayerActivityPolicy.preferredScenes(activity);
    }

    public static String chooseSceneId(Context context, PlayerActivityPolicy.Activity activity,
                                       Collection<String> recentSceneIds, RandomGenerator random) {
        if (random == null) throw new IllegalArgumentException("random is required");
        List<String> preferred = preferredScenes(context, activity);
        List<String> recent = recentSceneIds == null ? List.of() : List.copyOf(recentSceneIds);
        List<String> candidates = preferred.stream().filter(id -> !recent.contains(id)).toList();
        if (candidates.isEmpty()) {
            candidates = PhantomScene.builtIns().keySet().stream()
                    .filter(id -> !recent.contains(id)).sorted().toList();
        }
        if (candidates.isEmpty()) candidates = preferred;
        return candidates.get(random.nextInt(candidates.size()));
    }
}
