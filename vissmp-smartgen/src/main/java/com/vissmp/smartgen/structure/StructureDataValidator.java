package com.vissmp.smartgen.structure;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Base64;

/** Strict, Bukkit-independent validation for persisted structure metadata and entries. */
public final class StructureDataValidator {
    private static final int MAX_AXIS = 512;
    private static final long MAX_VOLUME = 1_000_000L;
    private static final int MAX_ENTRIES = 100_000;
    private static final int MAX_INVENTORY_BASE64 = 2_000_000;
    private static final int MAX_SIGN_LINE_LENGTH = 384;
    private static final int MAX_ENTITY_ITEM_BASE64 = 2_000_000;
    private static final int MAX_ENTITY_ITEM_BYTES = 1_500_000;

    private StructureDataValidator() {}

    /** Rejects oversized or malformed serialized equipment/item-frame payloads before storage. */
    public static void validateEntityItemData(String payload) {
        validateEntityItemData(payload, true);
    }

    /** Validates optional entity payloads such as paintings, which have no item inventory. */
    public static void validateEntityItemData(String payload, boolean required) {
        if (payload == null || payload.isBlank()) {
            if (required) throw new IllegalArgumentException("missing entity item payload");
            return;
        }
        if (payload.length() > MAX_ENTITY_ITEM_BASE64)
            throw new IllegalArgumentException("invalid or excessive entity item payload");
        final byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(payload);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("invalid entity item Base64", ex);
        }
        if (decoded.length > MAX_ENTITY_ITEM_BYTES)
            throw new IllegalArgumentException("entity item payload is too large");
    }

    /** Bounds optional species-specific YAML so a crafted structure cannot exhaust memory. */
    public static void validateMobData(String payload) {
        if (payload != null && payload.length() > 16_384)
            throw new IllegalArgumentException("mob-specific entity data exceeds 16 KiB");
    }

    /** Entity origins must be inside the half-open block-volume bounds. */
    public static boolean isEntityWithinBounds(double x, double y, double z,
                                               int width, int height, int depth) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && x >= 0 && x < width && y >= 0 && y < height && z >= 0 && z < depth;
    }

    public static void validate(String name, int width, int height, int depth,
                                List<StructureStore.BlockEntry> blocks,
                                double rarity, Set<String> biomes) {
        if (name == null || !name.matches("[A-Za-z0-9_-]{1,32}"))
            throw new IllegalArgumentException("invalid structure name");
        if (width < 1 || height < 1 || depth < 1
                || width > MAX_AXIS || height > MAX_AXIS || depth > MAX_AXIS
                || (long) width * height * depth > MAX_VOLUME)
            throw new IllegalArgumentException("invalid or excessive structure dimensions");
        if (!Double.isFinite(rarity) || rarity < 0 || rarity > 1_000_000)
            throw new IllegalArgumentException("invalid rarity");
        if (blocks == null || blocks.isEmpty() || blocks.size() > MAX_ENTRIES)
            throw new IllegalArgumentException("invalid or excessive block entry count");

        Set<Long> positions = new HashSet<>();
        for (StructureStore.BlockEntry block : blocks) {
            if (block == null || block.x() < 0 || block.x() >= width
                    || block.y() < 0 || block.y() >= height
                    || block.z() < 0 || block.z() >= depth)
                throw new IllegalArgumentException("block coordinate outside structure dimensions");
            long key = (((long) block.x()) << 42) ^ (((long) block.y()) << 21) ^ block.z();
            if (!positions.add(key)) throw new IllegalArgumentException("duplicate block coordinate");
            if (block.data() == null || block.data().isBlank() || block.data().length() > 512)
                throw new IllegalArgumentException("invalid block data string");
            if (block.inventory() != null) {
                if (block.inventory().isBlank() || block.inventory().length() > MAX_INVENTORY_BASE64)
                    throw new IllegalArgumentException("invalid or excessive inventory payload");
                final byte[] decoded;
                try {
                    decoded = Base64.getDecoder().decode(block.inventory());
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("invalid inventory Base64", ex);
                }
                if (decoded.length > 1_500_000)
                    throw new IllegalArgumentException("inventory payload is too large");
            }
            if (block.signLines() != null) {
                if (block.signLines().length != 8)
                    throw new IllegalArgumentException("sign data must contain eight lines");
                for (String line : block.signLines()) {
                    if (line == null || line.length() > MAX_SIGN_LINE_LENGTH)
                        throw new IllegalArgumentException("invalid sign line");
                }
            }
        }
        if (biomes != null) for (String biome : biomes) {
            if (biome == null || biome.isBlank() || biome.length() > 128)
                throw new IllegalArgumentException("invalid biome identifier");
        }
    }
}
