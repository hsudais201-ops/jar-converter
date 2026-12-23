package com.vissmp.smartgen.loot;

import org.junit.jupiter.api.Test;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class LootRarityTest {
    @Test
    void automaticallyRecognizesLootContainers() {
        assertTrue(LootRandomizer.isLootContainer(org.bukkit.Material.CHEST));
        assertTrue(LootRandomizer.isLootContainer(org.bukkit.Material.TRAPPED_CHEST));
        assertTrue(LootRandomizer.isLootContainer(org.bukkit.Material.BARREL));
        assertTrue(LootRandomizer.isLootContainer(org.bukkit.Material.SHULKER_BOX));
        assertTrue(LootRandomizer.isLootContainer(org.bukkit.Material.BLUE_SHULKER_BOX));
        assertFalse(LootRandomizer.isLootContainer(org.bukkit.Material.HOPPER));
        assertFalse(LootRandomizer.isLootContainer(org.bukkit.Material.FURNACE));
    }

    @Test
    void usesMinecraftRarityWeightBandsInOrder() {
        assertEquals(LootRarity.COMMON, LootRarity.fromRoll(0, 70, 22, 7, 1));
        assertEquals(LootRarity.COMMON, LootRarity.fromRoll(69, 70, 22, 7, 1));
        assertEquals(LootRarity.UNCOMMON, LootRarity.fromRoll(70, 70, 22, 7, 1));
        assertEquals(LootRarity.RARE, LootRarity.fromRoll(92, 70, 22, 7, 1));
        assertEquals(LootRarity.EPIC, LootRarity.fromRoll(99, 70, 22, 7, 1));
    }

    @Test
    void seededRandomRollAlwaysReturnsAConfiguredTier() {
        for (int i = 0; i < 100; i++) {
            assertNotNull(LootRarity.roll(new Random(i), 70, 22, 7, 1));
        }
    }

    @Test
    void rejectsInvalidWeightsAndRolls() {
        assertThrows(IllegalArgumentException.class, () -> LootRarity.fromRoll(0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> LootRarity.fromRoll(0, -1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> LootRarity.fromRoll(100, 70, 22, 7, 1));
    }

    @Test
    void supportsSingleTierTables() {
        assertEquals(LootRarity.EPIC, LootRarity.fromRoll(0, 0, 0, 0, 5));
        assertEquals(LootRarity.EPIC, LootRarity.fromRoll(4, 0, 0, 0, 5));
    }
}
