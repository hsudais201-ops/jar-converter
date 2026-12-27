package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.LinkedHashSet;
import static org.junit.jupiter.api.Assertions.*;

class EncounterMemoryPolicyTest {
    @Test void historyIsBoundedAndEvictsOldestLocation() {
        LinkedHashSet<String> history = new LinkedHashSet<>();
        EncounterMemoryPolicy.remember(history, "a", 3);
        EncounterMemoryPolicy.remember(history, "b", 3);
        EncounterMemoryPolicy.remember(history, "c", 3);
        EncounterMemoryPolicy.remember(history, "d", 3);
        assertEquals(3, history.size());
        assertFalse(EncounterMemoryPolicy.isCompromised(history, "a"));
        assertTrue(EncounterMemoryPolicy.isCompromised(history, "d"));
    }

    @Test void rememberingExistingLocationRefreshesItsRecency() {
        LinkedHashSet<String> history = new LinkedHashSet<>();
        EncounterMemoryPolicy.remember(history, "a", 2);
        EncounterMemoryPolicy.remember(history, "b", 2);
        EncounterMemoryPolicy.remember(history, "a", 2);
        EncounterMemoryPolicy.remember(history, "c", 2);
        assertTrue(history.contains("a"));
        assertFalse(history.contains("b"));
    }

    @Test void nullHistoryAndMissingLocationsAreNotCompromised() {
        assertFalse(EncounterMemoryPolicy.isCompromised(null, "a"));
        assertFalse(EncounterMemoryPolicy.isCompromised(new LinkedHashSet<>(), "a"));
    }

    @Test void approachOffsetIsStableAndWithinDesignedAngles() {
        double first = EncounterMemoryPolicy.approachAngleDegrees(1234L, 1);
        assertEquals(first, EncounterMemoryPolicy.approachAngleDegrees(1234L, 1));
        assertTrue(first == -45.0 || first == -25.0 || first == 25.0 || first == 45.0);
    }

    @Test void differentDiscoveriesCanChooseDifferentApproachAngles() {
        LinkedHashSet<Double> angles = new LinkedHashSet<>();
        for (int i = 1; i <= 20; i++) angles.add(EncounterMemoryPolicy.approachAngleDegrees(1234L, i));
        assertTrue(angles.size() > 1);
    }

    @Test void rejectsInvalidMemoryInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> EncounterMemoryPolicy.remember(null, "a", 2));
        assertThrows(IllegalArgumentException.class,
                () -> EncounterMemoryPolicy.remember(new LinkedHashSet<>(), " ", 2));
        assertThrows(IllegalArgumentException.class,
                () -> EncounterMemoryPolicy.remember(new LinkedHashSet<>(), "a", 0));
        assertThrows(IllegalArgumentException.class,
                () -> EncounterMemoryPolicy.approachAngleDegrees(1L, 0));
    }
}
