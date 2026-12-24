package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RandomPlacementBudgetTest {
    @Test void capsCandidatesByConfiguration() {
        assertEquals(64, RandomPlacementBudget.maxAttempts(50, 64, 1_000_000, 256));
    }

    @Test void capsCandidatesByTerrainSampleBudget() {
        assertEquals(3, RandomPlacementBudget.maxAttempts(50, 512, 1_000_000, 300_000));
    }

    @Test void keepsAtLeastOneCandidateForVeryLargeFootprints() {
        assertEquals(1, RandomPlacementBudget.maxAttempts(50, 512, 1, 262_144));
    }

    @Test void neverExceedsRequestedWorkOrHardLimits() {
        assertEquals(40, RandomPlacementBudget.maxAttempts(1, 512, 50_000_000, 1));
        assertEquals(512, RandomPlacementBudget.maxAttempts(50, 10_000, 50_000_000, 1));
        assertEquals(0, RandomPlacementBudget.maxAttempts(0, 512, 50_000_000, 1));
    }
}
