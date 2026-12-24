package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StructureGenerationOverridesTest {
    @Test void acceptsChanceBoundsAndFractions() {
        assertEquals(0, StructureGenerationOverrides.chance(0));
        assertEquals(0.25, StructureGenerationOverrides.chance(0.25));
        assertEquals(1, StructureGenerationOverrides.chance(1));
    }

    @Test void rejectsInvalidChance() {
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.chance(-0.01));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.chance(1.01));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.chance(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.chance(Double.POSITIVE_INFINITY));
    }

    @Test void validatesWorldOverridesAndAllowsExplicitAllWorlds() {
        assertTrue(StructureGenerationOverrides.worlds(java.util.Set.of()).isEmpty());
        assertEquals(java.util.Set.of("world", "world_nether"), StructureGenerationOverrides.worlds(java.util.Set.of("world", "world_nether")));
    }

    @Test void trimsWorldNamesAndRejectsBlankNames() {
        assertEquals(java.util.Set.of("world"), StructureGenerationOverrides.worlds(java.util.Set.of(" world ")));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.worlds(java.util.Set.of("   ")));
    }

    @Test void rejectsUnsafeWorldNames() {
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.worlds(java.util.Set.of("../world")));
        assertThrows(IllegalArgumentException.class, () -> StructureGenerationOverrides.worlds(java.util.Set.of("world,nether")));
    }

    @Test void validatesInclusiveHeightRange() {
        var range = new StructureGenerationOverrides.HeightRange(-64, 320);
        assertTrue(range.contains(-64, 1));
        assertTrue(range.contains(300, 21));
        assertFalse(range.contains(301, 21));
        assertFalse(range.contains(-65, 1));
    }

    @Test void rejectsInvalidHeightRanges() {
        assertThrows(IllegalArgumentException.class, () -> new StructureGenerationOverrides.HeightRange(20, 10));
        assertThrows(IllegalArgumentException.class, () -> new StructureGenerationOverrides.HeightRange(-2049, 0));
        assertThrows(IllegalArgumentException.class, () -> new StructureGenerationOverrides.HeightRange(0, 4097));
    }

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
