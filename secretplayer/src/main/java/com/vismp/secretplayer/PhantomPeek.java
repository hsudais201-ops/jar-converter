package com.vismp.secretplayer;

/** Pure geometry for short, bounded cover-peek offsets. */
final class PhantomPeek {
    private PhantomPeek() {}
    record Offset(double x, double z) {}

    static Offset[] sideOffsets(double fromX, double fromZ, double targetX, double targetZ, double distance) {
        if (!Double.isFinite(fromX) || !Double.isFinite(fromZ) || !Double.isFinite(targetX)
                || !Double.isFinite(targetZ) || !Double.isFinite(distance) || distance <= 0) {
            throw new IllegalArgumentException("Peek coordinates must be finite and distance positive.");
        }
        double dx=targetX-fromX, dz=targetZ-fromZ;
        double length=Math.hypot(dx,dz);
        if(length<1.0E-6){dx=0;dz=1;length=1;}
        double sideX=-dz/length, sideZ=dx/length;
        return new Offset[]{new Offset(sideX*distance,sideZ*distance),
                new Offset(-sideX*distance,-sideZ*distance)};
    }
}
