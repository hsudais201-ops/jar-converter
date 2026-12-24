package com.vissmp.smartgen.command;

import com.vissmp.smartgen.structure.StructureStore;
import java.util.List;
import java.util.TreeSet;
import java.util.Set;
import com.vissmp.smartgen.generation.StructureGenerationOverrides;

/** Formats stable, human-readable structure inspection details. */
public final class StructureInfoFormatter {
    private StructureInfoFormatter() {}

    public static List<String> format(StructureStore.Structure structure) {
        return format(structure, null, null, null, null, null);
    }

    public static List<String> format(StructureStore.Structure structure, StructureStore store) {
        return format(structure, store.chanceOverride(structure.name()), store.worldsOverride(structure.name()),
                store.heightOverride(structure.name()), store.spacingOverride(structure.name()),
                store.rotationOverride(structure.name()));
    }

    static List<String> format(StructureStore.Structure structure, Double chance, Set<String> worlds,
                               StructureGenerationOverrides.HeightRange height, Double spacing, String rotation) {
        long volume = (long) structure.width() * structure.height() * structure.depth();
        String biomes = structure.biomes().isEmpty()
                ? "All biomes"
                : String.join(", ", new TreeSet<>(structure.biomes()));
        String worldPolicy = worlds == null ? "Global world allowlist (default)"
                : worlds.isEmpty() ? "All worlds (still subject to global allowlist)"
                : String.join(", ", new TreeSet<>(worlds));
        String heightPolicy = height == null ? "World build limits (default)"
                : height.minY() + " to " + height.maxY() + " (inclusive)";
        return List.of(
                "Structure: " + structure.name(),
                "Dimensions: " + structure.width() + " x " + structure.height() + " x " + structure.depth()
                        + " (" + volume + " total positions)",
                "Captured blocks: " + structure.blocks().size(),
                "Supported entities: " + structure.entities().size(),
                "Rarity weight: " + structure.rarity(),
                "Allowed biomes: " + biomes,
                "Natural generation chance: " + (chance == null ? "Default" : (chance * 100) + "%"),
                "World restriction: " + worldPolicy,
                "Height restriction: " + heightPolicy,
                "Minimum spacing: " + (spacing == null ? "Global default" : spacing + " blocks"),
                "Rotation: " + (rotation == null ? "Global default" : rotation)
        );
    }
}
