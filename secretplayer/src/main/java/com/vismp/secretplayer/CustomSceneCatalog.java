package com.vismp.secretplayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Bounded, fail-closed parser for administrator-authored scene definitions. */
public final class CustomSceneCatalog {
    public static final int MAX_SCENES = 24;
    public static final int MAX_STEPS_PER_SCENE = 16;
    public static final int MAX_TOTAL_STEPS = 128;

    private CustomSceneCatalog() { }

    public static Map<String, PhantomScene> parse(Map<?, ?> definitions, Consumer<String> warning) {
        Map<String, PhantomScene> accepted = new LinkedHashMap<>();
        if (definitions == null) return Map.of();
        int totalSteps = 0;
        for (Map.Entry<?, ?> entry : definitions.entrySet()) {
            if (accepted.size() >= MAX_SCENES) {
                warning.accept("Custom scene limit reached (" + MAX_SCENES + "); remaining definitions ignored.");
                break;
            }
            String id = String.valueOf(entry.getKey()).toLowerCase(Locale.ROOT);
            try {
                if (PhantomScene.builtIns().containsKey(id)) {
                    throw new IllegalArgumentException("custom scenes cannot override built-in scene '" + id + "'");
                }
                if (accepted.containsKey(id)) {
                    throw new IllegalArgumentException("duplicate custom scene id '" + id + "' (IDs are case-insensitive)");
                }
                if (!(entry.getValue() instanceof Map<?, ?> definition)) {
                    throw new IllegalArgumentException("definition must be a map");
                }
                Object rawSteps = definition.get("steps");
                if (!(rawSteps instanceof List<?> steps) || steps.isEmpty()
                        || steps.size() > MAX_STEPS_PER_SCENE) {
                    throw new IllegalArgumentException("steps must contain 1-" + MAX_STEPS_PER_SCENE + " entries");
                }
                if (totalSteps + steps.size() > MAX_TOTAL_STEPS) {
                    throw new IllegalArgumentException("total custom step limit (" + MAX_TOTAL_STEPS + ") exceeded");
                }
                List<PhantomScene.Step> parsed = new ArrayList<>();
                for (Object rawStep : steps) {
                    if (!(rawStep instanceof Map<?, ?> step)) {
                        throw new IllegalArgumentException("each step must be a map");
                    }
                    Object rawAction = step.get("action");
                    if (!(rawAction instanceof String actionName)) {
                        throw new IllegalArgumentException("step action is required");
                    }
                    PhantomScene.Action action;
                    try {
                        action = PhantomScene.Action.valueOf(actionName.trim().toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException("unsupported action '" + actionName + "'");
                    }
                    Object rawDelay = step.containsKey("delay-ticks") ? step.get("delay-ticks") : Integer.valueOf(0);
                    if (!(rawDelay instanceof Number delayNumber)) {
                        throw new IllegalArgumentException("delay-ticks must be a number");
                    }
                    int delay = delayNumber.intValue();
                    if (delayNumber.doubleValue() != delay) {
                        throw new IllegalArgumentException("delay-ticks must be a whole number");
                    }
                    Object rawText = step.get("text");
                    if (rawText != null && !(rawText instanceof String)) {
                        throw new IllegalArgumentException("text must be a string");
                    }
                    parsed.add(new PhantomScene.Step(action, delay, (String) rawText));
                }
                PhantomScene scene = new PhantomScene(id, parsed);
                accepted.put(id, scene);
                totalSteps += steps.size();
            } catch (RuntimeException exception) {
                warning.accept("Skipped custom scene '" + id + "': " + exception.getMessage());
            }
        }
        return Map.copyOf(accepted);
    }
    public static Map<String, Integer> parseWeights(Map<String, Object> definitions,
                                                     java.util.Set<String> acceptedIds,
                                                     Consumer<String> warning) {
        Map<String, Integer> weights = new LinkedHashMap<>();
        for (String id : acceptedIds) {
            Object rawDefinition = definitions.entrySet().stream()
                    .filter(entry -> entry.getKey().equalsIgnoreCase(id))
                    .map(Map.Entry::getValue)
                    .findFirst().orElse(null);
            int weight = 1;
            if (rawDefinition instanceof Map<?, ?> definition && definition.containsKey("weight")) {
                Object rawWeight = definition.get("weight");
                if (rawWeight instanceof Number number
                        && number.doubleValue() == number.intValue()
                        && number.intValue() >= 1 && number.intValue() <= 100) {
                    weight = number.intValue();
                } else {
                    warning.accept("Custom scene '" + id + "' has an invalid weight; using 1 (valid range 1-100).");
                }
            }
            weights.put(id, weight);
        }
        return Map.copyOf(weights);
    }

}
