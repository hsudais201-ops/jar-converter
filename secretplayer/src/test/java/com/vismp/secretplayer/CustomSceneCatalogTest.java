package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class CustomSceneCatalogTest {
    private Map<String, Object> scene(Object... steps) {
        return Map.of("steps", List.of(steps));
    }
    private Map<String, Object> step(String action) {
        return Map.of("action", action);
    }

    @Test
    void parsesValidSceneAndDefaultsDelayToZero() {
        var warnings = new ArrayList<String>();
        var result = CustomSceneCatalog.parse(Map.of("distant_call", scene(
                step("APPROACH_TARGET"), step("WHISPER"), step("VANISH"))), warnings::add);
        assertTrue(warnings.isEmpty());
        assertEquals(1, result.size());
        assertEquals(0, result.get("distant_call").steps().get(0).delayTicks());
    }

    @Test
    void rejectsBuiltInOverrideAndUnknownActionWithoutAbortingCatalog() {
        var warnings = new ArrayList<String>();
        var result = CustomSceneCatalog.parse(Map.of(
                "visitor", scene(step("VANISH")),
                "bad_scene", scene(step("EXPLODE"), step("VANISH")),
                "valid_scene", scene(step("VANISH"))), warnings::add);
        assertEquals(java.util.Set.of("valid_scene"), result.keySet());
        assertEquals(2, warnings.size());
    }

    @Test
    void rejectsMissingVanishInvalidDelayAndOversizedText() {
        var warnings = new ArrayList<String>();
        var result = CustomSceneCatalog.parse(Map.of(
                "no_vanish", scene(step("WAIT")),
                "bad_delay", scene(Map.of("action", "WAIT", "delay-ticks", 12_001), step("VANISH")),
                "long_text", scene(Map.of("action", "LEAVE_SIGN", "text", "x".repeat(81)), step("VANISH"))),
                warnings::add);
        assertTrue(result.isEmpty());
        assertEquals(3, warnings.size());
    }

    @Test
    void parsesOnlyBoundedWeightsForAcceptedScenes() {
        var warnings = new ArrayList<String>();
        Map<String, Object> definitions = Map.of(
                "weighted_scene", Map.of("weight", 7),
                "invalid_weight", Map.of("weight", 0));
        var weights = CustomSceneCatalog.parseWeights(definitions,
                java.util.Set.of("weighted_scene", "invalid_weight"), warnings::add);
        assertEquals(7, weights.get("weighted_scene"));
        assertEquals(1, weights.get("invalid_weight"));
        assertEquals(1, warnings.size());
    }

    @Test
    void rejectsCaseInsensitiveDuplicateSceneIdsInsteadOfOverwriting() {
        var warnings = new ArrayList<String>();
        var definitions = new java.util.LinkedHashMap<String, Object>();
        definitions.put("QuietCall", scene(step("WAIT"), step("VANISH")));
        definitions.put("quietcall", scene(step("WHISPER"), step("VANISH")));
        var result = CustomSceneCatalog.parse(definitions, warnings::add);
        assertEquals(1, result.size());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("duplicate"));
    }

    @Test
    void customSceneWeightsMatchSceneIdsCaseInsensitively() {
        var warnings = new ArrayList<String>();
        var weights = CustomSceneCatalog.parseWeights(
                Map.of("Weighted_Scene", Map.of("weight", 7)),
                java.util.Set.of("weighted_scene"), warnings::add);
        assertEquals(7, weights.get("weighted_scene"));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void enforcesSceneAndStepLimits() {
        var warnings = new ArrayList<String>();
        var manySteps = new java.util.ArrayList<Map<String, Object>>();
        for (int i = 0; i < 16; i++) manySteps.add(step(i == 15 ? "VANISH" : "WAIT"));
        var definitions = new java.util.LinkedHashMap<String, Object>();
        for (int i = 0; i < 25; i++) definitions.put("custom_" + i, Map.of("steps", manySteps));
        var result = CustomSceneCatalog.parse(definitions, warnings::add);
        assertEquals(CustomSceneCatalog.MAX_TOTAL_STEPS / CustomSceneCatalog.MAX_STEPS_PER_SCENE, result.size());
        assertTrue(warnings.stream().anyMatch(message -> message.contains("limit")));
    }
}
