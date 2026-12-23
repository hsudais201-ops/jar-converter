package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class StructureCooldownTest {
    @Test void excludesRecentlyUsedCandidatesButKeepsOtherCandidates() {
        List<String> result = StructureCooldown.filter(
                List.of("ruins", "tower", "camp"), value -> value,
                List.of("ruins", "tower"), 2);
        assertEquals(List.of("camp"), result);
    }

    @Test void usesOnlyTheMostRecentConfiguredHistoryEntries() {
        List<String> result = StructureCooldown.filter(
                List.of("ruins", "tower", "camp"), value -> value,
                List.of("ruins", "tower"), 1);
        assertEquals(List.of("ruins", "camp"), result);
    }

    @Test void fallsBackToAllCandidatesWhenEveryCandidateIsCoolingDown() {
        List<String> candidates = List.of("ruins", "tower");
        assertEquals(candidates, StructureCooldown.filter(
                candidates, value -> value, List.of("ruins", "tower"), 3));
    }

    @Test void doesNotFilterWhenCooldownIsDisabledOrOnlyOneCandidateExists() {
        List<String> candidates = List.of("ruins", "tower");
        assertEquals(candidates, StructureCooldown.filter(
                candidates, value -> value, List.of("ruins"), 0));
        assertEquals(List.of("ruins"), StructureCooldown.filter(
                List.of("ruins"), value -> value, List.of("ruins"), 4));
    }

    @Test void rejectsMissingInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> StructureCooldown.<String>filter(null, value -> value, List.of(), 2));
    }
}
