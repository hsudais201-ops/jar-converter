package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhantomMovementTest {
    @Test
    void takesOnlyConfiguredStepTowardDistantDestination() {
        PhantomMovement.Step step = PhantomMovement.step(0, 0, 0, 3, 0, 4, 0.5);
        assertEquals(0.3, step.x(), 0.0001);
        assertEquals(0.0, step.y(), 0.0001);
        assertEquals(0.4, step.z(), 0.0001);
    }

    @Test
    void snapsToDestinationWhenAlreadyWithinStepDistance() {
        PhantomMovement.Step step = PhantomMovement.step(1, 2, 3, 1.2, 2, 3, 0.5);
        assertEquals(1.2, step.x(), 0.0001);
        assertEquals(2.0, step.y(), 0.0001);
        assertEquals(3.0, step.z(), 0.0001);
    }

    @Test
    void rejectsInvalidStepAndCoordinates() {
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.step(0, 0, 0, 1, 1, 1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.step(Double.NaN, 0, 0, 1, 1, 1, 0.5));
    }
}
