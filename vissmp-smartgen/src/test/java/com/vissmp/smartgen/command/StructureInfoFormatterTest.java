package com.vissmp.smartgen.command;

import com.vissmp.smartgen.structure.StructureStore;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class StructureInfoFormatterTest {
    @Test void reportsDimensionsCountsRarityAndAllBiomes() {
        var structure = new StructureStore.Structure("house", 10, 5, 8,
                List.of(), List.of(), 2.5, Set.of());
        var lines = StructureInfoFormatter.format(structure);
        assertEquals(6, lines.size());
        assertTrue(lines.get(0).contains("house"));
        assertTrue(lines.get(1).contains("10 x 5 x 8 (400 total positions)"));
        assertTrue(lines.get(2).contains("0"));
        assertTrue(lines.get(3).contains("0"));
        assertTrue(lines.get(4).contains("2.5"));
        assertTrue(lines.get(5).contains("All biomes"));
    }

    @Test void sortsBiomeNamesForStableOutput() {
        var structure = new StructureStore.Structure("tower", 2, 3, 4,
                List.of(), List.of(), 1.0, Set.of("TAIGA", "DESERT"));
        assertTrue(StructureInfoFormatter.format(structure).get(5).endsWith("DESERT, TAIGA"));
    }
}
