package com.vissmp.smartgen.structure;

import org.bukkit.block.BlockFace;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StructureTransformEntityTest {
    @Test void rotatesFractionalEntityPositionAndYaw() {
        var result = StructureTransform.applyEntity(0.5, 1.5, 2, 3, 0,
                StructureRotation.CLOCKWISE_90, Mirror.NONE);
        assertEquals(1.5, result.x(), 0.0001);
        assertEquals(0.5, result.z(), 0.0001);
        assertEquals(90, result.yaw(), 0.001);
    }

    @Test void rotatesEntityYawInAllQuarterTurns() {
        assertEquals(0, StructureTransform.applyEntity(0.5, 0.5, 2, 2, 0,
                StructureRotation.NONE, Mirror.NONE).yaw(), 0.001);
        assertEquals(90, StructureTransform.applyEntity(0.5, 0.5, 2, 2, 0,
                StructureRotation.CLOCKWISE_90, Mirror.NONE).yaw(), 0.001);
        assertEquals(180, Math.abs(StructureTransform.applyEntity(0.5, 0.5, 2, 2, 0,
                StructureRotation.CLOCKWISE_180, Mirror.NONE).yaw()), 0.001);
        assertEquals(-90, StructureTransform.applyEntity(0.5, 0.5, 2, 2, 0,
                StructureRotation.COUNTERCLOCKWISE_90, Mirror.NONE).yaw(), 0.001);
    }

    @Test void mirrorsEntityPositionAndFacing() {
        var result = StructureTransform.applyEntity(0.5, 0.25, 2, 3, 0,
                StructureRotation.NONE, Mirror.LEFT_RIGHT);
        assertEquals(0.5, result.x(), 0.0001);
        assertEquals(2.75, result.z(), 0.0001);
        assertEquals(BlockFace.SOUTH, StructureTransform.transformFacing(
                BlockFace.NORTH, StructureRotation.NONE, Mirror.LEFT_RIGHT));
    }

    @Test void rejectsNonFiniteAndUpperBoundaryEntityCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> StructureTransform.applyEntity(
                2, 0.5, 2, 3, 0, StructureRotation.NONE, Mirror.NONE));
        assertThrows(IllegalArgumentException.class, () -> StructureTransform.applyEntity(
                0.5, 3, 2, 3, 0, StructureRotation.NONE, Mirror.NONE));
        assertThrows(IllegalArgumentException.class, () -> StructureTransform.applyEntity(
                Double.NaN, 0.5, 2, 3, 0, StructureRotation.NONE, Mirror.NONE));
        assertThrows(IllegalArgumentException.class, () -> StructureTransform.applyEntity(
                0.5, 0.5, 2, 3, Float.POSITIVE_INFINITY, StructureRotation.NONE, Mirror.NONE));
    }

    @Test void rejectsEntityCoordinatesOutsideFootprint() {
        assertThrows(IllegalArgumentException.class, () -> StructureTransform.applyEntity(
                -0.1, 0.5, 2, 3, 0, StructureRotation.NONE, Mirror.NONE));
    }
}
