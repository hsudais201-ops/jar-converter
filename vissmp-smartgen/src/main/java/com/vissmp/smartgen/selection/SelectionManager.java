package com.vissmp.smartgen.selection;

import com.vissmp.smartgen.VisSMP;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SelectionManager implements Listener {
    public record Selection(Location first, Location second) {
        public int minX(){return Math.min(first.getBlockX(),second.getBlockX());}
        public int minY(){return Math.min(first.getBlockY(),second.getBlockY());}
        public int minZ(){return Math.min(first.getBlockZ(),second.getBlockZ());}
        public int maxX(){return Math.max(first.getBlockX(),second.getBlockX());}
        public int maxY(){return Math.max(first.getBlockY(),second.getBlockY());}
        public int maxZ(){return Math.max(first.getBlockZ(),second.getBlockZ());}
        public long volume(){return (long)(maxX()-minX()+1)*(maxY()-minY()+1)*(maxZ()-minZ()+1);}
    }
    private final VisSMP plugin;
    private final Map<UUID, Location> pos1 = new ConcurrentHashMap<>(), pos2 = new ConcurrentHashMap<>();
    public SelectionManager(VisSMP plugin){this.plugin=plugin;}
    public void set(Player p,int position,Location l){(position==1?pos1:pos2).put(p.getUniqueId(),l.clone());}
    public Selection get(Player p){
        Location a=pos1.get(p.getUniqueId()), b=pos2.get(p.getUniqueId());
        if(a==null||b==null||!a.getWorld().equals(b.getWorld())) return null;
        return new Selection(a,b);
    }
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        pos1.remove(id);
        pos2.remove(id);
    }

    @EventHandler(ignoreCancelled=true)
    public void onWand(PlayerInteractEvent e){
        if(e.getHand()!=EquipmentSlot.HAND || e.getItem()==null) return;
        Material wand=Material.matchMaterial(plugin.getConfig().getString("selection.wand-material","GOLDEN_AXE"));
        if(wand==null || e.getItem().getType()!=wand) return;
        if(!e.getPlayer().hasPermission("vissmpgen.use")) return;
        if(e.getAction()!=Action.LEFT_CLICK_BLOCK && e.getAction()!=Action.RIGHT_CLICK_BLOCK) return;
        Block b=e.getClickedBlock(); if(b==null)return;
        int n=e.getAction()==Action.LEFT_CLICK_BLOCK?1:2; set(e.getPlayer(),n,b.getLocation());
        e.getPlayer().sendMessage(plugin.msg("&aPosition "+n+" set to &f"+b.getX()+", "+b.getY()+", "+b.getZ()));
        e.setCancelled(true);
    }
}