package com.vissmp.smartgen.generation;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MobSpawnManagerTest {
    @Test
    void rarityIncreasesMobCountWithinGlobalBounds() {
        assertEquals(5, MobSpawnManager.calculateMobCount(5, 20, 0));
        assertEquals(9, MobSpawnManager.calculateMobCount(5, 20, 4));
        assertEquals(20, MobSpawnManager.calculateMobCount(5, 20, 100));
    }

    @Test
    void globalMinimumAndMaximumAreNormalized() {
        assertEquals(1, MobSpawnManager.calculateMobCount(0, 0, 0));
        assertEquals(100, MobSpawnManager.calculateMobCount(150, 200, 1000));
        assertEquals(8, MobSpawnManager.calculateMobCount(8, 3, 0));
    }

    @Test
    void aquaticMobsRequireWaterWhileLandMobsUseGround() {
        assertTrue(MobSpawnManager.requiresWater(EntityType.COD));
        assertTrue(MobSpawnManager.requiresWater(EntityType.AXOLOTL));
        assertTrue(MobSpawnManager.requiresWater(EntityType.TROPICAL_FISH));
        assertFalse(MobSpawnManager.requiresWater(EntityType.ZOMBIE));
        assertFalse(MobSpawnManager.requiresWater(EntityType.COW));
    }

    @Test
    void ordinaryMobsAreSelectableButBossesAndPlayersAreNot() {
        assertTrue(MobSpawnManager.isAllowed(EntityType.ZOMBIE));
        assertTrue(MobSpawnManager.isAllowed(EntityType.COW));
        assertFalse(MobSpawnManager.isAllowed(EntityType.WITHER));
        assertFalse(MobSpawnManager.isAllowed(EntityType.ENDER_DRAGON));
        assertFalse(MobSpawnManager.isAllowed(EntityType.WARDEN));
        assertFalse(MobSpawnManager.isAllowed(EntityType.PLAYER));
    }
}
