package com.vismp.secretplayer;

/** Small, deterministic angle helpers for rotating a phantom toward a target. */
final class PhantomLook {
    private PhantomLook() {}

    static float yaw(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    static float pitch(double fromX, double fromY, double fromZ,
                       double toX, double toY, double toZ) {
        double horizontal = Math.hypot(toX - fromX, toZ - fromZ);
        return (float) -Math.toDegrees(Math.atan2(toY - fromY, horizontal));
    }
}
