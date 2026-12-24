package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StructureStoreBiomeNormalizationTest {
    @Test
    void normalizesBiomeNamesCaseInsensitively() {
        var known = java.util.Set.of("PLAINS", "DESERT");
        assertEquals(java.util.Set.of("PLAINS", "DESERT"),
                StructureStore.normalizeBiomes(List.of("plains", " Desert "), known::contains));
    }

    @Test
    void rejectsUnknownOrBlankBiomeNames() {
        assertThrows(IllegalArgumentException.class,
                () -> StructureStore.normalizeBiomes(List.of("not_a_biome"), name -> false));
        assertThrows(IllegalArgumentException.class,
                () -> StructureStore.normalizeBiomes(List.of(" "), name -> true));
    }
}
