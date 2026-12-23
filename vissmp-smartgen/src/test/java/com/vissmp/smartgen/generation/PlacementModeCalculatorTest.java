package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import java.util.OptionalInt;
import static org.junit.jupiter.api.Assertions.*;

class PlacementModeCalculatorTest {
    @Test void landUsesMedianSurfaceBase() {
        assertEquals(OptionalInt.of(66), PlacementModeCalculator.baseY(
                new int[]{64, 65, 64, 66, 65}, 8, 4,
                PlacementModeCalculator.Mode.LAND, 12, 3));
    }

    @Test void skyClearsTheHighestColumnAcrossTheWholeFootprint() {
        assertEquals(OptionalInt.of(78), PlacementModeCalculator.baseY(
                new int[]{64, 65, 66}, 8, 4,
                PlacementModeCalculator.Mode.SKY, 12, 3));
    }

    @Test void undergroundKeepsTheWholeStructureBelowTheLowestSurfaceWithRoof() {
        assertEquals(OptionalInt.of(51), PlacementModeCalculator.baseY(
                new int[]{64, 65, 66}, 10, 4,
                PlacementModeCalculator.Mode.UNDERGROUND, 12, 3));
    }

    @Test void rejectsSteepFootprintsForEveryMode() {
        for (var mode : PlacementModeCalculator.Mode.values()) {
            assertTrue(PlacementModeCalculator.baseY(new int[]{60, 66}, 8, 4, mode, 12, 3).isEmpty());
        }
    }

    @Test void validatesDimensionsAndOffsets() {
        assertTrue(PlacementModeCalculator.baseY(new int[0], 8, 4,
                PlacementModeCalculator.Mode.LAND, 12, 3).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> PlacementModeCalculator.baseY(
                new int[]{64}, 0, 4, PlacementModeCalculator.Mode.LAND, 12, 3));
        assertThrows(IllegalArgumentException.class, () -> PlacementModeCalculator.baseY(
                new int[]{64}, 8, 4, null, 12, 3));
    }
}
