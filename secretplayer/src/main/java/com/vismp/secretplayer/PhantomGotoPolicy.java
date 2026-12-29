package com.vismp.secretplayer;

/** Pure validation for operator-requested phantom destinations. */
final class PhantomGotoPolicy {
    private PhantomGotoPolicy() { }

    static boolean isAllowed(double x, double y, double z, int minHeight, int maxHeight,
                             boolean insideWorldBorder, boolean chunkLoaded, boolean safePosition) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && y >= minHeight && y < maxHeight
                && insideWorldBorder && chunkLoaded && safePosition;
    }
}
