package com.vissmp.smartgen.generation;

import org.bukkit.Material;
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
    void mobProfilesCanSpawnInStructuresWithoutLootContainersWhenHabitatExists() {
        assertTrue(MobSpawnManager.hasSafeSpawnSpots(true, false));
        assertTrue(MobSpawnManager.hasSafeSpawnSpots(false, true));
        assertFalse(MobSpawnManager.hasSafeSpawnSpots(false, false));
    }

    @Test
    void landSpawnSpotsRejectHazardousFloorsAndDangerousHeadroom() {
        assertTrue(MobSpawnManager.isSafeLandSpawn(true, true, Material.STONE, true, Material.AIR));
        assertFalse(MobSpawnManager.isSafeLandSpawn(true, true, Material.CACTUS, true, Material.AIR));
        assertFalse(MobSpawnManager.isSafeLandSpawn(true, true, Material.MAGMA_BLOCK, true, Material.AIR));
        assertFalse(MobSpawnManager.isSafeLandSpawn(true, true, Material.CAMPFIRE, true, Material.AIR));
        assertFalse(MobSpawnManager.isSafeLandSpawn(true, true, Material.STONE, true, Material.FIRE));
        assertFalse(MobSpawnManager.isSafeLandSpawn(true, true, Material.STONE, true, Material.LAVA));
        assertFalse(MobSpawnManager.isSafeLandSpawn(true, false, Material.STONE, true, Material.AIR));
    }

    @Test
    void aquaticSpawnSpotsRejectLavaAndOtherHazardsAboveWater() {
        assertTrue(MobSpawnManager.isSafeWaterSpawn(Material.WATER, true, Material.WATER));
        assertTrue(MobSpawnManager.isSafeWaterSpawn(Material.WATER, true, Material.AIR));
        assertFalse(MobSpawnManager.isSafeWaterSpawn(Material.WATER, true, Material.LAVA));
        assertFalse(MobSpawnManager.isSafeWaterSpawn(Material.WATER, true, Material.FIRE));
        assertFalse(MobSpawnManager.isSafeWaterSpawn(Material.STONE, true, Material.WATER));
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
