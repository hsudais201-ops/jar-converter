package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhantomChoreographyPolicyTest {
    @Test void staggersApproachesKnocksCluesAndVanishes() {
        assertEquals(20, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.APPROACH_TARGET, 1));
        assertEquals(60, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.KNOCK, 2));
        assertEquals(30, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.WHISPER, 1));
        assertEquals(30, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.GLASS_TAP, 1));
        assertEquals(30, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.BLINDNESS_PULSE, 1));
        assertEquals(30, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.DOOR_CREAK, 1));
        assertEquals(30, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.BLINDNESS_PULSE, 1));
        assertEquals(50, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.LEAVE_SIGN, 2));
        assertEquals(15, PhantomChoreographyPolicy.additionalDelayTicks(
                PhantomScene.Action.VANISH, 1));
    }

    @Test void waitDoesNotAddAnotherStagger() {
        assertEquals(0, PhantomChoreographyPolicy.additionalDelayTicks(PhantomScene.Action.WAIT, 9));
    }

    @Test void assignsSeparateSymmetricApproachLanes() {
        assertEquals(-2.0, PhantomChoreographyPolicy.approachLaneOffset(0, 3), 0.0001);
        assertEquals(0.0, PhantomChoreographyPolicy.approachLaneOffset(1, 3), 0.0001);
        assertEquals(2.0, PhantomChoreographyPolicy.approachLaneOffset(2, 3), 0.0001);
    }

    @Test void singlePhantomRemainsCentered() {
        assertEquals(0.0, PhantomChoreographyPolicy.approachLaneOffset(0, 1));
    }

    @Test void invalidRanksAndActionsAreNeutral() {
        assertEquals(0, PhantomChoreographyPolicy.additionalDelayTicks(null, 2));
        assertEquals(0, PhantomChoreographyPolicy.additionalDelayTicks(PhantomScene.Action.KNOCK, -1));
        assertEquals(0.0, PhantomChoreographyPolicy.approachLaneOffset(-1, 2));
    }

    @Test void totalDelayIsClampedToSceneStepLimit() {
        assertEquals(12_000, PhantomChoreographyPolicy.boundedDelay(
                12_000, PhantomScene.Action.KNOCK, 3));
        assertEquals(0, PhantomChoreographyPolicy.boundedDelay(
                -50, PhantomScene.Action.WAIT, 0));
    }
}
