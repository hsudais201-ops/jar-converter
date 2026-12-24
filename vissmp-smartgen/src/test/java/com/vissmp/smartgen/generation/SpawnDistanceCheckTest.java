package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpawnDistanceCheckTest {
    @Test
    void checksHorizontalDistanceWithinInclusiveBounds() {
        assertTrue(SpawnDistanceCheck.contains(3, 4, 0, 0, 5, 5));
        assertTrue(SpawnDistanceCheck.contains(0, 0, 0, 0, 0, 0));
        assertFalse(SpawnDistanceCheck.contains(6, 0, 0, 0, 0, 5));
    }

    @Test
    void rejectsInvalidOrNonFiniteBoundsAndCoordinates() {
        assertFalse(SpawnDistanceCheck.contains(0, 0, 0, 0, 10, 5));
        assertFalse(SpawnDistanceCheck.contains(Double.NaN, 0, 0, 0, 0, 5));
        assertFalse(SpawnDistanceCheck.contains(0, 0, 0, 0, -1, 5));
    }
}
