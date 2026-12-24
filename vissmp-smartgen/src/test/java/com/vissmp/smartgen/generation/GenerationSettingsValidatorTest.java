package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GenerationSettingsValidatorTest {
    @Test void parsesChanceAndDistanceSettings() {
        var chance = GenerationSettingsValidator.parse("chance", "0.25");
        assertEquals("generation.chance-per-chunk", chance.path());
        assertEquals(0.25, (Double) chance.value(), 0.00001);
        assertEquals("generation.min-spacing", GenerationSettingsValidator.parse("spacing", "120").path());
        assertEquals(800.0, (Double) GenerationSettingsValidator.parse("mindistance", "800").value());
    }

    @Test void rejectsInvalidNumericRangesAndNan() {
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("chance", "1.2"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("chance", "NaN"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("spacing", "-1"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("terrain", "65"));
    }

    @Test void parsesAndBoundsPlacementAttemptsAndCandidateCount() {
        var attempts = GenerationSettingsValidator.parse("attempts", "8");
        assertEquals("generation.placement-attempts-per-structure", attempts.path());
        assertEquals(8, attempts.value());
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("attempts", "0"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("attempts", "17"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("attempts", "2.5"));

        var candidates = GenerationSettingsValidator.parse("candidates", "10");
        assertEquals("generation.max-candidates-per-chunk", candidates.path());
        assertEquals(10, candidates.value());
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("candidates", "0"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("candidates", "21"));
    }

    @Test void parsesAndValidatesRepeatCooldown() {
        var cooldown = GenerationSettingsValidator.parse("repeatcooldown", "5");
        assertEquals("generation.structure-repeat-cooldown", cooldown.path());
        assertEquals(5, cooldown.value());
        assertEquals(0, GenerationSettingsValidator.parse("repeatcooldown", "0").value());
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("repeatcooldown", "-1"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("repeatcooldown", "101"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("repeatcooldown", "2.5"));
    }

    @Test void parsesRotationAndMirrorSettings() {
        assertEquals("RANDOM", GenerationSettingsValidator.parse("rotation", "random").value());
        assertEquals(Boolean.TRUE, GenerationSettingsValidator.parse("mirror", "true").value());
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("rotation", "SIDEWAYS"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("mirror", "yes"));
    }

    @Test void parsesManualSearchSettingsAndEnforcesBounds() {
        assertEquals(48, GenerationSettingsValidator.parse("searchradius", "48").value());
        assertEquals("generation.manual-search-radius",
                GenerationSettingsValidator.parse("searchradius", "48").path());
        assertEquals(3, GenerationSettingsValidator.parse("searchstep", "3").value());
        assertEquals(128, GenerationSettingsValidator.parse("searchcandidates", "128").value());
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("searchradius", "65"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("searchstep", "0"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("searchcandidates", "513"));
        assertEquals(2_000_000, GenerationSettingsValidator.parse("searchsamples", "2000000").value());
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("searchsamples", "50000001"));
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("searchradius", "3.5"));
    }

    @Test void parsesSkyLandAndUndergroundMode() {
        assertEquals("SKY", GenerationSettingsValidator.parse("mode", "sky").value());
        assertEquals("LAND", GenerationSettingsValidator.parse("mode", "land").value());
        assertEquals("UNDERGROUND", GenerationSettingsValidator.parse("mode", "underground").value());
        assertEquals("generation.placement-mode", GenerationSettingsValidator.parse("mode", "sky").path());
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("mode", "ocean"));
    }

    @Test void rejectsUnknownSettings() {
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("unknown", "1"));
    }
}
