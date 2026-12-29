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

    @Test void searchDirectionHistoryIsBoundedAndRefreshesRecency() {
        LinkedHashSet<Integer> history = new LinkedHashSet<>();
        EncounterMemoryPolicy.rememberSearchDirection(history, 1, 3);
        EncounterMemoryPolicy.rememberSearchDirection(history, 2, 3);
        EncounterMemoryPolicy.rememberSearchDirection(history, 3, 3);
        EncounterMemoryPolicy.rememberSearchDirection(history, 1, 3);
        EncounterMemoryPolicy.rememberSearchDirection(history, 4, 3);
        assertEquals(3, history.size());
        assertFalse(history.contains(2));
        assertTrue(history.contains(1));
        assertTrue(history.contains(4));
    }

    @Test void directionVectorMapsToEightSectors() {
        assertEquals(0, EncounterMemoryPolicy.directionSector(1, 0));
        assertEquals(2, EncounterMemoryPolicy.directionSector(0, 1));
        assertEquals(4, EncounterMemoryPolicy.directionSector(-1, 0));
        assertEquals(6, EncounterMemoryPolicy.directionSector(0, -1));
    }

    @Test void approachPrefersSectorsThePlayerHasNotRecentlyChecked() {
        LinkedHashSet<Integer> history = new LinkedHashSet<>();
        history.add(1);
        history.add(3);
        history.add(0);
        history.add(2);
        history.add(4);
        history.add(5);
        history.add(6);
        history.add(7);
        double baseBearing = 0.0;
        double chosen = EncounterMemoryPolicy.chooseApproachOffset(baseBearing, 1, history, 88L, 2);
        double finalBearing = baseBearing + chosen + 90.0;
        int selectedSector = Math.floorMod((int) Math.round(finalBearing / 45.0), 8);
        int selectedRecency = 0;
        for (int sector : history) {
            if (sector == selectedSector) break;
            selectedRecency++;
        }
        assertEquals(0, selectedRecency, "the oldest investigated sector is the least recently checked");
    }

    @Test void approachSelectionIsDeterministicForSameSearchHistory() {
        LinkedHashSet<Integer> history = new LinkedHashSet<>();
        history.add(2);
        history.add(3);
        history.add(4);
        double first = EncounterMemoryPolicy.chooseApproachOffset(42.0, -1, history, 900L, 4);
        assertEquals(first, EncounterMemoryPolicy.chooseApproachOffset(42.0, -1, history, 900L, 4));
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
