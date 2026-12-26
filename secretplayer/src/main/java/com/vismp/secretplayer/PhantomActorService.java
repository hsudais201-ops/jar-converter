package com.vismp.secretplayer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Stage 2's safe, visible world proxy for a phantom identity.
 * It is an ArmorStand proxy, not a real player or a pathfinding NPC.
 */
public final class PhantomActorService {
    private final JavaPlugin plugin;
    private final Map<String, ArmorStand> actors = new HashMap<>();
    private final Map<String, BukkitTask> tasks = new HashMap<>();

    public PhantomActorService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean follow(String phantom, Player target, boolean stalking) {
        stopTask(phantom);
        ArmorStand actor = ensureActor(phantom, target.getLocation().clone().add(stalking ? -2 : 2, 0, stalking ? -2 : 0));
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!target.isOnline() || !actor.isValid()) {
                stopTask(phantom);
                return;
            }
            if (stalking) {
                if (target.getVelocity().lengthSquared() < 0.0025) return;
                Vector direction = target.getLocation().getDirection().setY(0).normalize();
                if (direction.lengthSquared() < 0.01) direction = new Vector(0, 0, 1);
                Location behind = target.getLocation().clone().subtract(direction.multiply(2.8));
                behind.setY(target.getLocation().getY());
                if (actor.getLocation().distanceSquared(target.getLocation()) < 1.5) return;
                actor.teleport(behind);
            } else {
                if (actor.getLocation().distanceSquared(target.getLocation()) > 4) {
                    Location beside = target.getLocation().clone().add(1.5, 0, 0);
                    actor.teleport(beside);
                }
            }
        }, 1L, 10L);
        tasks.put(key(phantom), task);
        return true;
    }

    public boolean goTo(String phantom, World world, double x, double y, double z) {
        Location destination = new Location(world, x, y, z);
        if (y < world.getMinHeight() || y >= world.getMaxHeight()
                || !world.getWorldBorder().isInside(destination)) return false;
        if (!destination.getChunk().isLoaded()) destination.getChunk().load();
        stopTask(phantom);
        ensureActor(phantom, destination).teleport(destination);
        return true;
    }

    public boolean hold(String phantom, Material material, Location spawnAt) {
        if (material == null || !material.isItem()) return false;
        ArmorStand actor = ensureActor(phantom, spawnAt);
        actor.getEquipment().setItemInMainHand(new ItemStack(material));
        return true;
    }

    public void stop(String phantom) {
        stopTask(phantom);
    }

    public void remove(String phantom) {
        stopTask(phantom);
        ArmorStand actor = actors.remove(key(phantom));
        if (actor != null && actor.isValid()) actor.remove();
    }

    public void removeAll() {
        for (String name : java.util.Set.copyOf(actors.keySet())) remove(name);
    }

    public void shutdown() {
        for (BukkitTask task : tasks.values()) task.cancel();
        tasks.clear();
        for (ArmorStand actor : actors.values()) if (actor.isValid()) actor.remove();
        actors.clear();
    }

    private ArmorStand ensureActor(String phantom, Location location) {
        String key = key(phantom);
        ArmorStand existing = actors.get(key);
        if (existing != null && existing.isValid()) return existing;
        ArmorStand stand = (ArmorStand) location.getWorld().spawnEntity(location, EntityType.ARMOR_STAND);
        stand.setCustomName("§7" + phantom);
        stand.setCustomNameVisible(true);
        stand.setInvulnerable(true);
        stand.setPersistent(false);
        stand.setSilent(true);
        stand.setCanPickupItems(false);
        stand.setCollidable(false);
        stand.setArms(true);
        stand.setBasePlate(false);
        actors.put(key, stand);
        return stand;
    }

    private void stopTask(String phantom) {
        BukkitTask task = tasks.remove(key(phantom));
        if (task != null) task.cancel();
    }

    private static String key(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
