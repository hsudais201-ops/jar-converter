package com.vissmp.smartgen.generation;

import java.util.Locale;
import java.util.Map;

/** Shared counting rules for successful natural structure placements by biome. */
public final class BiomeQuotaRules {
    private BiomeQuotaRules() {}

    public static String countKey(String structure,String biome) {
        if(structure==null||structure.isBlank()||biome==null||biome.isBlank())
            throw new IllegalArgumentException("Structure and biome are required.");
        String normalizedBiome=biome.trim().equalsIgnoreCase("ALL")?"*":biome.trim().toUpperCase(Locale.ROOT);
        return structure.trim().toLowerCase(Locale.ROOT)+"|"+normalizedBiome;
    }

    public static boolean isReached(Map<String,Integer> counts,String structure,String biome,
                                    Integer biomeLimit,Integer allBiomesLimit) {
        if(counts==null)throw new IllegalArgumentException("Counts are required.");
        return (biomeLimit!=null&&counts.getOrDefault(countKey(structure,biome),0)>=biomeLimit)
                ||(allBiomesLimit!=null&&counts.getOrDefault(countKey(structure,"*"),0)>=allBiomesLimit);
    }

    /** Removes all counters when a saved structure is permanently deleted. */
    public static void clearStructure(Map<String,Integer> counts,String structure) {
        if(counts==null)throw new IllegalArgumentException("Counts are required.");
        if(structure==null||structure.isBlank())throw new IllegalArgumentException("Structure is required.");
        String prefix=structure.trim().toLowerCase(Locale.ROOT)+"|";
        counts.keySet().removeIf(key->key.startsWith(prefix));
    }

    /**
     * Records one successful placement. Saturation keeps corrupted or extremely old
     * ledgers from wrapping a counter negative and accidentally reopening a quota.
     */
    public static void record(Map<String,Integer> counts,String structure,String biome) {
        if(counts==null)throw new IllegalArgumentException("Counts are required.");
        String biomeKey=countKey(structure,biome);
        String aggregateKey=countKey(structure,"*");
        incrementSaturated(counts,biomeKey);
        if(!biomeKey.equals(aggregateKey))incrementSaturated(counts,aggregateKey);
    }

    private static void incrementSaturated(Map<String,Integer> counts,String key) {
        counts.merge(key,1,(current,increment)->current==Integer.MAX_VALUE
                ?Integer.MAX_VALUE:Math.max(0,current)+increment);
    }
}
