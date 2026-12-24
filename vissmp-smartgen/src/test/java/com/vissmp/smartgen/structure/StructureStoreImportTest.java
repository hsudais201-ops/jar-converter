package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StructureStoreImportTest {
    @Test
    void importedEntryKeepsLootMarkerInRuntimeCacheAndCopiesSignLines() {
        String[] sign = {"front", "", "", "", "back", "", "", ""};
        StructureStore.BlockEntry source = new StructureStore.BlockEntry(
                1, 2, 3, "minecraft:chest[facing=north]", "original-inventory", sign);

        StructureStore.BlockEntry imported = StructureStore.importedEntry(source, "randomized-loot-marker");

        assertEquals("randomized-loot-marker", imported.inventory());
        assertEquals(source.data(), imported.data());
        assertArrayEquals(sign, imported.signLines());
        assertNotSame(sign, imported.signLines());
    }

    @Test
    void importedEntryCanKeepNullInventoryAndSignData() {
        StructureStore.BlockEntry source = new StructureStore.BlockEntry(
                0, 0, 0, "minecraft:stone", null, null);

        StructureStore.BlockEntry imported = StructureStore.importedEntry(source, null);

        assertNull(imported.inventory());
        assertNull(imported.signLines());
    }
}
