package com.vismp.secretplayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.random.RandomGenerator;

/** Pure scene preferences derived from the world's current weather and day cycle. */
public final class WorldConditionsPolicy {
    public enum Weather { CLEAR, RAIN, THUNDER }
    public enum TimeOfDay { DAY, NIGHT }

    private WorldConditionsPolicy() {}

    public static Weather classifyWeather(boolean storm, boolean thundering) {
        if (thundering) return Weather.THUNDER;
        return storm ? Weather.RAIN : Weather.CLEAR;
    }

    /** Minecraft world time is a repeating 24,000-tick day. */
    public static TimeOfDay classifyTime(long worldTime) {
        long time = Math.floorMod(worldTime, 24_000L);
        return time >= 13_000L && time < 23_000L ? TimeOfDay.NIGHT : TimeOfDay.DAY;
    }

    public static List<String> preferredScenes(Weather weather, TimeOfDay time) {
        LinkedHashSet<String> scenes = new LinkedHashSet<>();
        if (weather == Weather.THUNDER) scenes.addAll(List.of("knocker", "visitor_twice", "watcher"));
        else if (weather == Weather.RAIN) scenes.addAll(List.of("watcher", "doorstep"));
        if (time == TimeOfDay.NIGHT) scenes.addAll(List.of("watcher", "visitor_twice", "visitor", "late_arrival", "whisper"));
        else if (time == TimeOfDay.DAY) scenes.addAll(List.of("visitor", "doorstep"));
        return List.copyOf(scenes);
    }

    /**
     * Combines world, environment, isolation and activity preferences in priority order.
     * Recent scenes are removed where possible; the final fallback remains a built-in scene.
     */
    public static String chooseSceneId(Weather weather, TimeOfDay time,
                                       PlayerEnvironmentPolicy.Environment environment,
                                       PlayerIsolationPolicy.Context isolation,
                                       PlayerActivityPolicy.Activity activity,
                                       Collection<String> recentSceneIds,
                                       RandomGenerator random) {
        if (random == null) throw new IllegalArgumentException("random is required");
        LinkedHashSet<String> ordered = new LinkedHashSet<>(preferredScenes(weather, time));
        if (environment != null && environment != PlayerEnvironmentPolicy.Environment.UNKNOWN) {
            ordered.addAll(PlayerEnvironmentPolicy.preferredScenes(environment));
        }
        ordered.addAll(PlayerIsolationPolicy.preferredScenes(isolation, activity));
        List<String> recent = recentSceneIds == null ? List.of() : new ArrayList<>(recentSceneIds);
        List<String> candidates = ordered.stream().filter(id -> !recent.contains(id)).toList();
        if (candidates.isEmpty()) {
            candidates = PhantomScene.builtIns().keySet().stream()
                    .filter(id -> !recent.contains(id)).sorted().toList();
        }
        if (candidates.isEmpty()) candidates = List.copyOf(ordered);
        return candidates.get(random.nextInt(candidates.size()));
    }
}
