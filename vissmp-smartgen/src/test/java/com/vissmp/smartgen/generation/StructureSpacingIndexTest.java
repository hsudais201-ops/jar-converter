package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StructureSpacingIndexTest {
    @Test void detectsNearbyChunksInSameAndAdjacentBuckets() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        index.addChunk("world", 0, 0);
        assertTrue(index.isTooClose("world", 250, 8, 300));
        assertFalse(index.isTooClose("world", 400, 8, 300));
    }

    @Test void exactLocationsAreUsedInsteadOfChunkCenters() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        index.addLocation("world", 15, 15);
        assertTrue(index.isTooClose("world", 20, 15, 6));
        assertFalse(index.isTooClose("world", 8, 8, 6));
    }

    @Test void rejectsNonFiniteLocations() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        assertThrows(IllegalArgumentException.class,
                () -> index.addLocation("world", Double.NaN, 0));
        assertThrows(IllegalArgumentException.class,
                () -> index.addLocation("world", 0, Double.POSITIVE_INFINITY));
    }

    @Test void keepsWorldsSeparateAndHonorsZeroSpacing() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        index.addChunk("world", 0, 0);
        assertFalse(index.isTooClose("nether", 8, 8, 300));
        assertFalse(index.isTooClose("world", 8, 8, 0));
    }

    @Test void supportsNegativeCoordinatesAndLargeSpacingFallback() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        index.addChunk("world", -30, -30);
        assertTrue(index.isTooClose("world", -470, -470, 1000));
    }

    @Test void invalidSpacingAndCoordinatesFailClosed() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        index.addChunk("world", 0, 0);
        assertTrue(index.isTooClose("world", 8, 8, Double.NaN));
        assertTrue(index.isTooClose("world", 8, 8, Double.POSITIVE_INFINITY));
        assertTrue(index.isTooClose("world", Double.NaN, 8, 10));
    }

    @Test void invalidInputsFailClosedEvenWhenIndexIsEmptyOrSpacingIsZero() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        assertTrue(index.isTooClose("world", Double.NaN, 0, 0));
        assertTrue(index.isTooClose("world", 0, 0, Double.NaN));
        assertTrue(index.isTooClose("", 0, 0, 0));
        assertTrue(index.isTooClose("world", 0, 0, -1));
    }

    @Test void rejectsCoordinatesOutsideSpatialBucketRange() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        assertThrows(IllegalArgumentException.class,
                () -> index.addLocation("world", Double.MAX_VALUE, 0));
        assertTrue(index.isTooClose("world", Double.MAX_VALUE, 0, 10));
    }

    @Test void clearResetsAllIndexedLocations() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        index.addChunk("world", 1, 1);
        index.clear();
        assertEquals(0, index.size());
        assertFalse(index.isTooClose("world", 24, 24, 100));
    }

    @Test void rejectsMissingWorldNames() {
        StructureSpacingIndex index = new StructureSpacingIndex();
        assertThrows(IllegalArgumentException.class, () -> index.addChunk("", 0, 0));
    }
}
