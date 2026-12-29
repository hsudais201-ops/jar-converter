package com.vismp.secretplayer;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Opt-in, conservative scheduler for one random built-in scene at a time. */
public final class HorrorEventService {
    private static final long EMPTY_RETRY_MILLIS = 30_000L;
    private final SecretPlayerPlugin plugin;
    private final Map<UUID, Long> nextAllowedAt = new HashMap<>();
    private final Map<UUID, List<String>> recentScenes = new HashMap<>();
    private final Map<UUID, Integer> familiarity = new HashMap<>();
    private final Map<UUID, Long> lastEncounterAt = new HashMap<>();
    private BukkitTask task;
    private long nextEventAtMillis;

    public HorrorEventService(SecretPlayerPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (task != null) return;
        nextEventAtMillis = System.currentTimeMillis() + nextDelayMillis();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        plugin.getLogger().info("Autopilot horror-event scheduler started.");
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        nextAllowedAt.clear();
        recentScenes.clear();
        familiarity.clear();
        lastEncounterAt.clear();
    }

    public void forget(Player player) {
        if (player != null) {
            nextAllowedAt.remove(player.getUniqueId());
            recentScenes.remove(player.getUniqueId());
            familiarity.remove(player.getUniqueId());
            lastEncounterAt.remove(player.getUniqueId());
        }
    }

