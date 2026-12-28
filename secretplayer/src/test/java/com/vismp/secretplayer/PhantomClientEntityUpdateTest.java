package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhantomClientEntityUpdateTest {
    @Test
    void plansRelativeMovementAndRotationIndependently() {
        var previous = new PhantomClientEntityPose("world", 1, 64, 2, 0, 0, 0);
        var next = new PhantomClientEntityPose("world", 1.25, 64, 2, 90, 0, 180);

        var update = PhantomClientEntityUpdate.between(previous, next);

        assertFalse(update.teleport());
        assertEquals(1024, update.relativeMove().orElseThrow().deltaX());
        assertTrue(update.bodyRotationChanged());
        assertTrue(update.headRotationChanged());
        assertEquals((byte) 64, update.yaw());
        assertEquals((byte) -128, update.headYaw());
        assertTrue(update.hasChanges());
    }

    @Test
    void plansTeleportWhenWorldChangesEvenIfCoordinatesMatch() {
        var previous = new PhantomClientEntityPose("world", 1, 64, 2, 0, 0, 0);
        var next = new PhantomClientEntityPose("nether", 1, 64, 2, 0, 0, 0);

        var update = PhantomClientEntityUpdate.between(previous, next);

        assertTrue(update.teleport());
        assertTrue(update.relativeMove().isEmpty());
        assertTrue(update.hasChanges());
    }

    @Test
    void plansTeleportWhenRelativeDeltaExceedsProtocolRange() {
        var previous = new PhantomClientEntityPose("world", 0, 0, 0, 0, 0, 0);
        var next = new PhantomClientEntityPose("world", 9, 0, 0, 0, 0, 0);

        var update = PhantomClientEntityUpdate.between(previous, next);

        assertTrue(update.teleport());
        assertTrue(update.relativeMove().isEmpty());
    }

    @Test
    void doesNotEmitMovementForRotationOnlyOrUnchangedPose() {
        var previous = new PhantomClientEntityPose("world", 0, 64, 0, 0, 0, 0);
        var rotated = new PhantomClientEntityPose("world", 0, 64, 0, 45, 0, 90);
        var rotation = PhantomClientEntityUpdate.between(previous, rotated);

        assertFalse(rotation.teleport());
        assertTrue(rotation.relativeMove().isEmpty());
        assertTrue(rotation.bodyRotationChanged());
        assertTrue(rotation.headRotationChanged());

        var unchanged = PhantomClientEntityUpdate.between(previous, previous);
        assertFalse(unchanged.hasChanges());
        assertFalse(unchanged.teleport());
        assertTrue(unchanged.relativeMove().isEmpty());
    }

    @Test
    void rejectsContradictoryTeleportAndRelativeMovementPlan() {
        var pose = new PhantomClientEntityPose("world", 0, 0, 0, 0, 0, 0);
        var movement = new PhantomClientEntityPose.RelativeMove((short) 1, (short) 0, (short) 0);
        assertThrows(IllegalArgumentException.class, () -> new PhantomClientEntityUpdate(
                pose, java.util.Optional.of(movement), true, false, false,
                (byte) 0, (byte) 0, (byte) 0));
    }
}
