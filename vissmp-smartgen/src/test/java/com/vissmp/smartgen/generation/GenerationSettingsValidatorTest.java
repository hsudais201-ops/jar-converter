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

    @Test void rejectsUnknownSettings() {
        assertThrows(IllegalArgumentException.class, () -> GenerationSettingsValidator.parse("unknown", "1"));
    }
}
