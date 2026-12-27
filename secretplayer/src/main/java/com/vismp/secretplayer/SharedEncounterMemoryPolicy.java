package com.vismp.secretplayer;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Short-lived, target-scoped memory shared by phantoms in one active encounter. */
final class SharedEncounterMemoryPolicy {
    private SharedEncounterMemoryPolicy() { }

    static void remember(Map<Integer, Long> memory, int sector, long nowNanos,
                         long ttlNanos, int maximum) {
        if (memory == null || sector < 0 || sector > 7 || nowNanos < 0
                || ttlNanos <= 0 || maximum < 1 || maximum > 8) {
            throw new IllegalArgumentException("Memory, sector 0–7, timestamp, TTL, and capacity 1–8 are required.");
        }
        expire(memory, nowNanos, ttlNanos);
        memory.remove(sector);
        memory.put(sector, nowNanos);
        while (memory.size() > maximum) {
            Iterator<Integer> oldest = memory.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    /** Picks the least recently exposed compass sector, with stable rank-based tie breaking. */
    static int chooseSector(Map<Integer, Long> memory, long nowNanos, long ttlNanos,
                            long seed, int rank) {
        if (memory == null || nowNanos < 0 || ttlNanos <= 0 || rank < 0) {
            throw new IllegalArgumentException("Memory, timestamp, TTL, and non-negative rank are required.");
        }
        expire(memory, nowNanos, ttlNanos);
        long mixed = seed ^ (0x9E3779B97F4A7C15L * (rank + 1L));
        mixed ^= mixed >>> 30;
        mixed *= 0xBF58476D1CE4E5B9L;
        mixed ^= mixed >>> 27;
        int start = (int) Math.floorMod(mixed, 8);
        int selected = start;
        long oldest = Long.MAX_VALUE;
        for (int offset = 0; offset < 8; offset++) {
            int sector = (start + offset) & 7;
            long seen = memory.getOrDefault(sector, Long.MIN_VALUE);
            if (seen < oldest) {
                oldest = seen;
                selected = sector;
            }
        }
        return selected;
    }

    static void expire(Map<Integer, Long> memory, long nowNanos, long ttlNanos) {
        if (memory == null || nowNanos < 0 || ttlNanos <= 0) {
            throw new IllegalArgumentException("Memory, timestamp, and positive TTL are required.");
        }
        memory.entrySet().removeIf(entry -> entry.getValue() == null
                || entry.getValue() < 0 || nowNanos - entry.getValue() >= ttlNanos);
    }
}
