package com.vismp.secretplayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/** Maps observed player activity to scenes that fit the situation. */
public final class PlayerActivityPolicy {
    public enum Activity { EXPLORING, TRAVELLING, MINING, BUILDING, SLEEPING, EATING, USING_CONTAINER, RESTING, IDLE }

    private PlayerActivityPolicy() {}

    public static List<String> preferredScenes(Activity activity) {
        if (activity == null) activity = Activity.IDLE;
        return switch (activity) {
            case EXPLORING -> List.of("watcher", "visitor", "footsteps");
            case TRAVELLING -> List.of("watcher", "visitor", "footsteps");
            case MINING -> List.of("knocker", "visitor_twice");
            case BUILDING -> List.of("doorstep", "visitor");
            case SLEEPING -> List.of("watcher", "whisper", "late_arrival", "doorstep");
            case RESTING -> List.of("watcher", "doorstep");
            case EATING -> List.of("visitor", "watcher");
            case USING_CONTAINER -> List.of("knocker", "visitor_twice");
            case IDLE -> List.of("visitor", "watcher", "knocker");
        };
    }

    /**
     * Selects from activity-matched scenes while avoiding recent scenes where possible.
     * If every preferred scene is recent, it falls back to any non-recent built-in scene.
     */
    public static String chooseSceneId(Activity activity, Collection<String> recentSceneIds,
                                       RandomGenerator random) {
        if (random == null) throw new IllegalArgumentException("random is required");
        List<String> recent = recentSceneIds == null ? List.of() : List.copyOf(recentSceneIds);
        List<String> preferred = preferredScenes(activity);
        List<String> candidates = preferred.stream().filter(id -> !recent.contains(id)).toList();
        if (candidates.isEmpty()) {
            candidates = PhantomScene.builtIns().keySet().stream()
                    .filter(id -> !recent.contains(id)).sorted().toList();
        }
        if (candidates.isEmpty()) candidates = preferred;
        return candidates.get(random.nextInt(candidates.size()));
    }

    /** Backward-compatible selection without repeat history. */
    public static String chooseSceneId(Activity activity, RandomGenerator random) {
        return chooseSceneId(activity, new ArrayList<>(), random);
    }
}
