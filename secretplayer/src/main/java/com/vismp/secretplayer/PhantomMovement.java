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


    /**
     * Produces short horizontal alternatives around an obstruction, ordered by
     * distance to the destination. The caller must still validate blocks/chunks.
     */
    static java.util.List<Step> detourSteps(double fromX, double fromY, double fromZ,
                                            double toX, double toZ, double maxStep) {
        if (!Double.isFinite(maxStep) || maxStep <= 0
                || !Double.isFinite(fromX) || !Double.isFinite(fromY) || !Double.isFinite(fromZ)
                || !Double.isFinite(toX) || !Double.isFinite(toZ)) {
            throw new IllegalArgumentException("Detour coordinates must be finite and maxStep positive.");
        }
        double dx = toX - fromX, dz = toZ - fromZ;
        double length = Math.hypot(dx, dz);
        if (length < 1.0E-9) return java.util.List.of();
        double ux = dx / length, uz = dz / length;
        double[] angles = {Math.PI / 8, -Math.PI / 8, Math.PI / 4, -Math.PI / 4,\n                3 * Math.PI / 8, -3 * Math.PI / 8, Math.PI / 2, -Math.PI / 2,\n                5 * Math.PI / 8, -5 * Math.PI / 8, 3 * Math.PI / 4, -3 * Math.PI / 4};
        java.util.List<Step> choices = new java.util.ArrayList<>();
        for (double angle : angles) {
            double rx = ux * Math.cos(angle) - uz * Math.sin(angle);
            double rz = ux * Math.sin(angle) + uz * Math.cos(angle);
            double distance = Math.min(maxStep, length);
            choices.add(new Step(fromX + rx * distance, fromY, fromZ + rz * distance));
        }
        choices.sort(java.util.Comparator.comparingDouble(step ->
                Math.hypot(toX - step.x(), toZ - step.z())));
        return java.util.List.copyOf(choices);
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
