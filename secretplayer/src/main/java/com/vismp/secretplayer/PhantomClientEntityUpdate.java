package com.vismp.secretplayer;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable packet-independent description of the client entity packets needed
 * to move one phantom from a previous pose to its next pose.
 *
 * <p>The packet transport can use this plan to choose relative movement or an
 * absolute teleport without duplicating protocol boundary logic.</p>
 */
public record PhantomClientEntityUpdate(
        PhantomClientEntityPose pose,
        Optional<PhantomClientEntityPose.RelativeMove> relativeMove,
        boolean teleport,
        boolean bodyRotationChanged,
        boolean headRotationChanged,
        byte yaw,
        byte pitch,
        byte headYaw
) {
    public PhantomClientEntityUpdate {
        Objects.requireNonNull(pose, "pose");
        Objects.requireNonNull(relativeMove, "relativeMove");
        if (teleport && relativeMove.isPresent()) {
            throw new IllegalArgumentException("A teleport cannot also contain relative movement");
        }
    }

    public static PhantomClientEntityUpdate between(
            PhantomClientEntityPose previous,
            PhantomClientEntityPose next
    ) {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(next, "next");

        Optional<PhantomClientEntityPose.RelativeMove> movement =
                previous.relativeMoveTo(next);
        boolean moved = previous.x() != next.x()
                || previous.y() != next.y()
                || previous.z() != next.z();
        boolean worldChanged = !previous.worldKey().equals(next.worldKey());
        boolean teleport = worldChanged || (moved && movement.isEmpty());
        boolean bodyRotationChanged = previous.yaw() != next.yaw()
                || previous.pitch() != next.pitch();
        boolean headRotationChanged = previous.headYaw() != next.headYaw();

        return new PhantomClientEntityUpdate(
                next,
                teleport ? Optional.empty() : (moved ? movement : Optional.empty()),
                teleport,
                bodyRotationChanged,
                headRotationChanged,
                PhantomClientEntityPose.angleToProtocolByte(next.yaw()),
                PhantomClientEntityPose.angleToProtocolByte(next.pitch()),
                PhantomClientEntityPose.angleToProtocolByte(next.headYaw())
        );
    }

    public boolean hasChanges() {
        return teleport || relativeMove.isPresent()
                || bodyRotationChanged || headRotationChanged;
    }
}
