package com.vissmp.smartgen.generation;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.structure.StructureStore;
import com.vissmp.smartgen.loot.LootRandomizer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Per-structure mob profiles and rarity-scaled spawning after natural generation.
 * Profiles are stored separately so older structure snapshots remain compatible.
 */
public final class MobSpawnManager {
    private static final Set<String> EXCLUDED = Set.of(
            "PLAYER", "ENDER_DRAGON", "WITHER", "WARDEN", "GIANT", "ELDER_GUARDIAN",
            "ARMOR_STAND", "ITEM_FRAME", "GLOW_ITEM_FRAME", "PAINTING"
    );
    private final VisSMP plugin;
    private final File profilesFile;
    private YamlConfiguration profiles;

    public MobSpawnManager(VisSMP plugin) {
        this.plugin = plugin;
        this.profilesFile = new File(plugin.getDataFolder(), "mob-profiles.yml");
        load();
    }

    public synchronized void load() {
        profiles = YamlConfiguration.loadConfiguration(profilesFile);
    }

    public synchronized List<String> selected(String structure) {
        String canonical = canonicalStructureName(structure);
        return canonical == null ? List.of()
                : profiles.getStringList("structures." + profileKey(canonical) + ".mobs");
    }

    public synchronized void add(String structure, String rawType) throws IOException {
        String canonical = requireStructure(structure);
        EntityType type = parseMob(rawType);
        List<String> values = new ArrayList<>(selected(canonical));
        if (values.stream().noneMatch(value -> value.equalsIgnoreCase(type.name())))
            values.add(type.name());
        values.sort(String.CASE_INSENSITIVE_ORDER);
        profiles.set("structures." + profileKey(canonical) + ".mobs", values);
        saveOrRestore();
    }

    public synchronized void remove(String structure, String rawType) throws IOException {
        String canonical = requireStructure(structure);
        EntityType type = parseMob(rawType);
        List<String> values = new ArrayList<>(selected(canonical));
        values.removeIf(value -> value.equalsIgnoreCase(type.name()));
        profiles.set("structures." + profileKey(canonical) + ".mobs", values);
        saveOrRestore();
    }

    public synchronized void clear(String structure) throws IOException {
        String canonical = requireStructure(structure);
        profiles.set("structures." + profileKey(canonical) + ".mobs", null);
        saveOrRestore();
    }

