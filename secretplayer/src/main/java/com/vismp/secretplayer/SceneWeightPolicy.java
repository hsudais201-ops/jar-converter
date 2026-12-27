package com.vismp.secretplayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** Weighted custom-scene selection with recent-scene avoidance and bounded weights. */
public final class SceneWeightPolicy {
    private SceneWeightPolicy() { }

    public static PhantomScene choose(Map<String, PhantomScene> scenes,
                                      Map<String, Integer> weights,
                                      List<String> recent,
                                      RandomGenerator random) {
        if (scenes == null || scenes.isEmpty()) return null;
        List<PhantomScene> candidates = new ArrayList<>(scenes.values());
        List<PhantomScene> fresh = candidates.stream()
                .filter(scene -> recent == null || !recent.contains(scene.id()))
                .toList();
        if (!fresh.isEmpty()) candidates = new ArrayList<>(fresh);
        int total = candidates.stream().mapToInt(scene -> boundedWeight(
                weights == null ? null : weights.get(scene.id()))).sum();
        int roll = random.nextInt(total);
        for (PhantomScene scene : candidates) {
            roll -= boundedWeight(weights == null ? null : weights.get(scene.id()));
            if (roll < 0) return scene;
        }
        return candidates.get(candidates.size() - 1);
    }

    public static int boundedWeight(Integer weight) {
        return weight == null ? 1 : Math.max(1, Math.min(100, weight));
    }
}
