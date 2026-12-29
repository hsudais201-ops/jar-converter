package com.vismp.secretplayer;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable world-space pose for one viewer's client-side phantom entity.
 *
 * <p>The pose deliberately contains no Bukkit objects, so packet movement can be
 * calculated and tested independently from the server's live entity lifecycle.</p>
 */
public record PhantomClientEntityPose(
        String worldKey,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        float headYaw
) {
    private static final double RELATIVE_MOVE_SCALE = 4096.0;
    private static final double MAX_RELATIVE_DELTA = Short.MAX_VALUE / RELATIVE_MOVE_SCALE;
    private static final double MIN_RELATIVE_DELTA = Short.MIN_VALUE / RELATIVE_MOVE_SCALE;

    public PhantomClientEntityPose {
        if (worldKey == null || worldKey.isBlank()) {
            throw new IllegalArgumentException("worldKey cannot be blank");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Position coordinates must be finite");
        }
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(headYaw)) {
            throw new IllegalArgumentException("Rotation values must be finite");
        }
        yaw = normalizeDegrees(yaw);
        pitch = normalizeDegrees(pitch);
        headYaw = normalizeDegrees(headYaw);
    }

    /**
     * Calculates the protocol's 1/4096-block relative movement deltas.
     * A different world or an out-of-range delta requires an absolute teleport.
     */
    public Optional<RelativeMove> relativeMoveTo(PhantomClientEntityPose next) {
        Objects.requireNonNull(next, "next");
        if (!worldKey.equals(next.worldKey)) return Optional.empty();

        double dx = next.x - x;
        double dy = next.y - y;
        double dz = next.z - z;
        if (!fitsRelativeDelta(dx) || !fitsRelativeDelta(dy) || !fitsRelativeDelta(dz)) {
            return Optional.empty();
        }
        return Optional.of(new RelativeMove(
                (short) Math.round(dx * RELATIVE_MOVE_SCALE),
                (short) Math.round(dy * RELATIVE_MOVE_SCALE),
                (short) Math.round(dz * RELATIVE_MOVE_SCALE)
        ));
    }

    /** Converts degrees to the signed byte representation used by entity rotation packets. */
    public static byte angleToProtocolByte(float degrees) {
        if (!Float.isFinite(degrees)) throw new IllegalArgumentException("degrees must be finite");
        int encoded = Math.floorMod((int) Math.floor(normalizeDegrees(degrees) * 256.0 / 360.0), 256);
        return (byte) encoded;
    }

    private static boolean fitsRelativeDelta(double delta) {
        return delta >= MIN_RELATIVE_DELTA && delta <= MAX_RELATIVE_DELTA;
    }

    private static float normalizeDegrees(float degrees) {
        float normalized = degrees % 360.0f;
        if (normalized >= 180.0f) normalized -= 360.0f;
        if (normalized < -180.0f) normalized += 360.0f;
        return normalized;
    }

    public record RelativeMove(short deltaX, short deltaY, short deltaZ) {
    }
}
