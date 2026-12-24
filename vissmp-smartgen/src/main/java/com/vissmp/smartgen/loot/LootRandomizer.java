package com.vissmp.smartgen.loot;

import com.vissmp.smartgen.VisSMP;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Turns a captured marker item into a fresh, rarity-weighted container inventory
 * whenever the structure is pasted. The marker is never left visible to players.
 */
public final class LootRandomizer {
    public static final String MARKER_NAME = "SmartGen Loot Chest";
    private static final String MARKER_KEY = "random_loot_container";
    private static final Map<LootRarity, List<Material>> POOL_CACHE = new ConcurrentHashMap<>();

    private LootRandomizer() {}

    /** Containers in a captured build become fresh-loot containers automatically. */
    public static boolean isLootContainer(Material type) {
        if (type == null) return false;
        String name = type.name();
        return type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.BARREL
                || name.equals("SHULKER_BOX") || name.endsWith("_SHULKER_BOX");
    }

    /** Adds an internal marker to the saved snapshot, never to the live world inventory. */
    public static ItemStack[] prepareForCapture(VisSMP plugin, Material type, ItemStack[] source) {
        ItemStack[] copy = cloneContents(source == null ? new ItemStack[0] : source);
        if (!plugin.getConfig().getBoolean("loot.auto-detect", true) || !isLootContainer(type) || copy.length == 0)
            return copy;
        copy[0] = createMarker(plugin);
        return copy;
    }

    public static ItemStack createMarker(VisSMP plugin) {
        ItemStack marker = new ItemStack(Material.PAPER);
        ItemMeta meta = marker.getItemMeta();
        meta.displayName(Component.text(MARKER_NAME));
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, MARKER_KEY), PersistentDataType.BYTE, (byte) 1);
        marker.setItemMeta(meta);
        return marker;
    }

    public static boolean isMarker(VisSMP plugin, ItemStack item) {
        if (item == null || item.getType() != Material.PAPER || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(
                new NamespacedKey(plugin, MARKER_KEY), PersistentDataType.BYTE);
    }

    public static ItemStack[] randomizeIfMarked(VisSMP plugin, ItemStack[] source) {
        if (source == null) return new ItemStack[0];
        boolean marked = false;
        for (ItemStack item : source) if (isMarker(plugin, item)) { marked = true; break; }
        if (!marked) return cloneContents(source);

        ItemStack[] result = new ItemStack[source.length];
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int min = Math.min(result.length, Math.max(0, plugin.getConfig().getInt("loot.min-items", 3)));
        int max = Math.min(result.length, Math.max(min, plugin.getConfig().getInt("loot.max-items", 8)));
        int count = random.nextInt(min, max + 1);
        int maxStack = Math.max(1, Math.min(64, plugin.getConfig().getInt("loot.max-stack-size", 4)));
        Map<LootRarity, List<Material>> pools = new EnumMap<>(LootRarity.class);

        for (int i = 0; i < count; i++) {
            int common = weight(plugin, "common", 70);
            int uncommon = weight(plugin, "uncommon", 22);
            int rare = weight(plugin, "rare", 7);
            int epic = weight(plugin, "epic", 1);
            if (common + uncommon + rare + epic == 0) {
                common = 70; uncommon = 22; rare = 7; epic = 1;
            }
            LootRarity tier = LootRarity.roll(random, common, uncommon, rare, epic);
            List<Material> pool = pools.computeIfAbsent(tier, value -> pool(plugin, value));
            if (pool.isEmpty()) {
                for (LootRarity fallback : LootRarity.values()) {
                    List<Material> candidate = pools.computeIfAbsent(fallback, value -> pool(plugin, value));
                    if (!candidate.isEmpty()) { pool = candidate; break; }
                }
            }
            if (pool.isEmpty()) break;

            Material material = pool.get(random.nextInt(pool.size()));
            int slot = emptySlot(result, random);
            if (slot < 0) break;
            int amount = random.nextInt(1, Math.min(maxStack, material.getMaxStackSize()) + 1);
            result[slot] = new ItemStack(material, amount);
        }
        return result;
    }

    private static int weight(VisSMP plugin, String tier, int fallback) {
        return Math.max(0, Math.min(1_000_000,
                plugin.getConfig().getInt("loot.rarity-weights." + tier, fallback)));
    }

    /** Clears cached item pools after configuration changes. */
    public static void clearPoolCache() {
        POOL_CACHE.clear();
    }

    private static List<Material> pool(VisSMP plugin, LootRarity tier) {
        return POOL_CACHE.computeIfAbsent(tier, ignored -> discoverPool(plugin, tier));
    }

    private static List<Material> discoverPool(VisSMP plugin, LootRarity tier) {
        List<String> overrides = plugin.getConfig().getStringList(
                "loot.items." + tier.name().toLowerCase(java.util.Locale.ROOT));
        List<Material> materials = new ArrayList<>();
        if (!overrides.isEmpty()) {
            for (String name : overrides) {
                Material material = Material.matchMaterial(name);
                if (material != null && material.isItem() && !material.isAir()) materials.add(material);
            }
            return materials;
        }

        // Use Paper's actual vanilla item rarity instead of maintaining a guessed material list.
        for (Material material : Material.values()) {
            if (!material.isItem() || material.isAir() || material.isLegacy()) continue;
            String rarity;
            try {
                var meta = new ItemStack(material).getItemMeta();
                rarity = meta != null && meta.hasRarity()
                        ? meta.getRarity().name()
                        : material.getItemRarity().name();
            } catch (RuntimeException ignored) {
                continue;
            }
            if (tier.name().equalsIgnoreCase(rarity)) materials.add(material);
        }
        return materials;
    }

    private static int emptySlot(ItemStack[] contents, ThreadLocalRandom random) {
        int start = random.nextInt(contents.length);
        for (int offset = 0; offset < contents.length; offset++) {
            int slot = (start + offset) % contents.length;
            if (contents[slot] == null || contents[slot].getType().isAir()) return slot;
        }
        return -1;
    }

    private static ItemStack[] cloneContents(ItemStack[] source) {
        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) copy[i] = source[i] == null ? null : source[i].clone();
        return copy;
    }
}
