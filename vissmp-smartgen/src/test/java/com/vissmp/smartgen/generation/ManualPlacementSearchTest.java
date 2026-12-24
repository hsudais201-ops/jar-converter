package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ManualPlacementSearchTest {
    @Test void alwaysChecksExactOriginFirstEvenWithOddRadiusAndStep() {
        var offsets = ManualPlacementSearch.offsets(15, 2, 64);
        assertFalse(offsets.isEmpty());
        assertEquals(new ManualPlacementSearch.Offset(0, 0, 0), offsets.get(0));
    }

    @Test void candidatesAreNearestFirstAndWithinRadius() {
        int radius = 9;
        var offsets = ManualPlacementSearch.offsets(radius, 2, 512);
        int previous = -1;
        for (var offset : offsets) {
            assertTrue(offset.distanceSquared() >= previous);
            assertTrue(offset.x() * offset.x() + offset.z() * offset.z() <= radius * radius);
            previous = offset.distanceSquared();
        }
    }

    @Test void respectsCandidateLimitAndReturnsImmutableResults() {
        var offsets = ManualPlacementSearch.offsets(64, 1, 12);
        assertEquals(12, offsets.size());
        assertThrows(UnsupportedOperationException.class,
                () -> offsets.add(new ManualPlacementSearch.Offset(1, 1, 2)));
    }

    @Test void clampsInvalidConfigurationToSafeBounds() {
        var offsets = ManualPlacementSearch.offsets(1000, 0, 9999);
        assertTrue(offsets.size() <= 512);
        assertEquals(0, offsets.get(0).distanceSquared());
    }
}
