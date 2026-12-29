package com.vismp.secretplayer;

/** Bounds short-lived visual effects used by horror scenes. */
public final class SceneEffectPolicy {
    public static final int MIN_BLINDNESS_TICKS = 1;
    public static final int MAX_BLINDNESS_TICKS = 40;
    public static final int DEFAULT_BLINDNESS_TICKS = 12;

    private SceneEffectPolicy() { }

    public static boolean allowsSceneEffects(boolean optedOut) {
        return !optedOut;
    }

    public static int boundedBlindnessTicks(int configuredTicks) {
        return Math.max(MIN_BLINDNESS_TICKS, Math.min(MAX_BLINDNESS_TICKS, configuredTicks));
    }
}
