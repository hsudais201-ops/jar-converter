package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhantomIdleMotionPolicyTest {
    @Test
    void phaseOffsetIsStableAndBounded() {
        assertEquals(PhantomIdleMotionPolicy.phaseOffset("phantom_a"),
                PhantomIdleMotionPolicy.phaseOffset("phantom_a"));
        assertTrue(PhantomIdleMotionPolicy.phaseOffset("phantom_a") >= 0);
        assertTrue(PhantomIdleMotionPolicy.phaseOffset("phantom_a") < 120);
    }

    @Test
    void amplitudeIsStableAndWithinSubtleRange() {
        double amplitude = PhantomIdleMotionPolicy.amplitude("phantom_b");
        assertEquals(amplitude, PhantomIdleMotionPolicy.amplitude("phantom_b"), 0.0);
        assertTrue(amplitude >= 0.8 && amplitude <= 1.2);
    }

    @Test
    void differentIdentitiesCanHaveDifferentRhythms() {
        var phases = java.util.stream.IntStream.range(0, 20)
                .mapToObj(i -> PhantomIdleMotionPolicy.phaseOffset("phantom_" + i))
                .distinct().count();
        assertTrue(phases > 1);
    }
}
