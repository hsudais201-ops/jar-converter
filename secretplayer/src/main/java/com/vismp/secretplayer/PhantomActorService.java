package com.vismp.secretplayer;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Safe, visible world proxy for a phantom identity.
 * Proxies are ArmorStands, not real player entities or pathfinding NPCs.
 */
public final class PhantomActorService {
    private final JavaPlugin plugin;
    private final Map<String, ArmorStand> actors = new HashMap<>();
    private final Map<String, BukkitTask> tasks = new HashMap<>();
    private final StalkTargetRegistry stalkTargets = new StalkTargetRegistry();

    public PhantomActorService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean follow(String phantom, Player target, boolean stalking) {
        stopTask(phantom);
        Location initial = target.getLocation().clone();
        initial.add(stalking ? target.getLocation().getDirection().clone().multiply(-2.8)
                : new Vector(1.5, 0, 0));
        ArmorStand actor = ensureActor(phantom, initial);
        actor.teleport(initial);
        if (stalking) stalkTargets.track(phantom, target.getUniqueId());

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!target.isOnline() || !actor.isValid()) {
                stopTask(phantom);
                return;
            }
            Location targetLocation = target.getLocation();
            if (actor.getWorld() != target.getWorld()) {
                Location moved = targetLocation.clone().add(stalking
                        ? targetLocation.getDirection().clone().multiply(-2.8) : new Vector(1.5, 0, 0));
                actor.teleport(moved);
                return;
            }
            if (stalking) {
                if (target.getVelocity().lengthSquared() < 0.0025) return;
                Vector direction = targetLocation.getDirection().setY(0).normalize();
                if (direction.lengthSquared() < 0.01) direction = new Vector(0, 0, 1);
                Location behind = targetLocation.clone().subtract(direction.multiply(2.8));
                behind.setY(targetLocation.getY());
                if (actor.getLocation().distanceSquared(targetLocation) < 1.5) return;
                moveToward(actor, behind, 0.55);
            } else {
                Location followPoint = targetLocation.clone().add(1.5, 0, 0);
                if (actor.getLocation().distanceSquared(followPoint) > 2.25) {
                    moveToward(actor, followPoint, 0.65);
                }
            }
        }, 1L, 10L);
        tasks.put(key(phantom), task);
        return true;
    }

    /** Keeps a phantom in place while continuously turning it toward an online player. */
    public boolean stare(String phantom, Player target) {
        stopTask(phantom);
        Location spawn = target.getLocation().clone().subtract(
                target.getLocation().getDirection().clone().multiply(4.0));
        ArmorStand actor = ensureActor(phantom, spawn);
        actor.teleport(spawn);
        face(actor, target.getLocation());

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!target.isOnline() || !actor.isValid() || actor.getWorld() != target.getWorld()) {
                stopTask(phantom);
                return;
            }
            face(actor, target.getLocation());
        }, 1L, 5L);
        tasks.put(key(phantom), task);
        return true;
    }

    /** Stops only stalk behaviours currently targeting this player. */
    public int calm(Player target) {
        Set<String> stalkers = stalkTargets.matching(target.getUniqueId());
        for (String phantom : stalkers) stopTask(phantom);
        return stalkers.size();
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
        stopTask(phantom);
        ArmorStand actor = ensureActor(phantom, spawnAt);
        actor.teleport(spawnAt);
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
        for (String name : Set.copyOf(actors.keySet())) remove(name);
    }

    public void shutdown() {
        for (BukkitTask task : tasks.values()) task.cancel();
        tasks.clear();
        stalkTargets.clearAll();
        for (ArmorStand actor : actors.values()) if (actor.isValid()) actor.remove();
        actors.clear();
    }

    /**
     * Moves a proxy a bounded distance only when its body path is clear.
     * Two ray checks approximate the ArmorStand's body height. This is a
     * conservative movement guard, not full collision-aware navigation.
     */
    private static void moveToward(ArmorStand actor, Location destination, double maxStep) {
        Location current = actor.getLocation();
        if (current.getWorld() != destination.getWorld()) {
            actor.teleport(destination);
            return;
        }
        PhantomMovement.Step step = PhantomMovement.step(
                current.getX(), current.getY(), current.getZ(),
                destination.getX(), destination.getY(), destination.getZ(), maxStep);
        Location next = current.clone();
        next.setX(step.x());
        next.setY(step.y());
        next.setZ(step.z());
        if (pathBlocked(current, next)) return;
        actor.teleport(next);
    }

    private static boolean pathBlocked(Location from, Location to) {
        Vector delta = to.toVector().subtract(from.toVector());
        double distance = delta.length();
        if (distance < 1.0E-6) return false;
        Vector direction = delta.multiply(1.0 / distance);
        World world = from.getWorld();
        for (double height : new double[]{0.45, 1.45}) {
            Location rayStart = from.clone().add(0, height, 0);
            RayTraceResult hit = world.rayTraceBlocks(
                    rayStart, direction, distance, FluidCollisionMode.NEVER, true);
            if (hit != null && hit.getHitBlock() != null) return true;
        }
        return false;
    }

    private static void face(ArmorStand actor, Location target) {
        Location origin = actor.getLocation();
        actor.setRotation(PhantomLook.yaw(origin.getX(), origin.getZ(), target.getX(), target.getZ()),
                PhantomLook.pitch(origin.getX(), origin.getY() + 1.4, origin.getZ(),
                        target.getX(), target.getY() + 1.0, target.getZ()));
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
        String key = key(phantom);
        BukkitTask task = tasks.remove(key);
        if (task != null) task.cancel();
        stalkTargets.clear(key);
    }

    private static String key(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
