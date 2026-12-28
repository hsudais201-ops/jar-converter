package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhantomClientEntityPoseTest {
    @Test
    void calculatesRelativeMovementIn4096thsOfABlock() {
        var current = new PhantomClientEntityPose("world", 10, 64, -2, 0, 0, 0);
        var next = new PhantomClientEntityPose("world", 10.5, 63.75, -1.5, 0, 0, 0);

        var delta = current.relativeMoveTo(next).orElseThrow();

        assertEquals(2048, delta.deltaX());
        assertEquals(-1024, delta.deltaY());
        assertEquals(2048, delta.deltaZ());
    }

    @Test
    void requiresTeleportWhenWorldChangesOrRelativeRangeIsExceeded() {
        var current = new PhantomClientEntityPose("world", 0, 64, 0, 0, 0, 0);
        assertTrue(current.relativeMoveTo(
                new PhantomClientEntityPose("nether", 0, 64, 0, 0, 0, 0)).isEmpty());
        assertTrue(current.relativeMoveTo(
                new PhantomClientEntityPose("world", 9, 64, 0, 0, 0, 0)).isEmpty());
    }

    @Test
    void acceptsSignedShortBoundaryMovement() {
        var current = new PhantomClientEntityPose("world", 0, 0, 0, 0, 0, 0);
        assertEquals(Short.MAX_VALUE, current.relativeMoveTo(
                new PhantomClientEntityPose("world", Short.MAX_VALUE / 4096.0, 0, 0, 0, 0, 0))
                .orElseThrow().deltaX());
        assertEquals(Short.MIN_VALUE, current.relativeMoveTo(
                new PhantomClientEntityPose("world", Short.MIN_VALUE / 4096.0, 0, 0, 0, 0, 0))
                .orElseThrow().deltaX());
    }

    @Test
    void normalizesRotationsAndEncodesProtocolAngles() {
        var pose = new PhantomClientEntityPose("world", 0, 0, 0, 190, -190, 360);
        assertEquals(-170.0f, pose.yaw(), 0.0001f);
        assertEquals(170.0f, pose.pitch(), 0.0001f);
        assertEquals(0.0f, pose.headYaw(), 0.0001f);
        assertEquals((byte) 0, PhantomClientEntityPose.angleToProtocolByte(0));
        assertEquals((byte) 64, PhantomClientEntityPose.angleToProtocolByte(90));
        assertEquals((byte) -128, PhantomClientEntityPose.angleToProtocolByte(180));
    }

    @Test
    void rejectsInvalidCoordinatesAndRotations() {
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomClientEntityPose(" ", 0, 0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomClientEntityPose("world", Double.NaN, 0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomClientEntityPose("world", 0, 0, 0, Float.POSITIVE_INFINITY, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> PhantomClientEntityPose.angleToProtocolByte(Float.NaN));
    }
}
