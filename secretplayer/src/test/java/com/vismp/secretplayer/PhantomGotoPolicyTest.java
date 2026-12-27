package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhantomGotoPolicyTest {
    private boolean allowed(double x, double y, double z,
                             boolean border, boolean loaded, boolean safe) {
        return PhantomGotoPolicy.isAllowed(x, y, z, -64, 320, border, loaded, safe);
    }

    @Test
    void acceptsOnlyFiniteSafeLoadedLocationsInsideTheBorder() {
        assertTrue(allowed(12.5, 70.0, -4.5, true, true, true));
        assertFalse(allowed(Double.NaN, 70, 0, true, true, true));
        assertFalse(allowed(0, Double.POSITIVE_INFINITY, 0, true, true, true));
        assertFalse(allowed(0, 70, Double.NEGATIVE_INFINITY, true, true, true));
        assertFalse(allowed(0, 70, 0, false, true, true));
        assertFalse(allowed(0, 70, 0, true, false, true));
        assertFalse(allowed(0, 70, 0, true, true, false));
    }

    @Test
    void rejectsCoordinatesOutsideWorldHeight() {
        assertFalse(PhantomGotoPolicy.isAllowed(0, -64.01, 0, -64, 320, true, true, true));
        assertFalse(PhantomGotoPolicy.isAllowed(0, 320, 0, -64, 320, true, true, true));
    }
}
