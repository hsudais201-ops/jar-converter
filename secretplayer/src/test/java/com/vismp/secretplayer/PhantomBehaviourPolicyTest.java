package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhantomBehaviourPolicyTest {
    @Test void watchedPhantomHidesImmediately() {
        assertFalse(PhantomBehaviourPolicy.shouldBeVisible(true, 5, 2));
    }
    @Test void phantomWaitsForConsecutiveLookAwaySamplesBeforeReappearing() {
        assertFalse(PhantomBehaviourPolicy.shouldBeVisible(false, 0, 2));
        assertFalse(PhantomBehaviourPolicy.shouldBeVisible(false, 1, 2));
        assertTrue(PhantomBehaviourPolicy.shouldBeVisible(false, 2, 2));
    }
    @Test void aNewLookResetsTheRevealWindow() {
        assertFalse(PhantomBehaviourPolicy.shouldBeVisible(true, 0, 2));
        assertFalse(PhantomBehaviourPolicy.shouldBeVisible(false, 1, 2));
    }
    @Test void detectsPlayerApproachingThePhantom() {
        assertTrue(PhantomBehaviourPolicy.isMovingToward(1, 0, 4, 0, 0.12, 0.55));
        assertTrue(PhantomBehaviourPolicy.isMovingToward(0, -1, 0, -3, 0.12, 0.55));
    }
    @Test void rejectsMovementAwayOrAcrossThePhantomsDirection() {
        assertFalse(PhantomBehaviourPolicy.isMovingToward(-1, 0, 4, 0, 0.12, 0.55));
        assertFalse(PhantomBehaviourPolicy.isMovingToward(0, 1, 4, 0, 0.12, 0.55));
    }
    @Test void ignoresTinyMovementAndZeroDirection() {
        assertFalse(PhantomBehaviourPolicy.isMovingToward(0.01, 0, 4, 0, 0.12, 0.55));
        assertFalse(PhantomBehaviourPolicy.isMovingToward(1, 0, 0, 0, 0.12, 0.55));
    }
    @Test void variesPreferredDistanceWithTargetMovementAndDiscovery() {
        assertEquals(2.65, PhantomBehaviourPolicy.preferredStalkDistance(false, false), 0.0001);
        assertEquals(3.0, PhantomBehaviourPolicy.preferredStalkDistance(false, true), 0.0001);
        assertEquals(3.2, PhantomBehaviourPolicy.preferredStalkDistance(true, false), 0.0001);
        assertEquals(3.45, PhantomBehaviourPolicy.preferredStalkDistance(true, true), 0.0001);
    }

    @Test void orbitPointMovesToOppositeSideOfLastSighting() {
        double[] point = PhantomBehaviourPolicy.orbitPoint(0, 0, 0, 4, 1, 3);
        assertEquals(-3.0, point[0], 0.0001);
        assertEquals(0.0, point[1], 0.0001);
        double[] otherSide = PhantomBehaviourPolicy.orbitPoint(0, 0, 0, 4, -1, 3);
        assertEquals(3.0, otherSide[0], 0.0001);
        assertEquals(0.0, otherSide[1], 0.0001);
    }

    @Test void variedOrbitUsesBoundedAngularOffset() {
        double[] direct = PhantomBehaviourPolicy.orbitPoint(0, 0, 0, 4, 1, 3);
        double[] varied = PhantomBehaviourPolicy.orbitPoint(0, 0, 0, 4, 1, 3, 25);
        assertEquals(3.0, Math.hypot(varied[0], varied[1]), 0.0001);
        assertNotEquals(direct[0], varied[0], 0.0001);
        assertNotEquals(direct[1], varied[1], 0.0001);
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.orbitPoint(0, 0, 0, 4, 1, 3, 61));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.orbitPoint(0, 0, 0, 4, 1, 3, Double.NaN));
    }

    @Test void orbitPointHandlesCoincidentSightingAndRejectsInvalidInput() {
        double[] point = PhantomBehaviourPolicy.orbitPoint(2, 3, 2, 3, 1, 2);
        assertEquals(2.0, Math.hypot(point[0] - 2, point[1] - 3), 0.0001);
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.orbitPoint(0, 0, 1, 1, 0, 2));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.orbitPoint(0, 0, 1, 1, 1, Double.NaN));
    }

    @Test void rejectsInvalidThresholdsAndCounters() {
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.shouldBeVisible(false, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.isMovingToward(Double.NaN, 0, 1, 0, 0.1, 0.5));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.isMovingToward(1, 0, 1, 0, 0.1, 2));
    }
}
