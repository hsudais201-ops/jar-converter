package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AutopilotEligibilityPolicyTest {
    @Test
    void permitsWorldsNotOnTheDisabledList() {
        assertTrue(AutopilotEligibilityPolicy.isEligible("world", List.of("world_nether"), false));
    }

    @Test
    void blocksDisabledWorldsCaseInsensitively() {
        assertFalse(AutopilotEligibilityPolicy.isEligible("WORLD_NETHER", List.of("world_nether"), false));
    }

    @Test
    void respectsPlayerOptOut() {
        assertFalse(AutopilotEligibilityPolicy.isEligible("world", List.of(), true));
    }

    @Test
    void rejectsMissingWorldAndAllowsEmptyExclusionList() {
        assertFalse(AutopilotEligibilityPolicy.isEligible(null, List.of(), false));
        assertTrue(AutopilotEligibilityPolicy.isEligible("world", List.of(), false));
    }
}
