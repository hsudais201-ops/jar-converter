package com.vismp.secretplayer;

/** Deterministic role assignment for a discovered phantom distracting a player. */
final class PhantomDeceptionPolicy {
    private PhantomDeceptionPolicy() { }

    /** Returns -1 for a left flank, +1 for a right flank, or 0 when no flank is available. */
    static int flankSide(int actorRank,int focusedRank,int count) {
        if(count<2||actorRank<0||focusedRank<0||actorRank>=count||focusedRank>=count
                ||actorRank==focusedRank)return 0;
        return actorRank<focusedRank?-1:1;
    }

    /** Separates additional phantoms on the same side instead of stacking them together. */
    static double flankDistance(int actorRank,int focusedRank) {
        if(actorRank<0||focusedRank<0)return 0.0;
        return Math.min(8.0,4.0+1.5*Math.abs(actorRank-focusedRank));
    }
}
