package com.vismp.secretplayer;

/** Stable per-phantom variation for subtle idle mannequin animation. */
public final class PhantomIdleMotionPolicy {
    private PhantomIdleMotionPolicy() { }

    public static int phaseOffset(String actorKey) {
        return Math.floorMod(actorKey == null ? 0 : actorKey.hashCode(), 120);
    }

    public static double amplitude(String actorKey) {
        int hash = actorKey == null ? 0 : actorKey.hashCode();
        return 0.8 + Math.floorMod(hash >>> 1, 41) / 100.0;
    }
}
