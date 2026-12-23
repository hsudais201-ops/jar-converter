package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PlacementReportTest {
    @Test void calculatesTerrainDeltaAndPreservesMeasurements() {
        PlacementReport report = new PlacementReport(true, 12, 5, 8, 62, 67, 0, 2, List.of());
        assertTrue(report.valid());
        assertEquals(5, report.terrainDelta());
        assertEquals(12, report.width());
        assertEquals(2, report.protectedLiquidBlocks());
    }

    @Test void issuesAreDefensivelyCopied() {
        List<String> issues = new ArrayList<>();
        issues.add("Terrain is too steep.");
        PlacementReport report = new PlacementReport(false, 4, 3, 4, 10, 20, 2, 1, issues);
        issues.clear();
        assertEquals(List.of("Terrain is too steep."), report.issues());
        assertThrows(UnsupportedOperationException.class, () -> report.issues().add("other"));
    }

    @Test void zeroHeightDifferenceIsReportedAsFlat() {
        PlacementReport report = new PlacementReport(true, 1, 1, 1, 70, 70, 0, 0, List.of());
        assertEquals(0, report.terrainDelta());
    }
}
