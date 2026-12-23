package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StructureEntitySupportTest {
    @Test
    void acceptsOnlySupportedDecorativeEntities() {
        assertTrue(StructureStore.isSupportedEntityType("ARMOR_STAND"));
        assertTrue(StructureStore.isSupportedEntityType("ITEM_FRAME"));
        assertTrue(StructureStore.isSupportedEntityType("GLOW_ITEM_FRAME"));
        assertTrue(StructureStore.isSupportedEntityType("PAINTING"));
        assertFalse(StructureStore.isSupportedEntityType("VILLAGER"));
        assertFalse(StructureStore.isSupportedEntityType("ZOMBIE"));
    }

    @Test
    void acceptsHostilePassiveAquaticAndBossLivingEntityTypes() {
        assertTrue(StructureStore.isSupportedEntityType("ZOMBIE"));
        assertTrue(StructureStore.isSupportedEntityType("CREEPER"));
        assertTrue(StructureStore.isSupportedEntityType("COW"));
        assertTrue(StructureStore.isSupportedEntityType("SHEEP"));
        assertTrue(StructureStore.isSupportedEntityType("VILLAGER"));
        assertTrue(StructureStore.isSupportedEntityType("DOLPHIN"));
        assertTrue(StructureStore.isSupportedEntityType("ENDER_DRAGON"));
        assertFalse(StructureStore.isSupportedEntityType("PLAYER"));
        assertFalse(StructureStore.isSupportedEntityType("BOAT"));
        assertFalse(StructureStore.isSupportedEntityType("NOT_A_REAL_ENTITY"));
    }

    @Test
    void acceptsMobTypesWithSpeciesSpecificStateSupport() {
        assertTrue(StructureStore.isSupportedEntityType("HORSE"));
        assertTrue(StructureStore.isSupportedEntityType("CAT"));
        assertTrue(StructureStore.isSupportedEntityType("WOLF"));
        assertTrue(StructureStore.isSupportedEntityType("RABBIT"));
        assertTrue(StructureStore.isSupportedEntityType("PARROT"));
        assertTrue(StructureStore.isSupportedEntityType("FOX"));
        assertTrue(StructureStore.isSupportedEntityType("AXOLOTL"));
        assertTrue(StructureStore.isSupportedEntityType("FROG"));
        assertTrue(StructureStore.isSupportedEntityType("GOAT"));
        assertTrue(StructureStore.isSupportedEntityType("PANDA"));
        assertTrue(StructureStore.isSupportedEntityType("LLAMA"));
        assertTrue(StructureStore.isSupportedEntityType("TROPICAL_FISH"));
    }

    @Test
    void validatesMobSpecificMetadataSize() {
        assertDoesNotThrow(() -> StructureDataValidator.validateMobData(null));
        assertDoesNotThrow(() -> StructureDataValidator.validateMobData("age: 0"));
        assertThrows(IllegalArgumentException.class, () ->
                StructureDataValidator.validateMobData("x".repeat(16_385)));
    }

    @Test
    void validatesPaintingFacingAndArtSeparatelyFromItemFrameRotation() {
        assertDoesNotThrow(() ->
                StructureStore.validateEntityOrientation("PAINTING", "NORTH", "KEBAB"));
        assertThrows(IllegalArgumentException.class, () ->
                StructureStore.validateEntityOrientation("PAINTING", "NORTH", "NOT_AN_ART"));
        assertThrows(IllegalArgumentException.class, () ->
                StructureStore.validateEntityOrientation("PAINTING", "NOT_A_FACE", "KEBAB"));
    }

    @Test
    void itemFramesStillUseBukkitItemRotationValues() {
        assertDoesNotThrow(() ->
                StructureStore.validateEntityOrientation("ITEM_FRAME", "SOUTH", "CLOCKWISE"));
        assertThrows(IllegalArgumentException.class, () ->
                StructureStore.validateEntityOrientation("ITEM_FRAME", "SOUTH", "KEBAB"));
    }
}
