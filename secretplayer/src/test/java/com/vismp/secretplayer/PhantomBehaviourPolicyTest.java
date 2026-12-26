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
    @Test void rejectsInvalidThresholdsAndCounters() {
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.shouldBeVisible(false, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.isMovingToward(Double.NaN, 0, 1, 0, 0.1, 0.5));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomBehaviourPolicy.isMovingToward(1, 0, 1, 0, 0.1, 2));
    }
}
