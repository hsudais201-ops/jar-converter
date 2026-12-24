package com.vissmp.smartgen.generation;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.structure.StructureStore;
import com.vissmp.smartgen.structure.StructureTransform;
import org.bukkit.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.Mirror;
import org.bukkit.event.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.scheduler.BukkitTask;

public final class GenerationEngine implements Listener {
    private final VisSMP plugin;
    private final StructureStore store;
    private final Set<String> generated = new HashSet<>();
    private final Set<String> attempted = new HashSet<>();
    private final StructureSpacingIndex spacingIndex = new StructureSpacingIndex();
    private final StructureFootprintIndex footprintIndex = new StructureFootprintIndex();
    private final Map<String, Map<String, Object>> savedFootprints = new LinkedHashMap<>();
    private final Map<String,Integer> biomeGenerationCounts = new HashMap<>();
    private Map<String,Integer> persistedBiomeGenerationCounts = new HashMap<>();
    private boolean forceLedgerWrite;
    private final Map<String, Material> materialCache = new HashMap<>();
    // Oldest entry first; only the most recent configured number are excluded.
    private final List<RecentStructureUse> recentStructures = new ArrayList<>();
    private final Map<java.util.UUID, Deque<ManualPlacement>> manualPlacements = new HashMap<>();
    private final File ledger;
    private YamlConfiguration data;
    private BukkitTask pendingSave;

