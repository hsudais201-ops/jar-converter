package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StructureFootprintIndexTest {
    @Test void detectsPartialAndContainedOverlaps() {
        StructureFootprintIndex index = new StructureFootprintIndex();
        index.add("world", 10, 10, 12, 8);
        assertTrue(index.overlaps("world", 20, 12, 4, 4));
        assertTrue(index.overlaps("world", 12, 12, 2, 2));
        assertFalse(index.overlaps("world", 22, 10, 3, 8));
    }

    @Test void touchingEdgesAreNotOverlaps() {
        StructureFootprintIndex index = new StructureFootprintIndex();
        index.add("world", 0, 0, 10, 10);
        assertFalse(index.overlaps("world", 10, 0, 2, 10));
        assertFalse(index.overlaps("world", 0, 10, 10, 2));
    }

    @Test void separatesWorldsAndSupportsNegativeCoordinates() {
        StructureFootprintIndex index = new StructureFootprintIndex();
        index.add("world", -20, -20, 10, 10);
        assertTrue(index.overlaps("world", -15, -15, 2, 2));
        assertFalse(index.overlaps("nether", -15, -15, 2, 2));
    }

    @Test void validatesDimensionsAndWorld() {
        StructureFootprintIndex index = new StructureFootprintIndex();
        assertThrows(IllegalArgumentException.class, () -> index.add("", 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> index.add("world", 0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> index.overlaps("world", 0, 0, -1, 1));
    }

    @Test void clearRemovesAllFootprints() {
        StructureFootprintIndex index = new StructureFootprintIndex();
        index.add("world", 0, 0, 4, 4);
        index.clear();
        assertEquals(0, index.size());
        assertFalse(index.overlaps("world", 1, 1, 2, 2));
    }
}
