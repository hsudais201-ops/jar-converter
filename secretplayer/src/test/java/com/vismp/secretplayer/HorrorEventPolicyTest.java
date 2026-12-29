package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HorrorEventPolicyTest {
    @Test
    void choosesDelayInsideInclusiveConfiguredRange() {
        for (int i = 0; i < 500; i++) {
            int delay = HorrorEventPolicy.nextDelaySeconds(10, 20, new Random(i));
            assertTrue(delay >= 10 && delay <= 20);
        }
    }

    @Test
    void supportsSingleValueInterval() {
        assertEquals(15, HorrorEventPolicy.nextDelaySeconds(15, 15, new Random(1)));
    }

    @Test
    void rejectsInvalidIntervalsAndMissingRandomSource() {
        assertThrows(IllegalArgumentException.class,
                () -> HorrorEventPolicy.nextDelaySeconds(0, 10, new Random()));
        assertThrows(IllegalArgumentException.class,
                () -> HorrorEventPolicy.nextDelaySeconds(20, 10, new Random()));
        assertThrows(IllegalArgumentException.class,
                () -> HorrorEventPolicy.nextDelaySeconds(1, 2, null));
    }

    @Test
    void cooldownIsReadyAtOrAfterDeadline() {
        assertFalse(HorrorEventPolicy.cooldownReady(5_000L, 4_999L));
        assertTrue(HorrorEventPolicy.cooldownReady(5_000L, 5_000L));
        assertTrue(HorrorEventPolicy.cooldownReady(5_000L, 5_001L));
    }
}
