package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhantomMovementTest {
    @Test
    void keepsStalkerInsideDistanceBand() {
        assertFalse(PhantomMovement.needsStalkCorrection(2.8, 2.1, 3.6));
        assertFalse(PhantomMovement.needsStalkCorrection(2.1, 2.1, 3.6));
        assertFalse(PhantomMovement.needsStalkCorrection(3.6, 2.1, 3.6));
    }

    @Test
    void correctsStalkerWhenTooCloseOrTooFar() {
        assertTrue(PhantomMovement.needsStalkCorrection(1.9, 2.1, 3.6));
        assertTrue(PhantomMovement.needsStalkCorrection(4.0, 2.1, 3.6));
    }

    @Test
    void rejectsInvalidStalkDistanceBands() {
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.needsStalkCorrection(Double.NaN, 2.1, 3.6));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.needsStalkCorrection(2.5, 3.6, 2.1));
    }

    @Test
    void facesTheDirectionOfTravelUsingMinecraftYawConvention() {
        assertEquals(-90.0f, PhantomMovement.yawToward(1, 0), 0.0001f);
        assertEquals(0.0f, PhantomMovement.yawToward(0, 1), 0.0001f);
        assertEquals(180.0f, Math.abs(PhantomMovement.yawToward(0, -1)), 0.0001f);
        assertThrows(IllegalArgumentException.class, () -> PhantomMovement.yawToward(0, 0));
    }

    @Test
    void smoothYawUsesShortestTurnAcrossAngleBoundary() {
        assertEquals(181.0f, PhantomMovement.smoothYaw(179.0f, -179.0f, 2.0f), 0.0001f);
        assertEquals(355.0f, PhantomMovement.smoothYaw(350.0f, 10.0f, 5.0f), 0.0001f);
        assertEquals(-10.0f, PhantomMovement.smoothYaw(10.0f, 350.0f, 20.0f), 0.0001f);
    }

    @Test
    void smoothPitchIsBoundedAndRejectsInvalidRates() {
        assertEquals(16.0f, PhantomMovement.smoothPitch(0.0f, 40.0f, 16.0f), 0.0001f);
        assertEquals(-10.0f, PhantomMovement.smoothPitch(0.0f, -40.0f, 10.0f), 0.0001f);
        assertThrows(IllegalArgumentException.class, () -> PhantomMovement.smoothPitch(0, 10, 0));
    }

    @Test
    void takesOnlyConfiguredStepTowardDistantDestination() {
        PhantomMovement.Step step = PhantomMovement.step(0, 0, 0, 3, 0, 4, 0.5);
        assertEquals(0.3, step.x(), 0.0001);
        assertEquals(0.0, step.y(), 0.0001);
        assertEquals(0.4, step.z(), 0.0001);
        assertEquals(0.5, distance(0, 0, 0, step.x(), step.y(), step.z()), 0.0001);
    }

    @Test
    void snapsToDestinationWhenAlreadyWithinStepDistance() {
        PhantomMovement.Step step = PhantomMovement.step(1, 2, 3, 1.2, 2, 3, 0.5);
        assertEquals(1.2, step.x(), 0.0001);
        assertEquals(2.0, step.y(), 0.0001);
        assertEquals(3.0, step.z(), 0.0001);
    }

    @Test
    void supportsVerticalMovementWithoutExceedingStepLimit() {
        PhantomMovement.Step step = PhantomMovement.step(2, 3, 4, 2, 8, 4, 0.75);
        assertEquals(2.0, step.x(), 0.0001);
        assertEquals(3.75, step.y(), 0.0001);
        assertEquals(4.0, step.z(), 0.0001);
        assertEquals(0.75, distance(2, 3, 4, step.x(), step.y(), step.z()), 0.0001);
    }

    @Test
    void doesNotOvershootDestination() {
        PhantomMovement.Step step = PhantomMovement.step(0, 0, 0, 0.2, 0, 0, 0.5);
        assertEquals(0.2, step.x(), 0.0001);
    }

    @Test
    void rejectsInvalidStepAndCoordinates() {
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.step(0, 0, 0, 1, 1, 1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.step(Double.NaN, 0, 0, 1, 1, 1, 0.5));
    }

    @Test
    void detourCandidatesStayWithinStepAndPreserveHeight() {
        var choices = PhantomMovement.detourSteps(0, 64, 0, 10, 0, 0.5);
        assertEquals(4, choices.size());
        for (var choice : choices) {
            assertEquals(64, choice.y(), 0.0001);
            assertEquals(0.5, Math.hypot(choice.x(), choice.z()), 0.0001);
        }
        assertTrue(Math.hypot(10 - choices.get(0).x(), choices.get(0).z())
                < Math.hypot(10, 0));
    }

    @Test
    void detourCandidatesAreEmptyForVerticalOrCoincidentDestination() {
        assertTrue(PhantomMovement.detourSteps(1, 2, 3, 1, 3, 0.5).isEmpty());
        assertTrue(PhantomMovement.detourSteps(1, 2, 3, 1, 3, 0.5).isEmpty());
    }

    @Test
    void rejectsInvalidDetourInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.detourSteps(0, 0, 0, 1, 1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomMovement.detourSteps(Double.NaN, 0, 0, 1, 1, 0.5));
    }

    private static double distance(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
