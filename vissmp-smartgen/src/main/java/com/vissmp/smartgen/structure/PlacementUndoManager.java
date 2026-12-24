package com.vissmp.smartgen.structure;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.generation.GenerationEngine;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

import java.util.*;

/**
 * Short-lived, per-player rollback history for manual structure placements.
 * Snapshots are intentionally kept in memory and are cleared on server restart.
 */
public final class PlacementUndoManager {
    private static final int HISTORY_LIMIT = 5;
    private final VisSMP plugin;
    private final Map<UUID, Deque<Snapshot>> history = new HashMap<>();

    public PlacementUndoManager(VisSMP plugin) { this.plugin = plugin; }

    public Snapshot begin(Player player, StructureStore.Structure structure, Location origin,
                          org.bukkit.block.structure.StructureRotation rotation,
                          org.bukkit.block.structure.Mirror mirror) {
        World world = origin.getWorld();
        if (world == null) throw new IllegalArgumentException("World is unavailable.");
        int max = plugin.getConfig().getInt("undo.max-blocks", 50000);
        if (structure.blocks().size() > max)
            throw new IllegalArgumentException("Placement exceeds undo.max-blocks (" + max + ").");
        int width = StructureTransform.transformedWidth(structure.width(), structure.depth(), rotation);
        int depth = StructureTransform.transformedDepth(structure.width(), structure.depth(), rotation);
        Location center = origin.clone().add(width / 2.0, structure.height() / 2.0, depth / 2.0);
        Set<UUID> existingEntities = new HashSet<>();
        for (Entity entity : world.getNearbyEntities(center, width / 2.0 + 1.0,
                structure.height() / 2.0 + 1.0, depth / 2.0 + 1.0)) {
            existingEntities.add(entity.getUniqueId());
        }

        List<SavedBlock> blocks = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (StructureStore.BlockEntry entry : structure.blocks()) {
            if (org.bukkit.Bukkit.createBlockData(entry.data()).getMaterial().isAir()) continue;
            StructureTransform.Offset offset = StructureTransform.apply(entry.x(), entry.z(),
                    structure.width(), structure.depth(), rotation, mirror);
            int x = origin.getBlockX() + offset.x();
            int y = origin.getBlockY() + entry.y();
            int z = origin.getBlockZ() + offset.z();
            String key = x + ":" + y + ":" + z;
            if (!seen.add(key)) continue;
            Block block = world.getBlockAt(x, y, z);
            BlockState state = block.getState();
            ItemStack[] contents = null;
            if (state instanceof Chest chest) contents = cloneItems(chest.getBlockInventory().getContents());
            else if (state instanceof Container container) contents = cloneItems(container.getInventory().getContents());
            blocks.add(new SavedBlock(state, contents));
        }
        return new Snapshot(world, center, width, structure.height(), depth,
                existingEntities, blocks);
    }

    /** Capture every block in a selected cuboid so a destructive clear can be undone. */
    public Snapshot beginRegion(Player player, Location first, Location second) {
        if (first.getWorld() == null || second.getWorld() == null
                || !first.getWorld().equals(second.getWorld()))
            throw new IllegalArgumentException("Both selection points must be in the same world.");
        World world = first.getWorld();
        int minX=Math.min(first.getBlockX(),second.getBlockX());
        int minY=Math.min(first.getBlockY(),second.getBlockY());
        int minZ=Math.min(first.getBlockZ(),second.getBlockZ());
        int maxX=Math.max(first.getBlockX(),second.getBlockX());
        int maxY=Math.max(first.getBlockY(),second.getBlockY());
        int maxZ=Math.max(first.getBlockZ(),second.getBlockZ());
        int width=maxX-minX+1, height=maxY-minY+1, depth=maxZ-minZ+1;
        long volume=(long)width*height*depth;
        int max=plugin.getConfig().getInt("undo.max-blocks",50000);
        if(volume>max) throw new IllegalArgumentException("Selected region has "+volume
                +" blocks; undo.max-blocks is "+max+". Reduce the selection or raise the limit.");
        Location center=new Location(world,minX+width/2.0,minY+height/2.0,minZ+depth/2.0);
        Set<UUID> existingEntities=new HashSet<>();
        for(Entity entity:world.getNearbyEntities(center,width/2.0+1.0,height/2.0+1.0,depth/2.0+1.0))
            existingEntities.add(entity.getUniqueId());
        List<SavedBlock> blocks=new ArrayList<>((int)volume);
        for(int x=minX;x<=maxX;x++) for(int y=minY;y<=maxY;y++) for(int z=minZ;z<=maxZ;z++) {
            BlockState state=world.getBlockAt(x,y,z).getState();
            ItemStack[] contents=null;
            if(state instanceof Chest chest) contents=cloneItems(chest.getBlockInventory().getContents());
            else if(state instanceof Container container) contents=cloneItems(container.getInventory().getContents());
            blocks.add(new SavedBlock(state,contents));
        }
        return new Snapshot(world,center,width,height,depth,existingEntities,blocks);
    }

