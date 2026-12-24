package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class StructureDataValidatorTest {
    private static StructureStore.BlockEntry block(int x, int y, int z) {
        return new StructureStore.BlockEntry(x, y, z, "minecraft:stone", null, null);
    }

    @Test void acceptsValidStructure() {
        assertDoesNotThrow(() -> StructureDataValidator.validate(
                "castle_1", 2, 3, 4, List.of(block(0, 0, 0), block(1, 2, 3)), 1, Set.of()));
    }

    @Test void rejectsInvalidDimensionsAndExcessiveVolume() {
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 0, 1, 1, List.of(block(0, 0, 0)), 1, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 512, 512, 512, List.of(block(0, 0, 0)), 1, Set.of()));
    }

    @Test void rejectsOutOfBoundsAndDuplicateCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 2, 2, 2, List.of(block(2, 0, 0)), 1, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 2, 2, 2, List.of(block(0, 0, 0), block(0, 0, 0)), 1, Set.of()));
    }

    @Test void rejectsInvalidNamesRarityBlockDataAndSigns() {
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "../castle", 1, 1, 1, List.of(block(0, 0, 0)), 1, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 1, 1, 1, List.of(block(0, 0, 0)), Double.NaN, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 1, 1, 1, List.of(new StructureStore.BlockEntry(0,0,0," ",null,null)), 1, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 1, 1, 1, List.of(new StructureStore.BlockEntry(0,0,0,"minecraft:oak_sign",null,new String[]{"one"})), 1, Set.of()));
    }

    @Test void validatesEntityItemPayloadBoundsAndEncoding() {
        assertDoesNotThrow(() -> StructureDataValidator.validateEntityItemData("AQ=="));
        assertThrows(IllegalArgumentException.class,
                () -> StructureDataValidator.validateEntityItemData("not base64"));
        assertThrows(IllegalArgumentException.class,
                () -> StructureDataValidator.validateEntityItemData("A".repeat(2_000_001)));
    }

    @Test void permitsMissingItemPayloadOnlyWhenOptional() {
        assertDoesNotThrow(() -> StructureDataValidator.validateEntityItemData(null, false));
        assertDoesNotThrow(() -> StructureDataValidator.validateEntityItemData("", false));
        assertThrows(IllegalArgumentException.class,
                () -> StructureDataValidator.validateEntityItemData(null, true));
    }

    @Test void entityCoordinatesUseHalfOpenStructureBounds() {
        assertTrue(StructureDataValidator.isEntityWithinBounds(0, 0, 0, 2, 3, 4));
        assertTrue(StructureDataValidator.isEntityWithinBounds(1.999, 2.999, 3.999, 2, 3, 4));
        assertFalse(StructureDataValidator.isEntityWithinBounds(2, 1, 1, 2, 3, 4));
        assertFalse(StructureDataValidator.isEntityWithinBounds(1, 3, 1, 2, 3, 4));
        assertFalse(StructureDataValidator.isEntityWithinBounds(1, 1, 4, 2, 3, 4));
        assertFalse(StructureDataValidator.isEntityWithinBounds(-0.001, 1, 1, 2, 3, 4));
        assertFalse(StructureDataValidator.isEntityWithinBounds(Double.NaN, 1, 1, 2, 3, 4));
    }

    @Test void rejectsInvalidInventoryPayload() {
        assertThrows(IllegalArgumentException.class, () -> StructureDataValidator.validate(
                "castle", 1, 1, 1, List.of(new StructureStore.BlockEntry(0,0,0,"minecraft:chest","not base64",null)), 1, Set.of()));
    }
}
