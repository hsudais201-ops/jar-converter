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
    void rejectsInvalidPaintingFacingBeforeResolvingRegistryBackedArt() {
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
