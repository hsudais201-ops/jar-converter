package com.vissmp.smartgen;

import com.vissmp.smartgen.generation.WorldBorderCheck;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldBorderCheckTest {
    @Test void acceptsFootprintInsideBorder() {
        assertTrue(WorldBorderCheck.contains(0, 0, 100, 5, -10, -10, 20, 20));
    }

    @Test void rejectsFootprintCrossingBorder() {
        assertFalse(WorldBorderCheck.contains(0, 0, 100, 0, 40, -2, 20, 4));
    }

    @Test void appliesConfiguredPadding() {
        assertFalse(WorldBorderCheck.contains(0, 0, 100, 10, -41, -2, 20, 4));
        assertTrue(WorldBorderCheck.contains(0, 0, 100, 10, -40, -2, 20, 4));
    }

    @Test void treatsTheFarBorderEdgeAsExclusive() {
        assertTrue(WorldBorderCheck.contains(0, 0, 100, 0, 49, 0, 1, 1));
        assertFalse(WorldBorderCheck.contains(0, 0, 100, 0, 50, 0, 1, 1));
        assertTrue(WorldBorderCheck.contains(0, 0, 100, 10, 39, 0, 1, 1));
        assertFalse(WorldBorderCheck.contains(0, 0, 100, 10, 40, 0, 1, 1));
    }

    @Test void rejectsInvalidDimensionsAndNumbers() {
        assertFalse(WorldBorderCheck.contains(0, 0, 100, 0, 0, 0, 0, 1));
        assertFalse(WorldBorderCheck.contains(Double.NaN, 0, 100, 0, 0, 0, 1, 1));
        assertFalse(WorldBorderCheck.contains(0, 0, 100, -1, 0, 0, 1, 1));
    }
}