    private void tick() {
        if (!plugin.isEnabled() || !plugin.isAutopilotEnabled()) {
            stop();
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextEventAtMillis) return;

        List<String> phantoms = new ArrayList<>(plugin.registry().names());
        List<? extends Player> candidates = Bukkit.getOnlinePlayers().stream()
                .filter(player -> player.isOnline() && !player.isDead())
                .filter(player -> player.getGameMode() != GameMode.SPECTATOR)
                .filter(player -> AutopilotEligibilityPolicy.isEligible(
                        player.getWorld().getName(),
                        plugin.getConfig().getStringList("autopilot.disabled-worlds"),
                        plugin.getConfig().getBoolean("autopilot.respect-opt-out-permission", true)
                                && player.hasPermission("secretplayer.autopilot-opt-out")))
                .filter(player -> HorrorEventPolicy.cooldownReady(
                        nextAllowedAt.getOrDefault(player.getUniqueId(), 0L), now))
                .toList();

        if (phantoms.isEmpty() || candidates.isEmpty()) {
            nextEventAtMillis = now + EMPTY_RETRY_MILLIS;
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int isolationRadius = boundedConfig("autopilot.isolation-radius-blocks", 24, 4, 128);
        int groupedThreshold = boundedConfig("autopilot.grouped-player-threshold", 1, 1, 10);
        boolean preferAlone = plugin.getConfig().getBoolean("autopilot.prefer-isolated-targets", true);
        List<? extends Player> isolatedCandidates = candidates.stream()
                .filter(player -> nearbyPlayerCount(player, isolationRadius) < groupedThreshold)
                .toList();
        List<? extends Player> selectionPool = preferAlone && !isolatedCandidates.isEmpty()
                ? isolatedCandidates : candidates;
        Player target = selectionPool.get(random.nextInt(selectionPool.size()));
        int nearbyPlayers = nearbyPlayerCount(target, isolationRadius);
        PlayerIsolationPolicy.Context isolation = PlayerIsolationPolicy.classify(nearbyPlayers, groupedThreshold);
        Collections.shuffle(phantoms, random);
        int phantomCount = Math.min(plugin.autopilotMax(), phantoms.size());
        PlayerActivityPolicy.Activity activity = plugin.activityTracker().activityOf(target, now);
        PlayerEnvironmentPolicy.Environment environment = environmentOf(target);
        List<String> recent = recentScenes.getOrDefault(target.getUniqueId(), List.of());
        String sceneId;
        if (plugin.getConfig().getBoolean("autopilot.world-conditions-aware", true)) {
            WorldConditionsPolicy.Weather weather = WorldConditionsPolicy.classifyWeather(
                    target.getWorld().hasStorm(), target.getWorld().isThundering());
            WorldConditionsPolicy.TimeOfDay timeOfDay = WorldConditionsPolicy.classifyTime(
                    target.getWorld().getTime());
            sceneId = WorldConditionsPolicy.chooseSceneId(weather, timeOfDay, environment,
                    isolation, activity, recent, random);
        } else {
            sceneId = PlayerEnvironmentPolicy.chooseSceneId(environment, isolation, activity, recent, random);
        }
        long previousEncounter = lastEncounterAt.getOrDefault(target.getUniqueId(), 0L);
        int currentFamiliarity = EncounterIntelligencePolicy.decayedLevel(
                familiarity.getOrDefault(target.getUniqueId(), 0), previousEncounter, now,
                boundedConfig("autopilot.familiarity-decay-minutes", 10, 1, 120) * 60_000L);
        boolean watched = plugin.actors().isTargetWatchingNearby(target,
                boundedConfig("autopilot.gaze-awareness-radius-blocks", 12, 3, 48));
        String intelligentOverride = EncounterIntelligencePolicy.sceneOverride(
                watched, currentFamiliarity, recent, random);
        if (intelligentOverride != null) sceneId = intelligentOverride;
        PhantomScene scene = PhantomScene.builtIns().get(sceneId);
        int customChance = boundedConfig("autopilot.custom-scene-chance-percent", 15, 0, 50);
        if (!plugin.scenes().isEmpty() && !plugin.customScenes().isEmpty()
                && random.nextInt(100) < customChance) {
            scene = SceneWeightPolicy.choose(plugin.customScenes(), plugin.customSceneWeights(), recent, random);
            if (scene != null) sceneId = scene.id();
        }
        int started = 0;
        for (int i = 0; i < phantomCount; i++) {
            if (plugin.actors().playScene(phantoms.get(i), target, scene)) started++;
        }
        if (started > 0) {
            rememberScene(target, sceneId);
            int nextLevel = EncounterIntelligencePolicy.nextLevel(currentFamiliarity);
            familiarity.put(target.getUniqueId(), nextLevel);
            lastEncounterAt.put(target.getUniqueId(), now);
            int cooldownSeconds = boundedConfig("autopilot.player-cooldown-seconds", 900, 30, 86_400);
            double cooldownMultiplier = EncounterIntelligencePolicy.cooldownMultiplier(nextLevel);
            nextAllowedAt.put(target.getUniqueId(), now + (long) (cooldownSeconds * cooldownMultiplier) * 1_000L);
            plugin.getLogger().fine("Autopilot matched " + activity.name().toLowerCase(java.util.Locale.ROOT)
                    + " activity and " + isolation.name().toLowerCase(java.util.Locale.ROOT)
                    + " context (" + nearbyPlayers + " nearby player(s)), "
                    + environment.name().toLowerCase(java.util.Locale.ROOT)
                    + " environment with scene '" + scene.id()
                    + "' for " + target.getName() + " using " + started + " phantom(s).");
        }
        nextEventAtMillis = now + nextDelayMillis();
    }

    private PlayerEnvironmentPolicy.Environment environmentOf(Player target) {
        Location location = target.getLocation();
        int blockX = location.getBlockX();
        int blockZ = location.getBlockZ();
        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;
        if (!target.getWorld().isChunkLoaded(chunkX, chunkZ)) {
            return PlayerEnvironmentPolicy.Environment.UNKNOWN;
        }

        int surfaceY = target.getWorld().getHighestBlockYAt(
                blockX, blockZ, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        int surfaceGap = surfaceY - location.getBlockY();
        int undergroundDepth = boundedConfig("autopilot.underground-depth-blocks", 8, 4, 32);
        return PlayerEnvironmentPolicy.classify(true, surfaceGap, undergroundDepth);
    }

    private int nearbyPlayerCount(Player target, int radius) {
        double radiusSquared = (double) radius * radius;
        return (int) Bukkit.getOnlinePlayers().stream()
                .filter(other -> !other.getUniqueId().equals(target.getUniqueId()))
                .filter(other -> other.getWorld().equals(target.getWorld()))
                .filter(other -> other.getLocation().distanceSquared(target.getLocation()) <= radiusSquared)
                .count();
    }

    private void rememberScene(Player target, String sceneId) {
        int historyLimit = boundedConfig("autopilot.recent-scene-history", 2, 0, 4);
        if (historyLimit == 0) return;
        List<String> history = recentScenes.computeIfAbsent(target.getUniqueId(), ignored -> new ArrayList<>());
        history.remove(sceneId);
        history.add(0, sceneId);
        while (history.size() > historyLimit) history.remove(history.size() - 1);
    }

    private long nextDelayMillis() {
        int minimum = boundedConfig("autopilot.min-interval-seconds", 600, 30, 86_400);
        int maximum = boundedConfig("autopilot.max-interval-seconds", 1_200, minimum, 86_400);
        return HorrorEventPolicy.nextDelaySeconds(minimum, maximum, ThreadLocalRandom.current()) * 1_000L;
    }

    private int boundedConfig(String path, int fallback, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, plugin.getConfig().getInt(path, fallback)));
    }
}