    public synchronized void removeStructure(String structure) throws IOException {
        String canonical = canonicalStructureName(structure);
        if (canonical == null) {
            var section = profiles.getConfigurationSection("structures");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    if (key.equalsIgnoreCase(structure)) { canonical = key; break; }
                }
            }
        }
        if (canonical != null) profiles.set("structures." + canonical, null);
        saveOrRestore();
    }

    private void saveOrRestore() throws IOException {
        try {
            save();
        } catch (IOException failure) {
            profiles = YamlConfiguration.loadConfiguration(profilesFile);
            throw failure;
        }
    }

    public List<String> availableMobs() {
        return Arrays.stream(EntityType.values())
                .filter(MobSpawnManager::isAllowed)
                .map(Enum::name).sorted().toList();
    }

    public int spawnSafely(StructureStore.Structure structure, Location origin, int width, int depth) {
        try {
            return spawnForGeneratedStructure(structure, origin, width, depth);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Mob spawning failed for " + structure.name() + "; structure placement will remain valid: " + ex.getMessage());
            return 0;
        }
    }

    public int spawnForGeneratedStructure(StructureStore.Structure structure, Location origin,
                                           int width, int depth) {
        List<String> choices = selected(structure.name());
        if (choices.isEmpty() || origin.getWorld() == null) return 0;

        World world = origin.getWorld();
        int minItems = Math.max(1, Math.min(100, plugin.getConfig().getInt("mobs.min-per-structure", 5)));
        int maxItems = Math.max(minItems, Math.min(100, plugin.getConfig().getInt("mobs.max-per-structure", 20)));
        int rarityScore = 0;
        List<Location> safeSpots = new ArrayList<>();
        List<Location> waterSpots = new ArrayList<>();

        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                for (int y = 0; y < structure.height(); y++) {
                    Block block = world.getBlockAt(origin.getBlockX() + x, origin.getBlockY() + y,
                            origin.getBlockZ() + z);
                    if (LootRandomizer.isLootContainer(block.getType()) && block.getState() instanceof Container container) {
                        ItemStack[] contents = container instanceof Chest chest
                                ? chest.getBlockInventory().getContents()
                                : container.getInventory().getContents();
                        for (ItemStack item : contents) {
                            if (item == null || item.getType().isAir()) continue;
                            rarityScore += rarityPoints(item);
                        }
                    }
                    if (block.getType() == Material.WATER) {
                        Block above = block.getRelative(0, 1, 0);
                        if (isSafeWaterSpawn(block.getType(), above.isPassable(), above.getType()))
                            waterSpots.add(block.getLocation().add(0.5, 0, 0.5));
                    } else if (block.getType().isAir()) {
                        Block below = block.getRelative(0, -1, 0);
                        Block above = block.getRelative(0, 1, 0);
                        Block aboveTwo = block.getRelative(0, 2, 0);
                        if (isSafeLandSpawn(below.getType().isSolid(), block.getType().isAir(), below.getType(), above.isPassable(), above.getType())
                                && aboveTwo.isPassable() && !isHazard(aboveTwo.getType()))
                            safeSpots.add(block.getLocation().add(0.5, 0, 0.5));
                    }
                }
            }
        }
        // Mob profiles are independent of loot-container presence. Empty structures
        // can still host mobs; rarity only changes the count when loot exists.
        if (!hasSafeSpawnSpots(!safeSpots.isEmpty(), !waterSpots.isEmpty())) return 0;

        // Every tier contributes more than the previous one; the global cap is authoritative.
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<String> habitatChoices = choices.stream().filter(chosen -> {
            try {
                EntityType type = EntityType.valueOf(chosen);
                return isAllowed(type) && (requiresWater(type) ? !waterSpots.isEmpty() : !safeSpots.isEmpty());
            } catch (IllegalArgumentException ignored) { return false; }
        }).toList();
        if (habitatChoices.isEmpty()) return 0;
        int count = Math.min(calculateMobCount(minItems, maxItems, rarityScore),
                safeSpots.size() + waterSpots.size());
        Collections.shuffle(safeSpots);
        Collections.shuffle(waterSpots);
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            List<String> availableChoices = new ArrayList<>();
            for (String choice : habitatChoices) {
                EntityType candidate = EntityType.valueOf(choice);
                if (requiresWater(candidate) ? !waterSpots.isEmpty() : !safeSpots.isEmpty())
                    availableChoices.add(choice);
            }
            if (availableChoices.isEmpty()) break;
            String chosen = availableChoices.get(random.nextInt(availableChoices.size()));
            EntityType type = EntityType.valueOf(chosen);
            List<Location> habitat = requiresWater(type) ? waterSpots : safeSpots;
            Location spot = habitat.remove(habitat.size() - 1);
            try {
                if (world.getNearbyEntities(spot, 1.5, 1.5, 1.5).stream()
                        .anyMatch(entity -> entity.getType() == type)) continue;
                world.spawnEntity(spot, type);
                spawned++;
            } catch (RuntimeException ex) {
                plugin.getLogger().fine("Could not spawn " + type + " in " + structure.name() + ": " + ex.getMessage());
            }
        }
        return spawned;
    }

    private int rarityPoints(ItemStack item) {
        try {
            ItemMeta meta = item.getItemMeta();
            String rarity = meta != null && meta.hasRarity()
                    ? meta.getRarity().name() : item.getType().getItemRarity().name();
            return switch (rarity.toUpperCase(Locale.ROOT)) {
                case "UNCOMMON" -> 2;
                case "RARE" -> 4;
                case "EPIC" -> 7;
                default -> 1;
            };
        } catch (RuntimeException ignored) {
            return 1;
        }
    }


    private static final Set<Material> SPAWN_HAZARDS = Set.of(
            Material.FIRE, Material.SOUL_FIRE, Material.LAVA, Material.CACTUS,
            Material.MAGMA_BLOCK, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.SWEET_BERRY_BUSH, Material.POWDER_SNOW, Material.POINTED_DRIPSTONE,
            Material.WITHER_ROSE
    );

    static boolean hasSafeSpawnSpots(boolean hasLandSpots, boolean hasWaterSpots) {
        return hasLandSpots || hasWaterSpots;
    }

    static boolean isSafeLandSpawn(boolean floorSolid, boolean feetAir, Material floor, boolean headPassable, Material head) {
        return floorSolid && floor != null && !isHazard(floor)
                && feetAir && head != null && headPassable && !isHazard(head);
    }

    static boolean isSafeWaterSpawn(Material water, boolean abovePassable, Material above) {
        return water == Material.WATER && above != null
                && (above == Material.WATER || (abovePassable && !isHazard(above)));
    }

    private static boolean isHazard(Material material) {
        return material == null || material == Material.WATER || SPAWN_HAZARDS.contains(material);
    }

    static boolean requiresWater(EntityType type) {
        return type != null && Set.of("AXOLOTL", "COD", "DOLPHIN", "GLOW_SQUID", "PUFFERFISH",
                "SALMON", "SQUID", "TADPOLE", "TROPICAL_FISH").contains(type.name());
    }

    static int calculateMobCount(int minimum, int maximum, int rarityScore) {
        int min = Math.max(1, Math.min(100, minimum));
        int max = Math.max(min, Math.min(100, maximum));
        return Math.min(max, min + Math.max(0, rarityScore));
    }

    static boolean isAllowed(EntityType type) {
        return type != null && type.isAlive() && type.isSpawnable()
                && !EXCLUDED.contains(type.name()) && !type.name().endsWith("_PROJECTILE");
    }

    private EntityType parseMob(String raw) {
        EntityType type;
        try { type = EntityType.valueOf(raw.toUpperCase(Locale.ROOT)); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("Unknown mob type: " + raw); }
        if (!isAllowed(type)) throw new IllegalArgumentException("That entity is not selectable (bosses and non-mobs are excluded).");
        return type;
    }

    private String profileKey(String canonicalName) {
        var section = profiles.getConfigurationSection("structures");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (key.equalsIgnoreCase(canonicalName)) return key;
            }
        }
        return canonicalName;
    }

    private String canonicalStructureName(String name) {
        if (name == null || plugin.structures() == null) return null;
        StructureStore.Structure structure = plugin.structures().get(name);
        return structure == null ? null : structure.name();
    }

    private String requireStructure(String name) {
        String canonical = canonicalStructureName(name);
        if (canonical == null) throw new IllegalArgumentException("Unknown structure: " + name);
        return canonical;
    }

    private void save() throws IOException {
        File parent = profilesFile.getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        File temp = File.createTempFile("mob-profiles", ".tmp", parent);
        try {
            Files.writeString(temp.toPath(), profiles.saveToString(), StandardCharsets.UTF_8);
            try { Files.move(temp.toPath(), profilesFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(temp.toPath(), profilesFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temp.toPath()); }
    }
}
