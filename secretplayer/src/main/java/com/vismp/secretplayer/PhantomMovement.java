package com.vismp.secretplayer;

/** Pure bounded-step movement math shared by the phantom proxy controller and tests. */
final class PhantomMovement {
    private PhantomMovement() {}

    record Step(double x, double y, double z) {}

    static boolean needsStalkCorrection(double distance,double minimum,double maximum) {
        if (!Double.isFinite(distance) || !Double.isFinite(minimum) || !Double.isFinite(maximum)
                || distance < 0 || minimum < 0 || maximum < minimum) {
            throw new IllegalArgumentException("Stalk distances must be finite, non-negative, and ordered.");
        }
        return distance < minimum || distance > maximum;
    }

    static float yawToward(double dx,double dz) {
        if (!Double.isFinite(dx) || !Double.isFinite(dz) || (Math.abs(dx)<1.0E-12 && Math.abs(dz)<1.0E-12)) {
            throw new IllegalArgumentException("Direction must be finite and non-zero.");
        }
        return (float)Math.toDegrees(Math.atan2(-dx,dz));
    }

    /** Advances yaw along the shortest angular path without snapping. */
    static float smoothYaw(float current,float target,float maxDegrees) {
        if (!Float.isFinite(current)||!Float.isFinite(target)||!Float.isFinite(maxDegrees)||maxDegrees<=0) {
            throw new IllegalArgumentException("Angles must be finite and maxDegrees positive.");
        }
        float delta=((target-current+540.0f)%360.0f)-180.0f;
        return current+Math.max(-maxDegrees,Math.min(maxDegrees,delta));
    }

    /** Advances pitch toward its target without exceeding the configured turn rate. */
    static float smoothPitch(float current,float target,float maxDegrees) {
        if (!Float.isFinite(current)||!Float.isFinite(target)||!Float.isFinite(maxDegrees)||maxDegrees<=0) {
            throw new IllegalArgumentException("Angles must be finite and maxDegrees positive.");
        }
        return current+Math.max(-maxDegrees,Math.min(maxDegrees,target-current));
    }

    static Step step(double fromX, double fromY, double fromZ,
                     double toX, double toY, double toZ, double maxStep) {
        if (!Double.isFinite(maxStep) || maxStep <= 0
                || !Double.isFinite(fromX) || !Double.isFinite(fromY) || !Double.isFinite(fromZ)
                || !Double.isFinite(toX) || !Double.isFinite(toY) || !Double.isFinite(toZ)) {
            throw new IllegalArgumentException("Coordinates and maxStep must be finite; maxStep must be positive.");
        }
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance <= maxStep || distance == 0) return new Step(toX, toY, toZ);
        double scale = maxStep / distance;
        return new Step(fromX + dx * scale, fromY + dy * scale, fromZ + dz * scale);
    }
}
