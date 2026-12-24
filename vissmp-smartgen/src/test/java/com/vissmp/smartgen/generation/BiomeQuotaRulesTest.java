package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import java.util.HashMap;
import static org.junit.jupiter.api.Assertions.*;

class BiomeQuotaRulesTest {
    @Test void tracksCountsIndependentlyByStructureAndBiome() {
        var counts=new HashMap<String,Integer>();
        BiomeQuotaRules.record(counts,"castle","PLAINS");
        BiomeQuotaRules.record(counts,"castle","DESERT");
        BiomeQuotaRules.record(counts,"tower","PLAINS");
        assertEquals(1,counts.get(BiomeQuotaRules.countKey("castle","PLAINS")));
        assertEquals(1,counts.get(BiomeQuotaRules.countKey("castle","DESERT")));
        assertEquals(1,counts.get(BiomeQuotaRules.countKey("tower","PLAINS")));
        assertEquals(2,counts.get(BiomeQuotaRules.countKey("castle","*")));
    }

    @Test void enforcesSpecificAndAllBiomeCaps() {
        var counts=new HashMap<String,Integer>();
        BiomeQuotaRules.record(counts,"castle","PLAINS");
        BiomeQuotaRules.record(counts,"castle","DESERT");
        assertTrue(BiomeQuotaRules.isReached(counts,"castle","PLAINS",1,null));
        assertFalse(BiomeQuotaRules.isReached(counts,"castle","FOREST",1,null));
        assertTrue(BiomeQuotaRules.isReached(counts,"castle","FOREST",null,2));
    }

    @Test void clearsAllCountsForDeletedStructureOnly() {
        var counts=new HashMap<String,Integer>();
        BiomeQuotaRules.record(counts,"castle","PLAINS");
        BiomeQuotaRules.record(counts,"castle","DESERT");
        BiomeQuotaRules.record(counts,"tower","PLAINS");
        BiomeQuotaRules.clearStructure(counts,"CASTLE");
        assertEquals(0,counts.getOrDefault(BiomeQuotaRules.countKey("castle","*"),0));
        assertEquals(1,counts.get(BiomeQuotaRules.countKey("tower","PLAINS")));
    }

    @Test void allAliasReadsAggregateCount() {
        var counts=new HashMap<String,Integer>();
        BiomeQuotaRules.record(counts,"castle","PLAINS");
        BiomeQuotaRules.record(counts,"castle","DESERT");
        assertEquals(counts.get(BiomeQuotaRules.countKey("castle","*")),
                counts.get(BiomeQuotaRules.countKey("castle","ALL")));
    }

    @Test void normalizesKeysCaseInsensitively() {
        var counts=new HashMap<String,Integer>();
        BiomeQuotaRules.record(counts,"Castle","plains");
        assertEquals(1,counts.get(BiomeQuotaRules.countKey("CASTLE","PLAINS")));
    }

    @Test void counterSaturatesInsteadOfOverflowingAndReopeningQuota() {
        var counts=new HashMap<String,Integer>();
        counts.put(BiomeQuotaRules.countKey("castle","PLAINS"),Integer.MAX_VALUE);
        counts.put(BiomeQuotaRules.countKey("castle","*"),Integer.MAX_VALUE);
        BiomeQuotaRules.record(counts,"castle","PLAINS");
        assertEquals(Integer.MAX_VALUE,counts.get(BiomeQuotaRules.countKey("castle","PLAINS")));
        assertEquals(Integer.MAX_VALUE,counts.get(BiomeQuotaRules.countKey("castle","*")));
        assertTrue(BiomeQuotaRules.isReached(counts,"castle","PLAINS",1_000_000,1_000_000));
    }

    @Test void allAliasDoesNotIncrementAggregateCounterTwice() {
        var counts=new HashMap<String,Integer>();
        BiomeQuotaRules.record(counts,"castle","ALL");
        assertEquals(1,counts.get(BiomeQuotaRules.countKey("castle","*")));
    }
}
