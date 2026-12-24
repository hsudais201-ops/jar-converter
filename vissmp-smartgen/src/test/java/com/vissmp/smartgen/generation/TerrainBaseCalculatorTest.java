package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import java.util.OptionalInt;
import static org.junit.jupiter.api.Assertions.*;

class TerrainBaseCalculatorTest {
    @Test void choosesMedianSurfacePlusOneRatherThanOneRandomColumn() {
        assertEquals(OptionalInt.of(66),
                TerrainBaseCalculator.baseY(new int[]{64, 65, 64, 66, 65}, 2));
    }

    @Test void averagesTheTwoMiddleHeightsForEvenFootprints() {
        assertEquals(OptionalInt.of(67),
                TerrainBaseCalculator.baseY(new int[]{64, 66, 68, 66}, 4));
    }

    @Test void rejectsFootprintsSteeperThanConfiguredDelta() {
        assertTrue(TerrainBaseCalculator.baseY(new int[]{60, 64, 65}, 4).isEmpty());
        assertEquals(OptionalInt.of(65),
                TerrainBaseCalculator.baseY(new int[]{60, 64, 64}, 4));
    }

    @Test void calculatesEvenMedianCorrectlyBelowZero() {
        assertEquals(OptionalInt.of(-64),
                TerrainBaseCalculator.baseY(new int[]{-65, -64}, 1));
        assertEquals(OptionalInt.of(-63),
                TerrainBaseCalculator.baseY(new int[]{-64, -63}, 1));
    }

    @Test void handlesEmptyInputAndRejectsInvalidArguments() {
        assertTrue(TerrainBaseCalculator.baseY(new int[0], 2).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> TerrainBaseCalculator.baseY(null, 2));
        assertThrows(IllegalArgumentException.class,
                () -> TerrainBaseCalculator.baseY(new int[]{1}, -1));
    }

    @Test void doesNotMutateTheSuppliedHeightArray() {
        int[] heights = {68, 64, 66};
        TerrainBaseCalculator.baseY(heights, 4);
        assertArrayEquals(new int[]{68, 64, 66}, heights);
    }
}