    public void commit(Player player, Snapshot snapshot, boolean ledgerRecorded) {
        if (snapshot == null) return;
        Set<UUID> spawned = new HashSet<>();
        for (Entity entity : snapshot.world.getNearbyEntities(snapshot.center,
                snapshot.width / 2.0 + 1.0, snapshot.height / 2.0 + 1.0,
                snapshot.depth / 2.0 + 1.0)) {
            if (!snapshot.existingEntities.contains(entity.getUniqueId()))
                spawned.add(entity.getUniqueId());
        }
        snapshot.spawnedEntities = spawned;
        snapshot.ledgerRecorded = ledgerRecorded;
        Deque<Snapshot> stack = history.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayDeque<>());
        stack.addFirst(snapshot);
        while (stack.size() > HISTORY_LIMIT) stack.removeLast();
    }

    public int undo(Player player, int amount, GenerationEngine engine) {
        Deque<Snapshot> stack = history.get(player.getUniqueId());
        if (stack == null || stack.isEmpty()) return 0;
        int undone = 0;
        while (undone < amount && !stack.isEmpty()) {
            // Keep the snapshot at the head until every block and inventory has
            // been restored. A transient world/chunk failure must not destroy
            // the only recovery copy.
            Snapshot snapshot = stack.peekFirst();
            if (snapshot.world == null) {
                stack.removeFirst();
                continue;
            }
            for (Entity entity : snapshot.world.getNearbyEntities(snapshot.center,
                    snapshot.width / 2.0 + 1.0, snapshot.height / 2.0 + 1.0,
                    snapshot.depth / 2.0 + 1.0)) {
                if (snapshot.spawnedEntities.contains(entity.getUniqueId())) entity.remove();
            }

            boolean completelyRestored = true;
            for (SavedBlock saved : snapshot.blocks) {
                BlockState state = saved.state;
                try {
                    if (!state.update(true, false)) {
                        completelyRestored = false;
                        plugin.getLogger().warning("Undo could not restore block at "
                                + state.getX() + "," + state.getY() + "," + state.getZ()
                                + "; keeping the undo snapshot for retry.");
                        continue;
                    }
                    if (saved.inventory != null) {
                        Block restored = snapshot.world.getBlockAt(state.getX(), state.getY(), state.getZ());
                        BlockState restoredState = restored.getState();
                        boolean inventoryRestored = false;
                        if (restoredState instanceof Chest chest) {
                            chest.getBlockInventory().setContents(cloneItems(saved.inventory));
                            inventoryRestored = chest.update(true, false);
                        } else if (restoredState instanceof Container container) {
                            container.getInventory().setContents(cloneItems(saved.inventory));
                            inventoryRestored = container.update(true, false);
                        }
                        if (!inventoryRestored) {
                            completelyRestored = false;
                            plugin.getLogger().warning("Undo could not restore container inventory at "
                                    + state.getX() + "," + state.getY() + "," + state.getZ()
                                    + "; keeping the undo snapshot for retry.");
                        }
                    }
                } catch (RuntimeException failure) {
                    completelyRestored = false;
                    plugin.getLogger().warning("Undo failed to restore block at "
                            + state.getX() + "," + state.getY() + "," + state.getZ()
                            + ": " + failure.getMessage() + "; keeping the undo snapshot for retry.");
                }
            }

            if (!completelyRestored) break;
            stack.removeFirst();
            if (snapshot.ledgerRecorded) engine.undoLastManualPlacement(player.getUniqueId());
            undone++;
        }
        if (stack.isEmpty()) history.remove(player.getUniqueId());
        return undone;
    }

    public int available(Player player) {
        Deque<Snapshot> stack = history.get(player.getUniqueId());
        return stack == null ? 0 : stack.size();
    }

    private static ItemStack[] cloneItems(ItemStack[] source) {
        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) copy[i] = source[i] == null ? null : source[i].clone();
        return copy;
    }

    private record SavedBlock(BlockState state, ItemStack[] inventory) {}

    public static final class Snapshot {
        private final World world;
        private final Location center;
        private final int width, height, depth;
        private final Set<UUID> existingEntities;
        private final List<SavedBlock> blocks;
        private Set<UUID> spawnedEntities = Set.of();
        private boolean ledgerRecorded;

        private Snapshot(World world, Location center, int width, int height, int depth,
                         Set<UUID> existingEntities, List<SavedBlock> blocks) {
            this.world = world;
            this.center = center;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.existingEntities = existingEntities;
            this.blocks = blocks;
        }
    }
}
