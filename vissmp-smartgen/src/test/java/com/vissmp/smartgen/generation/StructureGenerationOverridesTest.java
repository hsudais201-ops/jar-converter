package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StructureGenerationOverridesTest {
    @Test void acceptsValidSpacingIncludingZero() {
        assertEquals(0, StructureGenerationOverrides.spacing(0));
        assertEquals(125.5, StructureGenerationOverrides.spacing(125.5));
        assertEquals(1_000_000, StructureGenerationOverrides.spacing(1_000_000));
    }

    @Test void rejectsInvalidSpacing() {
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.spacing(-1));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.spacing(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.spacing(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.spacing(1_000_001));
    }

    @Test void normalizesAndValidatesRotation() {
        assertEquals("CLOCKWISE_90", StructureGenerationOverrides.rotation("clockwise_90"));
        assertEquals("RANDOM", StructureGenerationOverrides.rotation(" random "));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.rotation("SIDEWAYS"));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.rotation(" "));
    }
}
