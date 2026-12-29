package com.vismp.secretplayer;

/** Deterministic encounter timing and local hiding-area awareness; no Bukkit dependencies. */
final class StalkEncounterPolicy {
    private StalkEncounterPolicy() {}

    static boolean targetApproachingArea(double targetDeltaX, double targetDeltaZ,
                                         double targetToAreaX, double targetToAreaZ,
                                         double minimumMovement, double minimumAlignment,
                                         double maximumDistance) {
        if (!finite(targetDeltaX,targetDeltaZ,targetToAreaX,targetToAreaZ,
                minimumMovement,minimumAlignment,maximumDistance)
                || minimumMovement < 0 || minimumAlignment < -1 || minimumAlignment > 1
                || maximumDistance < 0) {
            throw new IllegalArgumentException("Approach measurements and thresholds must be valid.");
        }
        if (Math.hypot(targetToAreaX,targetToAreaZ) > maximumDistance) return false;
        return PhantomBehaviourPolicy.isMovingToward(targetDeltaX,targetDeltaZ,
                targetToAreaX,targetToAreaZ,minimumMovement,minimumAlignment);
    }

    /** Returns a bounded pause length, or zero when this sample should remain active. */
    static int pauseDuration(long seed,int sample,boolean targetMoving,
                             int stationaryChancePercent,int movingChancePercent,int maximumUpdates) {
        if (sample < 0 || stationaryChancePercent < 0 || stationaryChancePercent > 100
                || movingChancePercent < 0 || movingChancePercent > 100
                || maximumUpdates < 1 || maximumUpdates > 20) {
            throw new IllegalArgumentException("Pause sample, chances, or maximum duration is invalid.");
        }
        int chance=targetMoving?movingChancePercent:stationaryChancePercent;
        long value=mix(seed ^ (0x9E3779B97F4A7C15L*(sample+1L)));
        int roll=(int)Long.remainderUnsigned(value,100L);
        if(roll>=chance)return 0;
        long durationBits=mix(value ^ 0xD1B54A32D192ED03L);
        return 1+(int)Long.remainderUnsigned(durationBits,maximumUpdates);
    }

    private static long mix(long value) {
        value=(value^(value>>>30))*0xBF58476D1CE4E5B9L;
        value=(value^(value>>>27))*0x94D049BB133111EBL;
        return value^(value>>>31);
    }

    private static boolean finite(double... values) {
        for(double value:values)if(!Double.isFinite(value))return false;
        return true;
    }
}
