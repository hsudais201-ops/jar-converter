package com.vissmp.smartgen.command;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.selection.SelectionManager;
import com.vissmp.smartgen.structure.StructureStore;
import com.vissmp.smartgen.generation.GenerationEngine;
import org.bukkit.Location;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.Mirror;
import java.util.concurrent.ThreadLocalRandom;
import java.io.IOException;
import java.util.Locale;

public final class SmartGenCommand implements CommandExecutor {
    private final VisSMP plugin; private final StructureStore store; private final SelectionManager selections; private final GenerationEngine engine;
    public SmartGenCommand(VisSMP p,StructureStore s,SelectionManager sm,GenerationEngine g){plugin=p;store=s;selections=sm;engine=g;}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] a){
        if(a.length==0){help(sender);return true;}
        String sub=a[0].toLowerCase(Locale.ROOT);
        if(sub.equals("list")){sender.sendMessage(plugin.msg("&eSaved structures ("+store.count()+"):"));for(var s:store.all())sender.sendMessage(plugin.msg("&f"+s.name()+" &7- "+s.width()+"x"+s.height()+"x"+s.depth()+" &8rarity="+s.rarity()));return true;}
        if(sub.equals("status")){sender.sendMessage(plugin.msg("&aEnabled: &f"+plugin.getConfig().getBoolean("generation.enabled")+"&7, structures: &f"+store.count()+"&7, generated chunks: &f"+engine.generatedCount()));return true;}
        if(sub.equals("reload")){plugin.reloadConfig();store.loadAll();engine.reloadLedger();sender.sendMessage(plugin.msg("&aConfiguration and structures reloaded."));return true;}
        if(!(sender instanceof Player p)){sender.sendMessage("This command requires a player.");return true;}
        switch(sub){
            case "pos1","pos2"->{if(a.length<4){sender.sendMessage(plugin.msg("&cUsage: /"+label+" "+sub+" <x> <y> <z>"));return true;}try{selections.set(p,sub.equals("pos1")?1:2,new Location(p.getWorld(),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3])));sender.sendMessage(plugin.msg("&a"+sub+" set."));}catch(NumberFormatException ex){sender.sendMessage(plugin.msg("&cCoordinates must be integers."));}}
            case "capture"->{if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" capture <name>"));return true;}var s=selections.get(p);if(s==null){sender.sendMessage(plugin.msg("&cSelect two positions in the same world first."));return true;}try{store.capture(a[1],s);sender.sendMessage(plugin.msg("&aCaptured structure &f"+a[1]+"&a. Use /"+label+" list."));}catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCapture failed: "+ex.getMessage()));}}
            case "paste","generate"->{
                if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" "+sub+" <name> [rotation|RANDOM] [mirror]"));return true;}
                var st=store.get(a[1]);if(st==null){sender.sendMessage(plugin.msg("&cUnknown structure."));return true;}
                StructureRotation rotation=StructureRotation.NONE; Mirror mirror=Mirror.NONE;
                try{
                    if(a.length>2) rotation=a[2].equalsIgnoreCase("RANDOM")
                        ? new StructureRotation[]{StructureRotation.NONE,StructureRotation.CLOCKWISE_90,StructureRotation.CLOCKWISE_180,StructureRotation.COUNTERCLOCKWISE_90}[ThreadLocalRandom.current().nextInt(4)]
                        : StructureRotation.valueOf(a[2].toUpperCase(Locale.ROOT));
                    if(a.length>3) mirror=Mirror.valueOf(a[3].toUpperCase(Locale.ROOT));
                }catch(IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cRotation: NONE, CLOCKWISE_90, CLOCKWISE_180, COUNTERCLOCKWISE_90, RANDOM. Mirror: NONE, LEFT_RIGHT, FRONT_BACK."));return true;}
                Location at=p.getLocation().getBlock().getLocation();
                try{store.paste(st,at,rotation,mirror,false);sender.sendMessage(plugin.msg("&aPlaced "+st.name()+" (&f"+rotation+", "+mirror+"&a)."));}
                catch(Exception ex){sender.sendMessage(plugin.msg("&cPlacement failed: "+ex.getMessage()));}
            }
            case "info"->{if(a.length<2||store.get(a[1])==null)sender.sendMessage(plugin.msg("&cUsage: /"+label+" info <name>"));else{var s=store.get(a[1]);sender.sendMessage(plugin.msg("&e"+s.name()+" &7"+s.width()+"x"+s.height()+"x"+s.depth()+", "+s.blocks().size()+" blocks, rarity "+s.rarity()));}}
            default->help(sender);
        }return true;
    }
    private void help(CommandSender s){s.sendMessage(plugin.msg("&eCommands: &fpos1/pos2, capture <name>, paste <name> [rotation] [mirror], generate <name>, list, info <name>, status, reload"));s.sendMessage(plugin.msg("&7Use the configured golden axe: left-click = pos1, right-click = pos2."));}
}