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
        assertEquals(11, lines.size());
        assertTrue(lines.get(6).contains("Default"));
        assertTrue(lines.get(7).contains("Global world allowlist"));
        assertTrue(lines.get(8).contains("World build limits"));
        assertTrue(lines.get(9).contains("Global default"));
        assertTrue(lines.get(10).contains("Global default"));
        assertTrue(lines.get(0).contains("house"));
        assertTrue(lines.get(1).contains("10 x 5 x 8 (400 total positions)"));
        assertTrue(lines.get(2).contains("0"));
        assertTrue(lines.get(3).contains("0"));
        assertTrue(lines.get(4).contains("2.5"));
        assertTrue(lines.get(5).contains("All biomes"));
    }

    @Test void includesPerStructureGenerationOverrides() {
        var structure = new StructureStore.Structure("castle", 4, 6, 8,
                List.of(), List.of(), 1.0, Set.of());
        var lines = StructureInfoFormatter.format(structure, 0.25, Set.of("world", "world_nether"),
                new com.vissmp.smartgen.generation.StructureGenerationOverrides.HeightRange(-20, 120),
                350.0, "CLOCKWISE_90");
        assertEquals(11, lines.size());
        assertTrue(lines.get(6).contains("25.0%"));
        assertTrue(lines.get(7).contains("world, world_nether"));
        assertTrue(lines.get(8).contains("-20 to 120"));
        assertTrue(lines.get(9).contains("350.0 blocks"));
        assertTrue(lines.get(10).contains("CLOCKWISE_90"));
    }

    @Test void sortsBiomeNamesForStableOutput() {
        var structure = new StructureStore.Structure("tower", 2, 3, 4,
                List.of(), List.of(), 1.0, Set.of("TAIGA", "DESERT"));
        assertTrue(StructureInfoFormatter.format(structure).get(5).endsWith("DESERT, TAIGA"));
    }
}