    public GenerationEngine(VisSMP plugin, StructureStore store) {
        this.plugin = plugin;
        this.store = store;
        ledger = new File(plugin.getDataFolder(), "generated.yml");
        loadLedgerState();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!plugin.getConfig().getBoolean("generation.enabled", true)) return;
        if (plugin.getConfig().getBoolean("generation.new-chunks-only", true) && !event.isNewChunk()) return;
        Chunk chunk = event.getChunk();
        World world = chunk.getWorld();
        List<String> worlds = plugin.getConfig().getStringList("generation.worlds");
        if (!worlds.isEmpty() && !worlds.contains(world.getName())) return;
        Bukkit.getScheduler().runTask(plugin, () -> tryGenerate(chunk));
    }

    public void tryGenerate(Chunk chunk) {
        if (!plugin.isEnabled() || !plugin.getConfig().getBoolean("generation.enabled", true)) return;
        World world = chunk.getWorld();
        if (!WorldAllowlist.isAllowed(plugin.getConfig().getStringList("generation.worlds"), world.getName())) return;
        String key = key(chunk.getWorld(), chunk.getX(), chunk.getZ());
        if (generated.contains(key) || !attempted.add(key)) return;
        scheduleSave();

        if (ThreadLocalRandom.current().nextDouble()
                >= plugin.getConfig().getDouble("generation.chance-per-chunk", 0.015)) return;

        List<StructureStore.Structure> candidates = new ArrayList<>();
        for (var structure : store.all()) {
            if (structure.rarity() <= 0) continue;
            if (!worldAllowedForStructure(structure.name(), world.getName())) continue;
            Double chanceOverride = store.chanceOverride(structure.name());
            double structureChance = chanceOverride == null ? 1.0 : chanceOverride;
            if (structureChance >= 1.0 || (structureChance > 0.0
                    && ThreadLocalRandom.current().nextDouble() < structureChance)) {
                candidates.add(structure);
            }
        }
        if (candidates.isEmpty()) return;

        int cooldown = Math.max(0, Math.min(100,
                plugin.getConfig().getInt("generation.structure-repeat-cooldown", 3)));
        List<StructureStore.Structure> eligible = StructureCooldown.filter(
                candidates, StructureStore.Structure::name, recentStructureNames(), cooldown);
        int maxCandidates = Math.max(1, Math.min(20,
                plugin.getConfig().getInt("generation.max-candidates-per-chunk", 5)));
        int attemptsPerStructure = Math.max(1, Math.min(16,
                plugin.getConfig().getInt("generation.placement-attempts-per-structure", 4)));
        List<StructureStore.Structure> order = WeightedCandidateOrder.select(
                eligible, StructureStore.Structure::rarity, maxCandidates, ThreadLocalRandom.current());

        Map<String, Integer> rejections = new LinkedHashMap<>();
        int testedPositions = 0;
        for (StructureStore.Structure structure : order) {
            Set<Long> rejectedCandidates = new HashSet<>();
            for (int attempt = 1; attempt <= attemptsPerStructure; attempt++) {
                testedPositions++;
                StructureRotation rotation = chooseRotation(structure.name());
                Mirror mirror = plugin.getConfig().getBoolean("generation.random-mirror", false)
                        ? (ThreadLocalRandom.current().nextBoolean() ? Mirror.LEFT_RIGHT : Mirror.FRONT_BACK)
                        : Mirror.NONE;
                int footprintWidth = StructureTransform.transformedWidth(
                        structure.width(), structure.depth(), rotation);
                int footprintDepth = StructureTransform.transformedDepth(
                        structure.width(), structure.depth(), rotation);
                int[] candidate = findBestTerrainCandidate(world, chunk, footprintWidth, footprintDepth, structure.height(), structure.name(), rejectedCandidates);
                if (candidate == null) { reject(rejections, "terrain-fit"); continue; }
                int x = candidate[0];
                int z = candidate[1];
                rejectedCandidates.add((((long) x) << 32) ^ (z & 0xffffffffL));
                Location at = null;
                String biomeName = null;

                try {
                    OptionalInt baseY = findPlacementBaseY(world, x, z, footprintWidth, footprintDepth, structure.height(), structure.name());
                    if (baseY.isEmpty()) { reject(rejections, "terrain-slope"); continue; }
                    at = new Location(world, x, baseY.getAsInt(), z);
                    if (!heightAllowedForStructure(structure.name(), at.getBlockY(), structure.height())) {
                        reject(rejections, "structure-height"); continue;
                    }
                    Location spawn = world.getSpawnLocation();
                    if (!withinSpawnDistance(at, spawn)) { reject(rejections, "spawn-distance"); continue; }
                    if (tooClose(at, structure.name())) { reject(rejections, "spacing"); continue; }
                    biomeName=world.getBiome(x,Math.max(world.getMinHeight(),at.getBlockY()-1),z).name();
                    if (!structure.biomes().isEmpty() && !structure.biomes().contains(biomeName)) {
                        reject(rejections, "biome"); continue;
                    }
                    if (BiomeQuotaRules.isReached(biomeGenerationCounts,structure.name(),biomeName,
                            store.biomeLimit(structure.name(),biomeName),store.biomeLimit(structure.name(),"*"))) {
                        reject(rejections, "biome-limit"); continue;
                    }
                    if (at.getBlockY() < world.getMinHeight()
                            || at.getBlockY() + structure.height() > world.getMaxHeight()) {
                        reject(rejections, "height"); continue;
                    }
                    if (!insideWorldBorder(at, footprintWidth, footprintDepth)) {
                        reject(rejections, "world-border"); continue;
                    }
                    if (overlapsExisting(at, footprintWidth, footprintDepth)) {
                        reject(rejections, "overlap"); continue;
                    }
                    if (!spaceOkay(at, structure, rotation, mirror)) {
                        reject(rejections, "blocked-or-liquid"); continue;
                    }
                } catch (RuntimeException ex) {
                    reject(rejections, "validation-error");
                    plugin.getLogger().warning("SmartGen validation failed for " + structure.name()
                            + " at " + world.getName() + " " + x + " " + (at == null ? "unknown" : at.getBlockY()) + " " + z
                            + ": " + ex.getMessage());
                    continue;
                }

                try {
                    store.paste(structure, at, rotation, mirror, false);
                    int mobsSpawned = plugin.mobSpawns().spawnSafely(
                            structure, at, footprintWidth, footprintDepth);
                    if (mobsSpawned > 0) plugin.getLogger().info("Spawned " + mobsSpawned
                            + " configured mob(s) inside generated structure " + structure.name() + ".");
                    generated.add(key);
                    spacingIndex.addLocation(world.getName(), x, z);
                    indexFootprint(key, world.getName(), x, z, footprintWidth, footprintDepth);
                    recordStructureUse(structure.name());
                    BiomeQuotaRules.record(biomeGenerationCounts,structure.name(),biomeName);
                    save();
                    plugin.getLogger().info("Generated " + structure.name() + " at "
                            + world.getName() + " " + x + " " + at.getBlockY() + " " + z
                            + " after " + attempt + " placement attempt(s) ("
                            + rotation + ", " + mirror + ")");
                    return;
                } catch (Exception ex) {
                    // A paste may have partially changed the world; never try another candidate
                    // in the same chunk after a placement exception.
                    plugin.getLogger().warning("SmartGen placement failed for " + structure.name()
                            + ": " + ex.getMessage());
                    return;
                }
            }
        }
        String diagnostic = "SmartGen found no safe placement in chunk "
                + world.getName() + " " + chunk.getX() + " " + chunk.getZ()
                + "; tested " + testedPositions + " position(s), rejection reasons: "
                + (rejections.isEmpty() ? "none" : rejections) + ".";
        if (plugin.getConfig().getBoolean("generation.debug-placement", false))
            plugin.getLogger().info(diagnostic);
        else
            plugin.getLogger().fine(diagnostic);

    }


    /**
     * Builds an administrator-facing report. This performs no world modifications.
     * Surface and collision measurements are informational; the authoritative validity
     * result comes from the same safety checks used by actual placement.
     */
    public PlacementReport inspectPlacement(StructureStore.Structure structure, Location at,
                                            StructureRotation rotation, Mirror mirror) {
        int width = StructureTransform.transformedWidth(structure.width(), structure.depth(), rotation);
        int depth = StructureTransform.transformedDepth(structure.width(), structure.depth(), rotation);
        if (at == null || at.getWorld() == null) {
            return new PlacementReport(false, width, structure.height(), depth, 0, 0, 0, 0,
                    List.of("World is unavailable."));
        }

        World world = at.getWorld();
        int minSurface = Integer.MAX_VALUE;
        int maxSurface = Integer.MIN_VALUE;
        try {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < depth; z++) {
                    int surface = world.getHighestBlockYAt(at.getBlockX() + x, at.getBlockZ() + z);
                    minSurface = Math.min(minSurface, surface);
                    maxSurface = Math.max(maxSurface, surface);
                }
            }
        } catch (RuntimeException ex) {
            minSurface = at.getBlockY();
            maxSurface = at.getBlockY();
        }

        int blocked = 0;
        int liquids = 0;
        boolean avoidWater = plugin.getConfig().getBoolean("generation.avoid-water", true);
        boolean avoidLava = plugin.getConfig().getBoolean("generation.avoid-lava", true);
        boolean avoidExisting = plugin.getConfig().getBoolean("generation.avoid-existing-blocks", true);
        List<String> replaceable = plugin.getConfig().getStringList("generation.replaceable-materials");
        for (var entry : structure.blocks()) {
            Material material;
            try {
                material = materialCache.computeIfAbsent(entry.data(),
                        value -> Bukkit.createBlockData(value).getMaterial());
            } catch (IllegalArgumentException ex) {
                blocked++;
                continue;
            }
            if (material.isAir()) continue;
            StructureTransform.Offset offset = StructureTransform.apply(
                    entry.x(), entry.z(), structure.width(), structure.depth(), rotation, mirror);
            int y = at.getBlockY() + entry.y();
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                blocked++;
                continue;
            }
            var target = world.getBlockAt(at.getBlockX() + offset.x(), y, at.getBlockZ() + offset.z());
            if ((avoidWater && target.isLiquid()) || (avoidLava && target.getType() == Material.LAVA))
                liquids++;
            if (avoidExisting && !target.isEmpty() && !target.isReplaceable()
                    && !replaceable.contains(target.getType().name()))
                blocked++;
        }

        String failure = testPlacement(structure, at, rotation, mirror);
        List<String> issues = failure == null ? List.of() : List.of(failure);
        return new PlacementReport(failure == null, width, structure.height(), depth,
                minSurface == Integer.MAX_VALUE ? at.getBlockY() : minSurface,
                maxSurface == Integer.MIN_VALUE ? at.getBlockY() : maxSurface,
                blocked, liquids, issues);
    }

    /**
     * Performs the same safety checks used by random generation without changing the world.
     * Returns null when the selected structure can be placed at the requested location.
     */
    public String testPlacement(StructureStore.Structure structure, Location at,
                                StructureRotation rotation, Mirror mirror) {
        if (at == null || at.getWorld() == null) return "World is unavailable.";
        World world = at.getWorld();
        if (!WorldAllowlist.isAllowed(plugin.getConfig().getStringList("generation.worlds"), world.getName()))
            return "World " + world.getName() + " is not in the global generation allowlist.";
        if (!worldAllowedForStructure(structure.name(), world.getName()))
            return "This structure is not allowed in world " + world.getName() + ".";
        if (!heightAllowedForStructure(structure.name(), at.getBlockY(), structure.height()))
            return "The target Y is outside this structure's configured height range.";
        String targetChunkKey = key(world, at.getBlockX() >> 4, at.getBlockZ() >> 4);
        if (generated.contains(targetChunkKey))
            return "This chunk already has a generated structure; choose another chunk.";
        int width = StructureTransform.transformedWidth(structure.width(), structure.depth(), rotation);
        int depth = StructureTransform.transformedDepth(structure.width(), structure.depth(), rotation);
        if (at.getBlockY() < world.getMinHeight()
                || at.getBlockY() + structure.height() > world.getMaxHeight())
            return "The structure would exceed the world's height limits.";
        if (!insideWorldBorder(at, width, depth))
            return "The structure would cross the world border or its safety padding.";
        if (overlapsExisting(at, width, depth))
            return "The structure footprint overlaps a previously placed structure.";
        OptionalInt expectedBaseY = findPlacementBaseY(world, at.getBlockX(), at.getBlockZ(),
                width, depth, structure.height(), structure.name());
        if (expectedBaseY.isEmpty())
            return "Terrain is too steep or there is not enough vertical room for this placement mode.";
        if (expectedBaseY.getAsInt() != at.getBlockY())
            return "The target Y does not match the configured " + placementMode(structure.name()).name().toLowerCase(Locale.ROOT)
                    + " placement height; use the automatically selected placement height.";
        if (!spaceOkay(at, structure, rotation, mirror))
            return "The target area is blocked, contains protected liquids, overlaps an existing entity, or is not replaceable.";
        if (!structure.biomes().isEmpty()
                && !structure.biomes().contains(world.getBiome(at.getBlockX(), Math.max(world.getMinHeight(), at.getBlockY() - 1),
                        at.getBlockZ()).name()))
            return "The current biome is not allowed for this structure.";
        if (tooClose(at, structure.name())) return "Another generated structure is inside the configured minimum spacing for this structure.";
        return null;
    }

    /**
     * Displays a temporary particle outline for a placement that has passed validation.
     * This is visual-only: it does not place blocks or spawn entities.
     */
    public void showPlacementPreview(StructureStore.Structure structure, Location at,
                                     StructureRotation rotation, Mirror mirror) {
        showPlacementPreview(structure, at, rotation, mirror, true);
    }

    /** Shows a green outline for valid placement or a red outline when validation fails. */
    public void showPlacementPreview(StructureStore.Structure structure, Location at,
                                     StructureRotation rotation, Mirror mirror, boolean valid) {
        if (at == null || at.getWorld() == null) return;
        int width = StructureTransform.transformedWidth(structure.width(), structure.depth(), rotation);
        int depth = StructureTransform.transformedDepth(structure.width(), structure.depth(), rotation);
        int height = structure.height();
        int perimeter = 2 * (width + depth);
        int step = Math.max(1, (int) Math.ceil(perimeter / 160.0));
        World world = at.getWorld();
        int baseY = at.getBlockY();
        for (int x = 0; x <= width; x += step) {
            particle(world, at.getBlockX() + x, baseY, at.getBlockZ(), valid);
            particle(world, at.getBlockX() + x, baseY, at.getBlockZ() + depth, valid);
            particle(world, at.getBlockX() + x, baseY + height, at.getBlockZ(), valid);
            particle(world, at.getBlockX() + x, baseY + height, at.getBlockZ() + depth, valid);
        }
        for (int z = 0; z <= depth; z += step) {
            particle(world, at.getBlockX(), baseY, at.getBlockZ() + z, valid);
            particle(world, at.getBlockX() + width, baseY, at.getBlockZ() + z, valid);
            particle(world, at.getBlockX(), baseY + height, at.getBlockZ() + z, valid);
            particle(world, at.getBlockX() + width, baseY + height, at.getBlockZ() + z, valid);
        }
        for (int[] corner : new int[][]{{0,0},{width,0},{0,depth},{width,depth}}) {
            for (int y = 1; y < height; y += Math.max(1, height / 12))
                particle(world, at.getBlockX() + corner[0], baseY + y, at.getBlockZ() + corner[1], valid);
        }
    }

    private void particle(World world, int x, int y, int z, boolean valid) {
        Particle.DustOptions dust = new Particle.DustOptions(valid ? Color.LIME : Color.RED, 1.0f);
        world.spawnParticle(Particle.DUST, x + 0.5, y + 0.15, z + 0.5, 1, 0, 0, 0, dust);
    }

    private StructureRotation chooseRotation(String structureName) {
        String setting = store.rotationOverride(structureName);
        if (setting == null) setting = plugin.getConfig().getString("generation.rotation", "RANDOM");
        if (setting == null || setting.equalsIgnoreCase("RANDOM")) {
            StructureRotation[] values = {
                    StructureRotation.NONE, StructureRotation.CLOCKWISE_90,
                    StructureRotation.CLOCKWISE_180, StructureRotation.COUNTERCLOCKWISE_90
            };
            return values[ThreadLocalRandom.current().nextInt(values.length)];
        }
        try {
            return StructureRotation.valueOf(setting.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Invalid generation.rotation '" + setting + "'; using NONE.");
            return StructureRotation.NONE;
        }
    }


    private boolean withinSpawnDistance(Location at, Location spawn) {
        double min = plugin.getConfig().getDouble("generation.min-distance-from-spawn", 500);
        double max = plugin.getConfig().getDouble("generation.max-distance-from-spawn", 10000);
        // Generation radius is horizontal: SKY/UNDERGROUND placement height must not
        // change how far a structure is considered from the world spawn.
        return SpawnDistanceCheck.contains(at.getX(), at.getZ(), spawn.getX(), spawn.getZ(), min, max);
    }

    private boolean overlapsExisting(Location at, int width, int depth) {
        if (!plugin.getConfig().getBoolean("generation.prevent-overlap", true)) return false;
        return footprintIndex.overlaps(at.getWorld().getName(), at.getBlockX(), at.getBlockZ(), width, depth);
    }

    private void indexFootprint(String chunkKey, String world, int x, int z, int width, int depth) {
        footprintIndex.add(world, x, z, width, depth);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("chunk", chunkKey);
        row.put("world", world);
        row.put("x", x);
        row.put("z", z);
        row.put("width", width);
        row.put("depth", depth);
        savedFootprints.put(chunkKey, row);
    }

    private void loadFootprints() {
        Set<String> indexedChunks = new HashSet<>();
        for (Map<?, ?> row : data.getMapList("footprints")) {
            try {
                String chunk = String.valueOf(row.get("chunk"));
                String world = String.valueOf(row.get("world"));
                int x = ((Number) row.get("x")).intValue();
                int z = ((Number) row.get("z")).intValue();
                int width = ((Number) row.get("width")).intValue();
                int depth = ((Number) row.get("depth")).intValue();
                if (chunk.isBlank() || world.isBlank() || width < 1 || depth < 1) continue;
                if (indexedChunks.add(chunk)) {
                    indexFootprint(chunk, world, x, z, width, depth);
                    spacingIndex.addLocation(world, x, z);
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Ignoring malformed structure footprint in generated.yml.");
            }
        }
        // Older ledger versions only stored chunk coordinates; conservatively reserve
        // those 16x16 chunk areas so legacy structures are not immediately overlapped.
        for (String chunk : generated) {
            if (indexedChunks.contains(chunk)) continue;
            String[] parts = chunk.split(":");
            if (parts.length != 4) continue;
            try {
                int chunkX = Integer.parseInt(parts[1]), chunkZ = Integer.parseInt(parts[2]);
                indexFootprint(chunk, parts[0], chunkX * 16, chunkZ * 16, 16, 16);
                spacingIndex.addChunk(parts[0], chunkX, chunkZ);
            } catch (NumberFormatException ignored) {
                // Ignore malformed legacy chunk keys.
            }
        }
    }

    private boolean tooClose(Location at, String structureName) {
        Double override = store.spacingOverride(structureName);
        double min = override == null ? plugin.getConfig().getDouble("generation.min-spacing", 300) : override;
        return spacingIndex.isTooClose(at.getWorld().getName(), at.getX(), at.getZ(), min);
    }

    private boolean insideWorldBorder(Location at, int width, int depth) {
        if (!plugin.getConfig().getBoolean("generation.respect-world-border", true)) return true;
        WorldBorder border = at.getWorld().getWorldBorder();
        double padding = plugin.getConfig().getDouble("generation.world-border-padding", 16.0);
        return WorldBorderCheck.contains(border.getCenter().getX(), border.getCenter().getZ(),
                border.getSize(), padding, at.getBlockX(), at.getBlockZ(), width, depth);
    }

    /**
     * Samples several X/Z origins in the newly generated chunk and chooses the footprint
     * with the smoothest transition to its surroundings. This avoids taking the first
     * merely-valid random point when a more natural clearing or plateau is nearby.
     */
    private int[] findBestTerrainCandidate(World world, Chunk chunk, int width, int depth,
                                          int structureHeight, String structureName, Set<Long> excluded) {
        long area = (long) width * depth;
        long sampleBudget = Math.max(4096L, plugin.getConfig().getLong("generation.max-terrain-sample-blocks", 200000L));
        int affordable = (int) Math.max(1L, Math.min(64L, sampleBudget / Math.max(1L, area)));
        int samples = Math.max(1, Math.min(affordable,
                plugin.getConfig().getInt("generation.terrain-search-samples", 20)));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int[] best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (int sample = 0; sample < samples; sample++) {
            int x = (chunk.getX() << 4) + random.nextInt(16);
            int z = (chunk.getZ() << 4) + random.nextInt(16);
            long coordinate = (((long) x) << 32) ^ (z & 0xffffffffL);
            if (excluded.contains(coordinate)) continue;
            try {
                int[] heights = new int[Math.multiplyExact(width, depth)];
                int wet = 0;
                for (int dx = 0; dx < width; dx++) {
                    for (int dz = 0; dz < depth; dz++) {
                        int surface = world.getHighestBlockYAt(x + dx, z + dz);
                        heights[dx * depth + dz] = surface;
                        Material top = world.getBlockAt(x + dx, surface, z + dz).getType();
                        if (top == Material.WATER || top == Material.LAVA) wet++;
                    }
                }
                int maxDelta = Math.max(0, plugin.getConfig().getInt("generation.max-terrain-delta", 4));
                OptionalInt validBase = PlacementModeCalculator.baseY(heights, structureHeight, maxDelta,
                        placementMode(structureName),
                        Math.max(0, plugin.getConfig().getInt("generation.sky-clearance", 12)),
                        Math.max(1, plugin.getConfig().getInt("generation.underground-cover", 3)));
                if (validBase.isEmpty()) continue;

                int[] surroundings = new int[2 * width + 2 * depth + 4];
                int index = 0;
                for (int dx = -1; dx <= width; dx++) {
                    surroundings[index++] = world.getHighestBlockYAt(x + dx, z - 1);
                    surroundings[index++] = world.getHighestBlockYAt(x + dx, z + depth);
                }
                for (int dz = 0; dz < depth; dz++) {
                    surroundings[index++] = world.getHighestBlockYAt(x - 1, z + dz);
                    surroundings[index++] = world.getHighestBlockYAt(x + width, z + dz);
                }
                int[] perimeter = Arrays.copyOf(surroundings, index);
                double score = TerrainFitScorer.score(heights, width, depth, perimeter, wet);
                if (score < bestScore) {
                    bestScore = score;
                    best = new int[]{x, z};
                }
            } catch (RuntimeException ex) {
                // A single unavailable or out-of-range sample must not abort the chunk pass.
            }
        }
        return best;
    }


    /**
     * Searches a bounded area around a player's position for the nearest fully safe
     * placement. Manual placement commands use this so one poor coordinate does not
     * immediately reject an otherwise placeable structure. This search is read-only.
     */
    public Optional<Location> findNearestSafePlacement(StructureStore.Structure structure,
                                                        Location origin,
                                                        StructureRotation rotation,
                                                        Mirror mirror) {
        if (structure == null || origin == null || origin.getWorld() == null
                || rotation == null || mirror == null) return Optional.empty();
        int radius = Math.max(0, Math.min(64,
                plugin.getConfig().getInt("generation.manual-search-radius", 16)));
        int step = Math.max(1, Math.min(8,
                plugin.getConfig().getInt("generation.manual-search-step", 2)));
        int maxCandidates = Math.max(1, Math.min(512,
                plugin.getConfig().getInt("generation.manual-search-max-candidates", 64)));
        int width = StructureTransform.transformedWidth(structure.width(), structure.depth(), rotation);
        int depth = StructureTransform.transformedDepth(structure.width(), structure.depth(), rotation);
        long footprintColumns = Math.max(1L, (long) width * depth);
        long sampleBudget = Math.max(1L, Math.min(50_000_000L,
                plugin.getConfig().getLong("generation.manual-search-max-sample-blocks", 1_000_000L)));
        int budgetedCandidates = (int) Math.max(1L, Math.min(512L, sampleBudget / footprintColumns));
        maxCandidates = Math.min(maxCandidates, budgetedCandidates);
        int originX = origin.getBlockX();
        int originZ = origin.getBlockZ();

        for (ManualPlacementSearch.Offset offset : ManualPlacementSearch.offsets(radius, step, maxCandidates)) {
            int x = originX + offset.x();
            int z = originZ + offset.z();
            OptionalInt baseY = findPlacementBaseY(origin.getWorld(), x, z,
                    width, depth, structure.height(), structure.name());
            if (baseY.isEmpty()) continue;
            Location candidate = new Location(origin.getWorld(), x, baseY.getAsInt(), z);
            if (testPlacement(structure, candidate, rotation, mirror) == null)
                return Optional.of(candidate);
        }
        return Optional.empty();
    }

    /** Returns a mode-aware base Y after sampling every column in the full rotated footprint. */
    public OptionalInt findPlacementBaseY(World world, int startX, int startZ, int width, int depth,
                                          int structureHeight) {
        return findPlacementBaseY(world, startX, startZ, width, depth, structureHeight, null);
    }

    public OptionalInt findPlacementBaseY(World world, int startX, int startZ, int width, int depth,
                                          int structureHeight, String structureName) {
        if (world == null || width < 1 || depth < 1 || structureHeight < 1) return OptionalInt.empty();
        int maxDelta = Math.max(0, plugin.getConfig().getInt("generation.max-terrain-delta", 4));
        int[] surfaceHeights = new int[Math.multiplyExact(width, depth)];
        int index = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                surfaceHeights[index++] = world.getHighestBlockYAt(startX + x, startZ + z);
            }
        }
        return PlacementModeCalculator.baseY(surfaceHeights, structureHeight, maxDelta, placementMode(structureName),
                Math.max(0, plugin.getConfig().getInt("generation.sky-clearance", 12)),
                Math.max(1, plugin.getConfig().getInt("generation.underground-cover", 3)));
    }

    /** Compatibility helper for callers that only need a surface base. */
    public OptionalInt findTerrainBaseY(World world, int startX, int startZ, int width, int depth) {
        return findPlacementBaseY(world, startX, startZ, width, depth, 1);
    }

    private boolean worldAllowedForStructure(String structureName, String worldName) {
        Set<String> allowed = structureName == null ? null : store.worldsOverride(structureName);
        return allowed == null || allowed.isEmpty()
                || allowed.stream().anyMatch(name -> name.equalsIgnoreCase(worldName));
    }

    private boolean heightAllowedForStructure(String structureName, int baseY, int structureHeight) {
        var range = structureName == null ? null : store.heightOverride(structureName);
        return range == null || range.contains(baseY, structureHeight);
    }

    private PlacementModeCalculator.Mode placementMode(String structureName) {
        String configured = structureName == null ? null : store.placementMode(structureName);
        if (configured == null) configured = plugin.getConfig().getString("generation.placement-mode", "LAND");
        try {
            return PlacementModeCalculator.Mode.valueOf(
                    configured == null ? "LAND" : configured.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Invalid generation.placement-mode '" + configured + "'; using LAND.");
            return PlacementModeCalculator.Mode.LAND;
        }
    }

    private void reject(Map<String, Integer> rejections, String reason) {
        rejections.merge(reason, 1, Integer::sum);
    }

    private boolean spaceOkay(Location at, StructureStore.Structure structure,
                              StructureRotation rotation, Mirror mirror) {
        World world = at.getWorld();
        int footprintWidth = StructureTransform.transformedWidth(structure.width(), structure.depth(), rotation);
        int footprintDepth = StructureTransform.transformedDepth(structure.width(), structure.depth(), rotation);
        BoundingBox footprint = new BoundingBox(at.getBlockX(), at.getBlockY(), at.getBlockZ(),
                at.getBlockX() + (double) footprintWidth, at.getBlockY() + (double) structure.height(),
                at.getBlockZ() + (double) footprintDepth);
        Location center = at.clone().add(footprintWidth / 2.0, structure.height() / 2.0, footprintDepth / 2.0);
        // Do not place a structure through a player, mob, item frame, or dropped item.
        for (org.bukkit.entity.Entity entity : world.getNearbyEntities(center,
                footprintWidth / 2.0 + 2.0, structure.height() / 2.0 + 2.0, footprintDepth / 2.0 + 2.0)) {
            if (entity.getBoundingBox().overlaps(footprint)) return false;
        }
        if (placementMode(structure.name()) == PlacementModeCalculator.Mode.UNDERGROUND) {
            int cover = Math.max(1, plugin.getConfig().getInt("generation.underground-cover", 3));
            int roofStart = at.getBlockY() + structure.height();
            if (roofStart < world.getMinHeight() || roofStart + cover > world.getMaxHeight()) return false;
            // Do not place underground structures into caves or ravines: every column must
            // have the configured number of solid, non-liquid roof blocks above the build.
            for (int x = 0; x < StructureTransform.transformedWidth(
                    structure.width(), structure.depth(), rotation); x++) {
                for (int z = 0; z < StructureTransform.transformedDepth(
                        structure.width(), structure.depth(), rotation); z++) {
                    for (int offsetY = 0; offsetY < cover; offsetY++) {
                        Material roof = world.getBlockAt(at.getBlockX() + x, roofStart + offsetY,
                                at.getBlockZ() + z).getType();
                        if (!roof.isSolid() || roof == Material.WATER || roof == Material.LAVA) return false;
                    }
                }
            }
        }
        for (var entry : structure.blocks()) {
            Material material;
            try {
                material = materialCache.computeIfAbsent(entry.data(), data -> Bukkit.createBlockData(data).getMaterial());
            } catch (IllegalArgumentException ex) {
                return false;
            }
            if (material.isAir()) continue;
            StructureTransform.Offset offset = StructureTransform.apply(
                    entry.x(), entry.z(), structure.width(), structure.depth(), rotation, mirror);
            int y = at.getBlockY() + entry.y();
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) return false;
            var target = world.getBlockAt(at.getBlockX() + offset.x(), y, at.getBlockZ() + offset.z());
            if (plugin.getConfig().getBoolean("generation.avoid-water", true) && target.isLiquid()) return false;
            if (plugin.getConfig().getBoolean("generation.avoid-lava", true)
                    && target.getType() == Material.LAVA) return false;
            if (plugin.getConfig().getBoolean("generation.avoid-existing-blocks", true)
                    && !target.isEmpty() && !target.isReplaceable()
                    && !plugin.getConfig().getStringList("generation.replaceable-materials").contains(target.getType().name())) return false;
        }
        return true;
    }

    private String key(World world, int chunkX, int chunkZ) {
        return world.getName() + ":" + chunkX + ":" + chunkZ + ":0";
    }

    private void scheduleSave() {
        if (pendingSave != null && !pendingSave.isCancelled()) return;
        pendingSave = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            pendingSave = null;
            save();
        }, 100L);
    }

    private void save() {
        if (pendingSave != null) {
            pendingSave.cancel();
            pendingSave = null;
        }
        // Biome quotas are gameplay limits and must persist even when the optional
        // generated-location/spacing ledger is disabled. Avoid disk writes on every
        // chunk attempt when only quota counts are configured to persist.
        boolean saveLocations = plugin.getConfig().getBoolean("storage.save-generated-locations", true);
        if (!saveLocations && biomeGenerationCounts.equals(persistedBiomeGenerationCounts)
                && !forceLedgerWrite) return;
        if (saveLocations) {
            data.set("locations", new ArrayList<>(generated));
            data.set("attempted", new ArrayList<>(attempted));
            data.set("recent-structures", recentStructures.stream().map(RecentStructureUse::name).toList());
            data.set("footprints", new ArrayList<>(savedFootprints.values()));
        } else {
            // Do not leave an old location ledger on disk to be resurrected if
            // persistence is enabled again after a restart.
            data.set("locations", List.of());
            data.set("attempted", List.of());
            data.set("recent-structures", List.of());
            data.set("footprints", List.of());
        }
        data.set("biome-counts", new LinkedHashMap<>(biomeGenerationCounts));
        try {
            Files.createDirectories(ledger.getParentFile().toPath());
            File temporary = File.createTempFile("generated-", ".yml.tmp", ledger.getParentFile());
            try {
                Files.writeString(temporary.toPath(), data.saveToString(), StandardCharsets.UTF_8);
                try {
                    Files.move(temporary.toPath(), ledger.toPath(),
                            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                    Files.move(temporary.toPath(), ledger.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                persistedBiomeGenerationCounts = new HashMap<>(biomeGenerationCounts);
                forceLedgerWrite = false;
            } finally {
                Files.deleteIfExists(temporary.toPath());
            }
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save generation ledger: " + ex.getMessage());
            if (plugin.isEnabled()) scheduleSave();
        }
    }

    public void flush() { save(); }

    public void reloadLedger() {
        // Flush pending checked-chunk state before reloading the on-disk ledger.
        save();
        // Keep the existing RecentStructureUse objects: manual undo records retain
        // references to these exact instances and must still be able to remove them.
        List<RecentStructureUse> recentBeforeReload = new ArrayList<>(recentStructures);
        generated.clear();
        attempted.clear();
        spacingIndex.clear();
        footprintIndex.clear();
        savedFootprints.clear();
        recentStructures.clear();
        biomeGenerationCounts.clear();
        // Preserve in-memory manual undo associations across /reload, which keeps
        // the matching PlacementUndoManager snapshots alive in this process.
        loadLedgerState();
        recentStructures.clear();
        recentStructures.addAll(recentBeforeReload);
    }

    private void loadLedgerState() {
        data = YamlConfiguration.loadConfiguration(ledger);
        // Always restore biome quota counts; they are independent of the optional
        // location/spacing ledger setting.
        var counts=data.getConfigurationSection("biome-counts");
        if(counts!=null)for(String countKey:counts.getKeys(false)){
            int count=counts.getInt(countKey,-1);
            if(count>=0)biomeGenerationCounts.put(countKey,count);
        }
        persistedBiomeGenerationCounts = new HashMap<>(biomeGenerationCounts);
        if (!plugin.getConfig().getBoolean("storage.save-generated-locations", true)) {
            forceLedgerWrite = !data.getStringList("locations").isEmpty()
                    || !data.getStringList("attempted").isEmpty()
                    || !data.getStringList("recent-structures").isEmpty()
                    || !data.getMapList("footprints").isEmpty();
            if (forceLedgerWrite) save();
            plugin.getLogger().info("Generated-location persistence is disabled; starting with an empty in-memory location ledger.");
            return;
        }
        generated.addAll(data.getStringList("locations"));
        attempted.addAll(data.getStringList("attempted"));
        attempted.addAll(generated);
        loadFootprints();
        for (String name : data.getStringList("recent-structures")) recentStructures.add(new RecentStructureUse(name));
    }

    public void retryCurrentChunk(Chunk chunk) {
        String chunkKey = key(chunk.getWorld(), chunk.getX(), chunk.getZ());
        if (generated.contains(chunkKey)) throw new IllegalStateException("This chunk already contains a generated structure.");
        attempted.remove(chunkKey);
        tryGenerate(chunk);
    }

    /**
     * Records a successful administrator-triggered spawn in the same ledger used by
     * random generation, so later placements respect duplicate-chunk and spacing rules.
     * Call only after StructureStore.paste has completed successfully.
     */
    public void recordManualPlacement(java.util.UUID playerId, Location at, String structureName, int width, int depth) {
        if (playerId == null) throw new IllegalArgumentException("A player id is required.");
        if (at == null || at.getWorld() == null) throw new IllegalArgumentException("A valid world location is required.");
        if (structureName == null || structureName.isBlank()) throw new IllegalArgumentException("A structure name is required.");
        String chunkKey = key(at.getWorld(), at.getBlockX() >> 4, at.getBlockZ() >> 4);
        if (generated.contains(chunkKey)) throw new IllegalStateException("This chunk already contains a generated structure.");
        generated.add(chunkKey);
        attempted.add(chunkKey);
        spacingIndex.addLocation(at.getWorld().getName(), at.getX(), at.getZ());
        indexFootprint(chunkKey, at.getWorld().getName(), at.getBlockX(), at.getBlockZ(), width, depth);
        RecentStructureUse recentUse = recordStructureUse(structureName);
        Deque<ManualPlacement> history = manualPlacements.computeIfAbsent(playerId, ignored -> new ArrayDeque<>());
        history.addFirst(new ManualPlacement(chunkKey, structureName, recentUse));
        // Match PlacementUndoManager's five-entry history and avoid unbounded per-player growth.
        while (history.size() > 5) history.removeLast();
        save();
    }

    /** Removes the most recent manual placement ledger entry for this player. */
    public boolean undoLastManualPlacement(java.util.UUID playerId) {
        Deque<ManualPlacement> stack = manualPlacements.get(playerId);
        if (stack == null || stack.isEmpty()) return false;
        ManualPlacement placement = stack.removeFirst();
        if (stack.isEmpty()) manualPlacements.remove(playerId);
        generated.remove(placement.chunkKey());
        attempted.remove(placement.chunkKey());
        savedFootprints.remove(placement.chunkKey());
        spacingIndex.clear();
        footprintIndex.clear();
        for (Map<String, Object> row : savedFootprints.values()) {
            String world = String.valueOf(row.get("world"));
            int x = ((Number) row.get("x")).intValue();
            int z = ((Number) row.get("z")).intValue();
            int width = ((Number) row.get("width")).intValue();
            int depth = ((Number) row.get("depth")).intValue();
            spacingIndex.addLocation(world, x, z);
            footprintIndex.add(world, x, z, width, depth);
        }
        // Remove only the cooldown event created by this exact manual placement.
        for (int i = 0; i < recentStructures.size(); i++) {
            if (recentStructures.get(i) == placement.recentUse()) {
                recentStructures.remove(i);
                break;
            }
        }
        save();
        return true;
    }

    private record ManualPlacement(String chunkKey, String structureName, RecentStructureUse recentUse) {}

    private record RecentStructureUse(String name) {}

    private RecentStructureUse recordStructureUse(String structureName) {
        RecentStructureUse use = new RecentStructureUse(structureName);
        recentStructures.add(use);
        // Bound ledger growth while preserving enough history for repeat protection.
        if (recentStructures.size() > 100) recentStructures.subList(0, recentStructures.size() - 100).clear();
        return use;
    }

    private List<String> recentStructureNames() {
        return recentStructures.stream().map(RecentStructureUse::name).toList();
    }

    public int biomeGenerationCount(String structure,String biome){return biomeGenerationCounts.getOrDefault(BiomeQuotaRules.countKey(structure,biome),0);}
    public void clearBiomeGenerationCounts(String structure){BiomeQuotaRules.clearStructure(biomeGenerationCounts,structure);save();}
    public int generatedCount() { return generated.size(); }
    public int attemptedCount() { return attempted.size(); }
}
