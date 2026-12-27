package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StalkPersonalityPolicyTest {
    @Test void profilesAreStableAndOfferDifferentStyles() {
        assertEquals(StalkPersonalityPolicy.profile(12), StalkPersonalityPolicy.profile(12));
        assertNotEquals(StalkPersonalityPolicy.profile(12), StalkPersonalityPolicy.profile(13));
    }

    @Test void preferredDistanceIsBounded() {
        var profile = StalkPersonalityPolicy.profile(42);
        assertEquals(2.1, StalkPersonalityPolicy.preferredDistance(1.0, profile));
        assertEquals(3.6, StalkPersonalityPolicy.preferredDistance(9.0, profile));
    }

    @Test void distantWatchScheduleIsDeterministicAndBounded() {
        var profile = StalkPersonalityPolicy.profile(3);
        int first = StalkPersonalityPolicy.distantWatchDuration(99L, 7, profile);
        assertEquals(first, StalkPersonalityPolicy.distantWatchDuration(99L, 7, profile));
        assertTrue(first == 0 || (first >= profile.minimumWatchUpdates()
                && first <= profile.maximumWatchUpdates()));
    }

    @Test void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> StalkPersonalityPolicy.preferredDistance(Double.NaN, StalkPersonalityPolicy.profile(1)));
        assertThrows(IllegalArgumentException.class,
                () -> StalkPersonalityPolicy.distantWatchDuration(1L, -1, StalkPersonalityPolicy.profile(1)));
    }
}
