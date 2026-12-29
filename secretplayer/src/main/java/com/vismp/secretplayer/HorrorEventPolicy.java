package com.vismp.secretplayer;

import java.util.random.RandomGenerator;

/** Pure timing rules for the opt-in automatic horror-event scheduler. */
public final class HorrorEventPolicy {
    private HorrorEventPolicy() {}

    public static int nextDelaySeconds(int minimum, int maximum, RandomGenerator random) {
        if (minimum < 1 || maximum < minimum) {
            throw new IllegalArgumentException("interval must satisfy 1 <= minimum <= maximum");
        }
        if (random == null) throw new IllegalArgumentException("random is required");
        return random.nextInt(minimum, maximum + 1);
    }

    public static boolean cooldownReady(long nextAllowedAtMillis, long nowMillis) {
        return nowMillis >= nextAllowedAtMillis;
    }
}
