package com.vissmp.smartgen.generation;

import org.bukkit.block.structure.StructureRotation;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Validates optional per-structure generation overrides. */
public final class StructureGenerationOverrides {
    private StructureGenerationOverrides() {}

    public static double chance(double value) {
        if (!Double.isFinite(value) || value < 0 || value > 1)
            throw new IllegalArgumentException("Chance must be between 0 and 1 (0% to 100%).");
        return value;
    }

    public static Set<String> worlds(Set<String> values) {
        if (values == null) return null;
        Set<String> normalized = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String value : values) {
            if (value == null) throw new IllegalArgumentException("World names cannot be null.");
            String name = value.trim();
            if (name.isEmpty() || name.length() > 64
                    || name.contains("/") || name.contains("\\") || name.indexOf(',') >= 0
                    || name.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("World names must be 1-64 characters and cannot contain path separators or commas.");
            }
            normalized.add(name);
        }
        return normalized;
    }

    public record HeightRange(int minY, int maxY) {
        public HeightRange {
            if (minY < -2048 || maxY > 4096 || minY > maxY)
                throw new IllegalArgumentException("Height range must satisfy -2048 <= minimum <= maximum <= 4096.");
        }
        public boolean contains(int baseY, int structureHeight) {
            return baseY >= minY && (long) baseY + structureHeight - 1L <= maxY;
        }
    }

    public static double spacing(double value) {
        if (!Double.isFinite(value) || value < 0 || value > 1_000_000)
            throw new IllegalArgumentException("Spacing must be between 0 and 1000000 blocks.");
        return value;
    }

    public static String rotation(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Rotation is required.");
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!normalized.equals("RANDOM")) {
            try { StructureRotation.valueOf(normalized); }
            catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Rotation must be NONE, CLOCKWISE_90, CLOCKWISE_180, COUNTERCLOCKWISE_90 or RANDOM.");
            }
        }
        return normalized;
    }
}
