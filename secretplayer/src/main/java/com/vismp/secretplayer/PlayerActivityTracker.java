package com.vismp.secretplayer;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lightweight, in-memory activity observations used only to tailor Autopilot scenes. */
public final class PlayerActivityTracker implements Listener {
    private record Observation(PlayerActivityPolicy.Activity activity, long observedAtMillis) {}

    private final SecretPlayerPlugin plugin;
    private final Map<UUID, Observation> observations = new HashMap<>();
    private final Map<UUID, Long> lastMovementSample = new HashMap<>();

    public PlayerActivityTracker(SecretPlayerPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) return;
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()
                && event.getFrom().getWorld().equals(event.getTo().getWorld())) return;
        UUID id = event.getPlayer().getUniqueId();
        long now = System.currentTimeMillis();
        long sampleMillis = boundedConfig("autopilot.movement-sample-seconds", 5, 1, 60) * 1_000L;
        long previous = lastMovementSample.getOrDefault(id, 0L);
        if (now - previous >= sampleMillis) {
            lastMovementSample.put(id, now);
            record(event.getPlayer(), PlayerActivityPolicy.Activity.EXPLORING, now);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        record(event.getPlayer(), PlayerActivityPolicy.Activity.MINING, System.currentTimeMillis());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        record(event.getPlayer(), PlayerActivityPolicy.Activity.BUILDING, System.currentTimeMillis());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBedEnter(PlayerBedEnterEvent event) {
        record(event.getPlayer(), PlayerActivityPolicy.Activity.RESTING, System.currentTimeMillis());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer());
    }

    public PlayerActivityPolicy.Activity activityOf(Player player, long nowMillis) {
        if (player == null) return PlayerActivityPolicy.Activity.IDLE;
        Observation observation = observations.get(player.getUniqueId());
        if (observation == null) return PlayerActivityPolicy.Activity.IDLE;
        long memoryMillis = boundedConfig("autopilot.activity-memory-seconds", 180, 15, 3_600) * 1_000L;
        if (nowMillis - observation.observedAtMillis() > memoryMillis) {
            observations.remove(player.getUniqueId());
            return PlayerActivityPolicy.Activity.IDLE;
        }
        return observation.activity();
    }

    public void forget(Player player) {
        if (player == null) return;
        observations.remove(player.getUniqueId());
        lastMovementSample.remove(player.getUniqueId());
    }

    private void record(Player player, PlayerActivityPolicy.Activity activity, long nowMillis) {
        observations.put(player.getUniqueId(), new Observation(activity, nowMillis));
    }

    private int boundedConfig(String path, int fallback, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, plugin.getConfig().getInt(path, fallback)));
    }
}
