package com.vismp.secretplayer;

/** Pure geometry for deciding whether a player is looking toward a phantom. */
final class PhantomAwareness {
    private PhantomAwareness() {}
    static boolean isLookingAt(double lx,double ly,double lz,double ex,double ey,double ez,
                               double tx,double ty,double tz,boolean lineOfSight,double coneDegrees) {
        if (!lineOfSight || !Double.isFinite(coneDegrees) || coneDegrees<0 || coneDegrees>180
                || !finite(lx,ly,lz,ex,ey,ez,tx,ty,tz)) return false;
        double ll=len(lx,ly,lz), dx=tx-ex, dy=ty-ey, dz=tz-ez, tl=len(dx,dy,dz);
        if (ll<1.0E-9 || tl<1.0E-9) return false;
        return (lx*dx+ly*dy+lz*dz)/(ll*tl) >= Math.cos(Math.toRadians(coneDegrees));
    }
    static boolean shouldBeVisible(boolean targetWatching) { return !targetWatching; }
    static int remainingRetreats(int remaining,boolean moved) {
        if (remaining < 0) throw new IllegalArgumentException("remaining must not be negative");
        return moved ? Math.max(0,remaining-1) : remaining;
    }
    private static boolean finite(double... v) { for(double x:v) if(!Double.isFinite(x)) return false; return true; }
    private static double len(double x,double y,double z) { return Math.sqrt(x*x+y*y+z*z); }
}
