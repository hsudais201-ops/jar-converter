package com.vissmp.smartgen.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.ToDoubleFunction;
import java.util.random.RandomGenerator;

/** Weighted sampling without replacement, preserving rarity proportions at each draw. */
public final class WeightedCandidateOrder {
    private WeightedCandidateOrder() {}

    public static <T> List<T> select(List<T> candidates, ToDoubleFunction<T> weight,
                                     int limit, RandomGenerator random) {
        Objects.requireNonNull(candidates, "Candidates are required.");
        Objects.requireNonNull(weight, "Weight resolver is required.");
        Objects.requireNonNull(random, "Random generator is required.");
        if (limit <= 0 || candidates.isEmpty()) return List.of();

        List<T> remaining = new ArrayList<>();
        for (T candidate : candidates) {
            double value = weight.applyAsDouble(candidate);
            if (Double.isFinite(value) && value > 0) remaining.add(candidate);
        }

        List<T> selected = new ArrayList<>(Math.min(limit, remaining.size()));
        while (!remaining.isEmpty() && selected.size() < limit) {
            double total = 0;
            for (T candidate : remaining) total += weight.applyAsDouble(candidate);
            if (!Double.isFinite(total) || total <= 0) break;

            double roll = random.nextDouble(total);
            int chosen = remaining.size() - 1;
            for (int i = 0; i < remaining.size(); i++) {
                roll -= weight.applyAsDouble(remaining.get(i));
                if (roll < 0) {
                    chosen = i;
                    break;
                }
            }
            selected.add(remaining.remove(chosen));
        }
        return List.copyOf(selected);
    }
}
