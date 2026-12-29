package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WorldConditionsPolicyTest {
    @Test
    void thunderTakesPrecedenceOverRain() {
        assertEquals(WorldConditionsPolicy.Weather.THUNDER,
                WorldConditionsPolicy.classifyWeather(true, true));
        assertEquals(WorldConditionsPolicy.Weather.RAIN,
                WorldConditionsPolicy.classifyWeather(true, false));
        assertEquals(WorldConditionsPolicy.Weather.CLEAR,
                WorldConditionsPolicy.classifyWeather(false, false));
        assertEquals(WorldConditionsPolicy.Weather.THUNDER,
                WorldConditionsPolicy.classifyWeather(false, true));
    }

    @Test
    void classifiesMinecraftDayAndNightBoundaries() {
        assertEquals(WorldConditionsPolicy.TimeOfDay.DAY, WorldConditionsPolicy.classifyTime(0));
        assertEquals(WorldConditionsPolicy.TimeOfDay.DAY, WorldConditionsPolicy.classifyTime(12_999));
        assertEquals(WorldConditionsPolicy.TimeOfDay.NIGHT, WorldConditionsPolicy.classifyTime(13_000));
        assertEquals(WorldConditionsPolicy.TimeOfDay.NIGHT, WorldConditionsPolicy.classifyTime(22_999));
        assertEquals(WorldConditionsPolicy.TimeOfDay.DAY, WorldConditionsPolicy.classifyTime(23_000));
        assertEquals(WorldConditionsPolicy.TimeOfDay.DAY, WorldConditionsPolicy.classifyTime(24_000));
        assertEquals(WorldConditionsPolicy.TimeOfDay.NIGHT, WorldConditionsPolicy.classifyTime(-11_000));
    }

    @Test
    void weatherAndNightPreferencesAreCombinedWithoutDuplicates() {
        assertEquals(List.of("knocker", "visitor_twice", "watcher", "visitor", "late_arrival", "whisper"),
                WorldConditionsPolicy.preferredScenes(WorldConditionsPolicy.Weather.THUNDER,
                        WorldConditionsPolicy.TimeOfDay.NIGHT));
        assertEquals(List.of("watcher", "doorstep", "visitor"),
                WorldConditionsPolicy.preferredScenes(WorldConditionsPolicy.Weather.RAIN,
                        WorldConditionsPolicy.TimeOfDay.DAY));
    }

    @Test
    void recentScenesAreAvoidedAcrossCombinedPreferences() {
        for (int i = 0; i < 100; i++) {
            String chosen = WorldConditionsPolicy.chooseSceneId(
                    WorldConditionsPolicy.Weather.THUNDER, WorldConditionsPolicy.TimeOfDay.NIGHT,
                    PlayerEnvironmentPolicy.Environment.OUTDOORS,
                    PlayerIsolationPolicy.Context.ALONE, PlayerActivityPolicy.Activity.MINING,
                    List.of("knocker", "visitor_twice", "watcher", "visitor"),
                    new Random(i));
            assertTrue(List.of("doorstep", "late_arrival", "whisper").contains(chosen));
        }
    }

    @Test
    void unknownEnvironmentStillUsesWorldAndBasePreferences() {
        String chosen = WorldConditionsPolicy.chooseSceneId(
                WorldConditionsPolicy.Weather.RAIN, WorldConditionsPolicy.TimeOfDay.DAY,
                PlayerEnvironmentPolicy.Environment.UNKNOWN,
                PlayerIsolationPolicy.Context.GROUPED, PlayerActivityPolicy.Activity.IDLE,
                List.of(), new Random(4));
        assertTrue(List.of("watcher", "doorstep", "visitor").contains(chosen));
    }

    @Test
    void fallsBackToAnyBuiltInWhenAllCombinedPreferencesAreRecent() {
        String chosen = WorldConditionsPolicy.chooseSceneId(
                WorldConditionsPolicy.Weather.THUNDER, WorldConditionsPolicy.TimeOfDay.NIGHT,
                PlayerEnvironmentPolicy.Environment.UNDERGROUND,
                PlayerIsolationPolicy.Context.ALONE, PlayerActivityPolicy.Activity.MINING,
                List.of("knocker", "visitor_twice", "watcher", "visitor", "doorstep", "late_arrival"),
                new Random(3));
        assertTrue(PhantomScene.builtIns().containsKey(chosen));
    }
}
