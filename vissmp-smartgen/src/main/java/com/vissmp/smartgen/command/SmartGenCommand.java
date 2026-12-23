package com.vissmp.smartgen.command;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.selection.SelectionManager;
import com.vissmp.smartgen.structure.StructureStore;
import com.vissmp.smartgen.generation.GenerationEngine;
import org.bukkit.Location;
import org.bukkit.block.Biome;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.Mirror;
import java.util.concurrent.ThreadLocalRandom;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;

public final class SmartGenCommand implements CommandExecutor {
    private final VisSMP plugin; private final StructureStore store; private final SelectionManager selections; private final GenerationEngine engine;
    public SmartGenCommand(VisSMP p,StructureStore s,SelectionManager sm,GenerationEngine g){plugin=p;store=s;selections=sm;engine=g;}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] a){
        if(a.length==0){help(sender);return true;}
        String sub=a[0].toLowerCase(Locale.ROOT);
        if(sub.equals("list")){sender.sendMessage(plugin.msg("&eSaved structures ("+store.count()+"):"));for(var s:store.all())sender.sendMessage(plugin.msg("&f"+s.name()+" &7- "+s.width()+"x"+s.height()+"x"+s.depth()+" &8rarity="+s.rarity()));return true;}
        if(sub.equals("status")){sender.sendMessage(plugin.msg("&aEnabled: &f"+plugin.getConfig().getBoolean("generation.enabled")+"&7, structures: &f"+store.count()+"&7, generated chunks: &f"+engine.generatedCount()+"&7, checked chunks: &f"+engine.attemptedCount()));return true;}
        if(sub.equals("reload")){plugin.reloadConfig();store.loadAll();engine.reloadLedger();sender.sendMessage(plugin.msg("&aConfiguration and structures reloaded."));return true;}
        if(!(sender instanceof Player p)){sender.sendMessage("This command requires a player.");return true;}
        switch(sub){
            case "retry"->{
                try{engine.retryCurrentChunk(p.getLocation().getChunk());sender.sendMessage(plugin.msg("&eRetried generation checks for this chunk. Check /"+label+" status."));}
                catch(IllegalStateException ex){sender.sendMessage(plugin.msg("&c"+ex.getMessage()));}
            }
            case "pos1","pos2"->{if(a.length<4){sender.sendMessage(plugin.msg("&cUsage: /"+label+" "+sub+" <x> <y> <z>"));return true;}try{selections.set(p,sub.equals("pos1")?1:2,new Location(p.getWorld(),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3])));sender.sendMessage(plugin.msg("&a"+sub+" set."));}catch(NumberFormatException ex){sender.sendMessage(plugin.msg("&cCoordinates must be integers."));}}
            case "capture"->{if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" capture <name>"));return true;}var s=selections.get(p);if(s==null){sender.sendMessage(plugin.msg("&cSelect two positions in the same world first."));return true;}try{store.capture(a[1],s);sender.sendMessage(plugin.msg("&aCaptured structure &f"+a[1]+"&a. Use /"+label+" list."));}catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCapture failed: "+ex.getMessage()));}}
            case "rarity"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" rarity <name> <weight>"));return true;}
                try{double weight=Double.parseDouble(a[2]);store.setRarity(a[1],weight);sender.sendMessage(plugin.msg("&aUpdated "+a[1]+" rarity to "+weight+"."));}
                catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCould not update rarity: "+ex.getMessage()));}
            }
            case "biome"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" biome <name> <BIOME[,BIOME...]|all>"));return true;}
                try{
                    Set<String> allowed=new java.util.TreeSet<>();
                    if(!a[2].equalsIgnoreCase("all"))for(String raw:a[2].split(",")){
                        String biome=raw.trim().toUpperCase(Locale.ROOT);Biome.valueOf(biome);allowed.add(biome);
                    }
                    store.setBiomes(a[1],allowed);
                    sender.sendMessage(plugin.msg(allowed.isEmpty()?"&a"+a[1]+" can generate in every biome.":"&aUpdated "+a[1]+" biomes: "+String.join(", ",allowed)));
                }catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCould not update biomes: "+ex.getMessage()));}
            }
            case "delete"->{
                if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" delete <name>"));return true;}
                try{store.delete(a[1]);sender.sendMessage(plugin.msg("&aDeleted structure "+a[1]+"."));}
                catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCould not delete structure: "+ex.getMessage()));}
            }

            case "test","spawn"->{
                if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" "+sub+" <name> [rotation|RANDOM] [mirror]"));return true;}
                var st=store.get(a[1]);if(st==null){sender.sendMessage(plugin.msg("&cUnknown structure. Use /"+label+" list."));return true;}
                StructureRotation rotation=StructureRotation.NONE;Mirror mirror=Mirror.NONE;
                try{
                    if(a.length>2)rotation=a[2].equalsIgnoreCase("RANDOM")
                        ?new StructureRotation[]{StructureRotation.NONE,StructureRotation.CLOCKWISE_90,StructureRotation.CLOCKWISE_180,StructureRotation.COUNTERCLOCKWISE_90}[ThreadLocalRandom.current().nextInt(4)]
                        :StructureRotation.valueOf(a[2].toUpperCase(Locale.ROOT));
                    if(a.length>3)mirror=Mirror.valueOf(a[3].toUpperCase(Locale.ROOT));
                }catch(IllegalArgumentException ex){
                    sender.sendMessage(plugin.msg("&cRotation: NONE, CLOCKWISE_90, CLOCKWISE_180, COUNTERCLOCKWISE_90, RANDOM. Mirror: NONE, LEFT_RIGHT, FRONT_BACK."));return true;
                }
                Location at=p.getLocation().getBlock().getLocation();
                String problem=engine.testPlacement(st,at,rotation,mirror);
                if(problem!=null){sender.sendMessage(plugin.msg("&cTest failed: "+problem));return true;}
                if(sub.equals("test")){
                    sender.sendMessage(plugin.msg("&aTest passed: &f"+st.name()+" &acan fit here."));
                    sender.sendMessage(plugin.msg("&7No blocks or entities were changed. Use /"+label+" spawn "+st.name()+" "+rotation+" "+mirror+" to place it."));
                }else{
                    try{store.paste(st,at,rotation,mirror,false);sender.sendMessage(plugin.msg("&aSpawned "+st.name()+" (&f"+rotation+", "+mirror+"&a)."));}
                    catch(Exception ex){sender.sendMessage(plugin.msg("&cSpawn failed: "+ex.getMessage()));}
                }
            }
            case "tune"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" tune <chance|spacing|mindistance|maxdistance|terrain|rotation|mirror> <value>"));return true;}
                String key=a[1].toLowerCase(Locale.ROOT),value=a[2];
                try{
                    switch(key){
                        case "chance"->{
                            double n=Double.parseDouble(value);
                            if(!Double.isFinite(n)||n<0||n>1)throw new IllegalArgumentException("Chance must be between 0 and 1.");
                            plugin.getConfig().set("generation.chance-per-chunk",n);
                        }
                        case "spacing","mindistance","maxdistance"->{
                            double n=Double.parseDouble(value);
                            if(!Double.isFinite(n)||n<0||n>10000000)throw new IllegalArgumentException("Distance must be between 0 and 10000000.");
                            String path=key.equals("spacing")?"generation.min-spacing":"generation."+ (key.equals("mindistance")?"min-distance-from-spawn":"max-distance-from-spawn");
                            double other=plugin.getConfig().getDouble(key.equals("mindistance")?"generation.max-distance-from-spawn":"generation.min-distance-from-spawn");
                            if((key.equals("mindistance")&&n>other)||(key.equals("maxdistance")&&n<other))
                                throw new IllegalArgumentException("Minimum spawn distance cannot exceed maximum distance.");
                            plugin.getConfig().set(path,n);
                        }
                        case "terrain"->{
                            int n=Integer.parseInt(value);
                            if(n<0||n>64)throw new IllegalArgumentException("Terrain delta must be between 0 and 64.");
                            plugin.getConfig().set("generation.max-terrain-delta",n);
                        }
                        case "rotation"->{
                            if(!value.equalsIgnoreCase("RANDOM"))StructureRotation.valueOf(value.toUpperCase(Locale.ROOT));
                            plugin.getConfig().set("generation.rotation",value.toUpperCase(Locale.ROOT));
                        }
                        case "mirror"->{
                            if(!value.equalsIgnoreCase("true")&&!value.equalsIgnoreCase("false"))throw new IllegalArgumentException("Mirror must be true or false.");
                            plugin.getConfig().set("generation.random-mirror",Boolean.parseBoolean(value));
                        }
                        default->{sender.sendMessage(plugin.msg("&cUnknown setting. Use chance, spacing, mindistance, maxdistance, terrain, rotation or mirror."));return true;}
                    }
                    plugin.saveConfig();
                    sender.sendMessage(plugin.msg("&aUpdated generation setting &f"+key+"&a to &f"+value+"&a."));
                }catch(IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cInvalid setting: "+ex.getMessage()));}
            }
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
    private void help(CommandSender s){s.sendMessage(plugin.msg("&eCommands: &fpos1/pos2, capture <name>, test <name> [rotation] [mirror], spawn <name> [rotation] [mirror], paste <name> [rotation] [mirror], tune <setting> <value>, generate <name>, rarity <name> <weight>, biome <name> <biome|all>, delete <name>, list, info <name>, status, retry, reload"));s.sendMessage(plugin.msg("&7Use the configured golden axe: left-click = pos1, right-click = pos2."));}
}