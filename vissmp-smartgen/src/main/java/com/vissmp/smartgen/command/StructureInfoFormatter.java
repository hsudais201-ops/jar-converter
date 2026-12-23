package com.vissmp.smartgen.command;

import com.vissmp.smartgen.structure.StructureStore;
import java.util.List;
import java.util.TreeSet;

/** Formats stable, human-readable structure inspection details. */
public final class StructureInfoFormatter {
    private StructureInfoFormatter() {}

    public static List<String> format(StructureStore.Structure structure) {
        long volume = (long) structure.width() * structure.height() * structure.depth();
        String biomes = structure.biomes().isEmpty()
                ? "All biomes"
                : String.join(", ", new TreeSet<>(structure.biomes()));
        return List.of(
                "Structure: " + structure.name(),
                "Dimensions: " + structure.width() + " x " + structure.height() + " x " + structure.depth()
                        + " (" + volume + " total positions)",
                "Captured blocks: " + structure.blocks().size(),
                "Supported entities: " + structure.entities().size(),
                "Rarity weight: " + structure.rarity(),
                "Allowed biomes: " + biomes
        );
    }
}
