package com.vismp.secretplayer;

import java.util.List;

/** Deterministic, bounded fallback offsets for finding a safe nearby phantom spawn. */
final class PhantomSpawnPolicy {
    record Offset(int x, int z) { }

    private static final List<Offset> FALLBACK_OFFSETS = List.of(
            new Offset(2, 0), new Offset(2, 1), new Offset(1, 2), new Offset(0, 2),
            new Offset(-1, 2), new Offset(-2, 1), new Offset(-2, 0), new Offset(-2, -1),
            new Offset(-1, -2), new Offset(0, -2), new Offset(1, -2), new Offset(2, -1),
            new Offset(3, 0), new Offset(2, 2), new Offset(0, 3), new Offset(-2, 2),
            new Offset(-3, 0), new Offset(-2, -2), new Offset(0, -3), new Offset(2, -2)
    );

    private PhantomSpawnPolicy() { }

    static List<Offset> fallbackOffsets() {
        return FALLBACK_OFFSETS;
    }
}
