package com.vissmp.smartgen.command;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.selection.SelectionManager;
import com.vissmp.smartgen.structure.StructureStore;
import com.vissmp.smartgen.structure.PlacementUndoManager;
import com.vissmp.smartgen.generation.GenerationEngine;
import com.vissmp.smartgen.loot.LootRandomizer;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.Location;
import org.bukkit.block.Biome;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.Mirror;
import java.util.concurrent.ThreadLocalRandom;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SmartGenCommand implements CommandExecutor, TabCompleter, Listener {
    private final VisSMP plugin; private final StructureStore store; private final SelectionManager selections; private final GenerationEngine engine; private final PlacementUndoManager undo;
    private final Map<UUID, PendingRemoval> pendingRemovals = new ConcurrentHashMap<>();

    private record PendingRemoval(UUID worldId, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        static PendingRemoval from(SelectionManager.Selection selection) {
            return new PendingRemoval(selection.first().getWorld().getUID(),
                    selection.minX(), selection.minY(), selection.minZ(),
                    selection.maxX(), selection.maxY(), selection.maxZ());
        }
        boolean matches(SelectionManager.Selection selection) {
            return selection != null && selection.first().getWorld().getUID().equals(worldId)
                    && selection.minX() == minX && selection.minY() == minY && selection.minZ() == minZ
                    && selection.maxX() == maxX && selection.maxY() == maxY && selection.maxZ() == maxZ;
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pendingRemovals.remove(event.getPlayer().getUniqueId());
    }
    public SmartGenCommand(VisSMP p,StructureStore s,SelectionManager sm,GenerationEngine g){plugin=p;store=s;selections=sm;engine=g;undo=new PlacementUndoManager(p);}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] a){
        if(a.length==0){
            if(sender.hasPermission("vissmpgen.admin")) help(sender);
            else if(sender.hasPermission("vissmpgen.use"))
                sender.sendMessage(plugin.msg("&eSelection commands: &fpos1 <x> <y> <z>, pos2 <x> <y> <z>"));
            else sender.sendMessage(plugin.msg("&cYou do not have permission to use SmartGen."));
            return true;
        }
        String sub=a[0].toLowerCase(Locale.ROOT);
        String requiredPermission=CommandAccessPolicy.requiredPermission(sub);
        if(!sender.hasPermission(requiredPermission)){
            sender.sendMessage(plugin.msg("&cYou do not have permission to use /"+label+" "+sub+"."));
            return true;
        }
        if(sub.equals("mobs") || sub.equals("mobtypes")) return mobCommand(sender, a, label);
        if(sub.equals("list")){sender.sendMessage(plugin.msg("&eSaved structures ("+store.count()+"):"));for(var s:store.all()){String mode=store.placementMode(s.name());if(mode==null)mode=plugin.getConfig().getString("generation.placement-mode","LAND")+" (default)";var mobList=plugin.mobSpawns().selected(s.name());sender.sendMessage(plugin.msg("&f"+s.name()+" &7- "+s.width()+"x"+s.height()+"x"+s.depth()+" &8rarity="+s.rarity()+" &7mode="+mode+" &7mobs="+(mobList.isEmpty()?"disabled":mobList.size()+" selected")));}return true;}
        if(sub.equals("imports")){
            try{
                var files=store.availableSchematics();
                sender.sendMessage(plugin.msg("&eAvailable .schem files ("+files.size()+"):"));
                if(files.isEmpty()) sender.sendMessage(plugin.msg("&7Upload .schem files to plugins/VisSMP-SmartGen/schematics/."));
                else for(String file:files) sender.sendMessage(plugin.msg("&f"+file+" &7- import with /"+label+" import "+file));
            }catch(IOException ex){sender.sendMessage(plugin.msg("&cCould not list schematics: "+ex.getMessage()));}
            return true;
        }
        if(sub.equals("import")){
            if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" import <filename|filename.schem> [confirm]"));return true;}
            String schematicName=a[1];
            if(schematicName.toLowerCase(Locale.ROOT).endsWith(".schem"))
                schematicName=schematicName.substring(0,schematicName.length()-6);
            if(store.get(schematicName)!=null && (a.length<3 || !a[2].equalsIgnoreCase("confirm"))){
                sender.sendMessage(plugin.msg("&eA structure named &f"+schematicName+"&e already exists."));
                sender.sendMessage(plugin.msg("&7Importing will replace it. Confirm with: &f/"+label+" import "+schematicName+" confirm"));
                return true;
            }
            try{
                var imported=store.importSchematic(schematicName);
                sender.sendMessage(plugin.msg("&aImported &f"+imported.name()+" &aschematic ("+imported.width()+"x"+imported.height()+"x"+imported.depth()+")."));
                sender.sendMessage(plugin.msg("&7It is now saved in SmartGen and available to world generation."));
            }catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cSchematic import failed: "+ex.getMessage()));}
            return true;
        }
        if(sub.equals("status")){sender.sendMessage(plugin.msg("&aEnabled: &f"+plugin.getConfig().getBoolean("generation.enabled")+"&7, structures: &f"+store.count()+"&7, generated chunks: &f"+engine.generatedCount()+"&7, checked chunks: &f"+engine.attemptedCount()));return true;}
        if(sub.equals("stats")) {
            if(a.length>1) {
                var structure=store.get(a[1]);
                if(structure==null) {
                    sender.sendMessage(plugin.msg("&cUnknown structure: "+a[1]+". Use /"+label+" list."));
                    return true;
                }
                int total=engine.biomeGenerationCount(structure.name(),"all");
                sender.sendMessage(plugin.msg("&eNatural generation statistics for &f"+structure.name()+"&e:"));
                sender.sendMessage(plugin.msg("&7Successful placements: &f"+total));
                var limits=store.biomeLimits(structure.name());
                if(limits.isEmpty()) sender.sendMessage(plugin.msg("&7Generation caps: &funlimited"));
                else for(var entry:limits.entrySet()) {
                    String biome=entry.getKey().equals("*")?"ALL BIOMES":entry.getKey();
                    sender.sendMessage(plugin.msg("&7"+biome+": &f"+engine.biomeGenerationCount(structure.name(),entry.getKey())
                            +"&7 / &f"+entry.getValue()));
                }
            } else {
                sender.sendMessage(plugin.msg("&eNatural generation statistics (successful placements by structure):"));
                for(var structure:store.all()) {
                    int total=engine.biomeGenerationCount(structure.name(),"all");
                    sender.sendMessage(plugin.msg("&f"+structure.name()+" &7- &f"+total+" &7successful"));
                }
                sender.sendMessage(plugin.msg("&7Generated chunks: &f"+engine.generatedCount()
                        +"&7; checked chunks: &f"+engine.attemptedCount()));
                sender.sendMessage(plugin.msg("&7Use /"+label+" stats <structure> for biome-cap details."));
            }
            return true;
        }
        if(sub.equals("reload")){
            pendingRemovals.clear();
            plugin.reloadConfig();
            LootRandomizer.clearPoolCache();
            store.loadAll();
            plugin.mobSpawns().load();
            engine.reloadLedger();
            sender.sendMessage(plugin.msg("&aConfiguration and structures reloaded."));
            return true;
        }
        if(sub.equals("help")) {
            help(sender);
            return true;
        }
        if(!(sender instanceof Player p)){sender.sendMessage("This command requires a player.");return true;}
        switch(sub){
            case "loot"->{lootCommand(p,a,label);}
            case "remove"->{
                var region=selections.get(p);
                if(region==null){sender.sendMessage(plugin.msg("&cSelect two corners of the world structure first."));return true;}
                if(!region.first().getWorld().equals(p.getWorld())){
                    sender.sendMessage(plugin.msg("&cYour selection must be in your current world."));return true;
                }
                if(a.length<2||!a[1].equalsIgnoreCase("confirm")){
                    pendingRemovals.put(p.getUniqueId(), PendingRemoval.from(region));
                    sender.sendMessage(plugin.msg("&eThis clears every block in the selected cuboid in &f"+p.getWorld().getName()+"&e."));
                    sender.sendMessage(plugin.msg("&7Bounds: X "+region.minX()+".."+region.maxX()
                            +", Y "+region.minY()+".."+region.maxY()+", Z "+region.minZ()+".."+region.maxZ()+"."));
                    sender.sendMessage(plugin.msg("&7The change is undoable with /"+label+" undo, but entities are not removed."));
                    sender.sendMessage(plugin.msg("&cConfirm only if these exact bounds are correct: &f/"+label+" remove confirm"));
                    return true;
                }
                PendingRemoval pending = pendingRemovals.remove(p.getUniqueId());
                if (pending == null || !pending.matches(region)) {
                    sender.sendMessage(plugin.msg("&cRemoval confirmation expired or your selection changed. Run /"+label+" remove again and confirm the displayed bounds."));
                    return true;
                }
                PlacementUndoManager.Snapshot snapshot;
                try{snapshot=undo.beginRegion(p,region.first(),region.second());}
                catch(IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCannot remove region: "+ex.getMessage()));return true;}
                int removed=0;
                try{
                    for(int x=region.minX();x<=region.maxX();x++)
                        for(int y=region.minY();y<=region.maxY();y++)
                            for(int z=region.minZ();z<=region.maxZ();z++){
                                var block=p.getWorld().getBlockAt(x,y,z);
                                if(!block.getType().isAir()){block.setType(org.bukkit.Material.AIR,false);removed++;}
                            }
                    undo.commit(p,snapshot,false);
                    sender.sendMessage(plugin.msg("&aCleared "+removed+" non-air block(s) from the selected region."));
                    sender.sendMessage(plugin.msg("&7Undo available: /"+label+" undo. Recent history: "+undo.available(p)+"/5."));
                }catch(RuntimeException ex){
                    undo.commit(p,snapshot,false);
                    undo.undo(p,1,engine);
                    sender.sendMessage(plugin.msg("&cRegion removal failed; the captured blocks were restored: "+ex.getMessage()));
                }
            }
            case "undo"->{
                int amount=1;
                if(a.length>1)try{amount=Integer.parseInt(a[1]);}catch(NumberFormatException ex){sender.sendMessage(plugin.msg("&cUsage: /"+label+" undo [1-5]"));return true;}
                if(amount<1||amount>5){sender.sendMessage(plugin.msg("&cUndo amount must be between 1 and 5."));return true;}
                int undone=undo.undo(p,amount,engine);
                sender.sendMessage(plugin.msg(undone==0?"&eNothing to undo. Undo history is kept for this session only."
                        :"&aUndid "+undone+" manual placement(s)."));
            }
            case "retry"->{
                try{engine.retryCurrentChunk(p.getLocation().getChunk());sender.sendMessage(plugin.msg("&eRetried generation checks for this chunk. Check /"+label+" status."));}
                catch(IllegalStateException ex){sender.sendMessage(plugin.msg("&c"+ex.getMessage()));}
            }
            case "pos1","pos2"->{if(a.length<4){sender.sendMessage(plugin.msg("&cUsage: /"+label+" "+sub+" <x> <y> <z>"));return true;}try{selections.set(p,sub.equals("pos1")?1:2,new Location(p.getWorld(),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3])));sender.sendMessage(plugin.msg("&a"+sub+" set."));}catch(NumberFormatException ex){sender.sendMessage(plugin.msg("&cCoordinates must be integers."));}}
            case "copy","capture"->{
                if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" "+sub+" <name> [confirm]"));return true;}
                var existing=store.get(a[1]);
                if(existing!=null&&(a.length<3||!a[2].equalsIgnoreCase("confirm"))){
                    sender.sendMessage(plugin.msg("&eA structure named &f"+existing.name()+"&e already exists."));
                    sender.sendMessage(plugin.msg("&7Replacing it overwrites its saved blocks and entities."));
                    sender.sendMessage(plugin.msg("&7Confirm with: &f/"+label+" "+sub+" "+existing.name()+" confirm"));
                    return true;
                }
                var s=selections.get(p);if(s==null){sender.sendMessage(plugin.msg("&cSelect two positions in the same world first."));return true;}
                try{
                    store.capture(a[1],s);
                    String verb=existing!=null?"Replaced":(sub.equals("copy")?"Copied":"Captured");
                    sender.sendMessage(plugin.msg("&a"+verb+" selected build as structure &f"+a[1]
                            +"&a. Use /"+label+" paste "+a[1]+" to place a copy."));
                }catch(IOException|IllegalArgumentException ex){
                    sender.sendMessage(plugin.msg("&c"+(sub.equals("copy")?"Copy":"Capture")+" failed: "+ex.getMessage()));
                }
            }
            case "rarity"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" rarity <name> <weight>"));return true;}
                try{double weight=Double.parseDouble(a[2]);store.setRarity(a[1],weight);sender.sendMessage(plugin.msg("&aUpdated "+a[1]+" rarity to "+weight+"."));}
                catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCould not update rarity: "+ex.getMessage()));}
            }
            case "biome"->{
                if(a.length<2){sender.sendMessage(plugin.msg("&eUsage: /"+label+" biome <structure> <BIOME|all> [amount|off]"));return true;}
                if(store.get(a[1])==null){sender.sendMessage(plugin.msg("&cUnknown structure: "+a[1]));return true;}
                try{
                    if(a.length==2){
                        var limits=store.biomeLimits(a[1]);
                        sender.sendMessage(plugin.msg("&eNatural-generation biome limits for &f"+a[1]+"&e:"));
                        if(limits.isEmpty())sender.sendMessage(plugin.msg("&7No amount limits configured."));
                        else for(var entry:limits.entrySet())sender.sendMessage(plugin.msg("&f"+(entry.getKey().equals("*")?"ALL BIOMES":entry.getKey())+"&7: maximum "+entry.getValue()+" (generated "+engine.biomeGenerationCount(a[1],entry.getKey())+")"));
                        sender.sendMessage(plugin.msg("&7Set: /"+label+" biome "+a[1]+" <BIOME|all> <amount>; remove: <off>."));
                    }else if(a.length==4){
                        String biome=a[2].trim().toUpperCase(Locale.ROOT);
                        Integer amount=a[3].equalsIgnoreCase("off")?null:Integer.valueOf(a[3]);
                        store.setBiomeLimit(a[1],biome,amount);
                        sender.sendMessage(plugin.msg(amount==null?"&aRemoved "+a[1]+" generation limit for "+biome+".":"&aSet "+a[1]+" maximum natural generations in "+biome+" to "+amount+"."));
                        if(amount!=null)sender.sendMessage(plugin.msg("&7Already generated: "+engine.biomeGenerationCount(a[1],biome)+"; this cap applies to future natural generation."));
                    }else if(a.length==3){
                        Set<String> allowed=new java.util.TreeSet<>();
                        if(!a[2].equalsIgnoreCase("all"))for(String raw:a[2].split(",")){
                            String biome=raw.trim().toUpperCase(Locale.ROOT);Biome.valueOf(biome);allowed.add(biome);
                        }
                        store.setBiomes(a[1],allowed);
                        sender.sendMessage(plugin.msg(allowed.isEmpty()?"&a"+a[1]+" can generate in every biome.":"&aUpdated "+a[1]+" allowed biomes: "+String.join(", ",allowed)));
                    }else{
                        sender.sendMessage(plugin.msg("&cUsage: /"+label+" biome <structure> <BIOME[,BIOME...]|all> OR <BIOME|all> <amount|off>"));
                    }
                }catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCould not update biome settings: "+ex.getMessage()));}
            }
            case "delete"->{
                if(a.length<2){sender.sendMessage(plugin.msg("&cUsage: /"+label+" delete <name> confirm"));return true;}
                if(store.get(a[1])==null){sender.sendMessage(plugin.msg("&cUnknown structure: "+a[1]));return true;}
                if(a.length<3||!a[2].equalsIgnoreCase("confirm")){
                    sender.sendMessage(plugin.msg("&eThis permanently deletes &f"+a[1]+"&e."));
                    sender.sendMessage(plugin.msg("&7Confirm with: &f/"+label+" delete "+a[1]+" confirm"));
                    return true;
                }
                try{
                    store.delete(a[1]);
                    engine.clearBiomeGenerationCounts(a[1]);
                    try {
                        plugin.mobSpawns().removeStructure(a[1]);
                    } catch(IOException profileFailure) {
                        plugin.getLogger().warning("Structure "+a[1]+" was deleted, but its mob profile could not be saved: "+profileFailure.getMessage());
                        sender.sendMessage(plugin.msg("&eStructure deleted; mob profile cleanup will need a storage retry."));
                    }
                    sender.sendMessage(plugin.msg("&aDeleted structure "+a[1]+"."));
                }catch(IOException|IllegalArgumentException ex){
                    sender.sendMessage(plugin.msg("&cCould not delete structure: "+ex.getMessage()));
                }
            }

            case "chance"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" chance <name> <0-1|default> (0-100%)."));return true;}
                try{
                    Double value=a[2].equalsIgnoreCase("default")?null:Double.valueOf(a[2]);
                    store.setChanceOverride(a[1],value);
                    sender.sendMessage(plugin.msg(value==null?"&a"+a[1]+" now inherits normal candidate chance.":"&aSet "+a[1]+" generation chance to "+(value*100.0)+"%."));
                }catch(IOException|IllegalArgumentException ex){
                    sender.sendMessage(plugin.msg("&cCould not set generation chance: "+ex.getMessage()));
                }
            }
            case "world"->{
                if(a.length!=3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" world <name> <world1,world2|all|default>"));return true;}
                try{
                    Set<String> worlds=null;
                    if(!a[2].equalsIgnoreCase("default")){
                        worlds=new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                        if(!a[2].equalsIgnoreCase("all")) for(String world:a[2].split(",", -1)) worlds.add(world);
                    }
                    store.setWorldsOverride(a[1],worlds);
                    sender.sendMessage(plugin.msg(worlds==null?"&a"+a[1]+" now inherits the global world policy.":worlds.isEmpty()?"&a"+a[1]+" is allowed in every world (subject to the global world policy).":"&a"+a[1]+" is restricted to: "+String.join(", ",worlds)+"."));
                }catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCould not set world restriction: "+ex.getMessage()));}
            }
            case "height"->{
                if(a.length<3 || a.length>4 || (a[2].equalsIgnoreCase("default") && a.length!=3)
                        || (!a[2].equalsIgnoreCase("default") && a.length!=4)){
                    sender.sendMessage(plugin.msg("&cUsage: /"+label+" height <name> <minY> <maxY> OR /"+label+" height <name> default"));return true;
                }
                try{
                    com.vissmp.smartgen.generation.StructureGenerationOverrides.HeightRange range=null;
                    if(!a[2].equalsIgnoreCase("default")){
                        range=new com.vissmp.smartgen.generation.StructureGenerationOverrides.HeightRange(Integer.parseInt(a[2]),Integer.parseInt(a[3]));
                    }
                    store.setHeightOverride(a[1],range);
                    sender.sendMessage(plugin.msg(range==null?"&a"+a[1]+" now uses the world's full valid height range.":"&a"+a[1]+" may generate between Y="+range.minY()+" and Y="+range.maxY()+" (inclusive)."));
                }catch(IOException|IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cCould not set height restriction: "+ex.getMessage()));}
            }
            case "spacing"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" spacing <name> <blocks|default>"));return true;}
                try{
                    Double value=a[2].equalsIgnoreCase("default")?null:Double.valueOf(a[2]);
                    store.setSpacingOverride(a[1],value);
                    sender.sendMessage(plugin.msg(value==null?"&a"+a[1]+" now inherits global spacing.":"&aSet "+a[1]+" minimum spacing to "+value+" blocks."));
                }catch(IOException|IllegalArgumentException ex){
                    sender.sendMessage(plugin.msg("&cCould not set spacing: "+ex.getMessage()));
                }
            }
            case "rotation"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" rotation <name> <NONE|CLOCKWISE_90|CLOCKWISE_180|COUNTERCLOCKWISE_90|RANDOM|default>"));return true;}
                try{
                    String value=a[2].equalsIgnoreCase("default")?null:a[2];
                    store.setRotationOverride(a[1],value);
                    sender.sendMessage(plugin.msg(value==null?"&a"+a[1]+" now inherits global rotation.":"&aSet "+a[1]+" rotation to "+value.toUpperCase(Locale.ROOT)+"."));
                }catch(IOException|IllegalArgumentException ex){
                    sender.sendMessage(plugin.msg("&cCould not set rotation: "+ex.getMessage()));
                }
            }
            case "mode"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" mode <name> <SKY|LAND|UNDERGROUND>"));return true;}
                try{
                    store.setPlacementMode(a[1],a[2]);
                    sender.sendMessage(plugin.msg("&aSet "+a[1]+" placement mode to &f"+a[2].toUpperCase(Locale.ROOT)+"&a."));
                }catch(IOException|IllegalArgumentException ex){
                    sender.sendMessage(plugin.msg("&cCould not set placement mode: "+ex.getMessage()));
                }
            }
            case "random"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" random <name> <count>"));return true;}
                var st=store.get(a[1]);
                if(st==null){sender.sendMessage(plugin.msg("&cUnknown structure. Use /"+label+" list."));return true;}
                int requested;
                try{requested=Integer.parseInt(a[2]);}catch(NumberFormatException ex){sender.sendMessage(plugin.msg("&cCount must be a number from 1 to 50."));return true;}
                if(requested<1||requested>50){sender.sendMessage(plugin.msg("&cCount must be between 1 and 50."));return true;}
                var area=selections.get(p);
                if(area==null){sender.sendMessage(plugin.msg("&cSelect two corners of the random generation area first."));return true;}
                if(!area.first().getWorld().equals(p.getWorld())){sender.sendMessage(plugin.msg("&cYour selection must be in your current world."));return true;}
                int minX=area.minX(), minZ=area.minZ();
                int areaMaxX=area.maxX(), areaMaxZ=area.maxZ();
                StructureRotation[] rotations={StructureRotation.NONE,StructureRotation.CLOCKWISE_90,
                        StructureRotation.CLOCKWISE_180,StructureRotation.COUNTERCLOCKWISE_90};
                boolean fits=java.util.Arrays.stream(rotations).anyMatch(rotation -> {
                    int width=com.vissmp.smartgen.structure.StructureTransform.transformedWidth(st.width(),st.depth(),rotation);
                    int depth=com.vissmp.smartgen.structure.StructureTransform.transformedDepth(st.width(),st.depth(),rotation);
                    return width<=areaMaxX-minX+1 && depth<=areaMaxZ-minZ+1;
                });
                if(!fits){sender.sendMessage(plugin.msg("&cSelected area is too small for this structure in every rotation."));return true;}
                long footprintColumns=(long)st.width()*st.depth();
                int attempts=com.vissmp.smartgen.generation.RandomPlacementBudget.maxAttempts(
                        requested,
                        plugin.getConfig().getInt("generation.manual-search-max-candidates",64),
                        plugin.getConfig().getLong("generation.manual-search-max-sample-blocks",1_000_000L),
                        footprintColumns);
                int placed=0, checked=0;
                for(int i=0;i<attempts&&placed<requested;i++){
                    StructureRotation rotation=rotations[ThreadLocalRandom.current().nextInt(rotations.length)];
                    int width=com.vissmp.smartgen.structure.StructureTransform.transformedWidth(st.width(),st.depth(),rotation);
                    int depth=com.vissmp.smartgen.structure.StructureTransform.transformedDepth(st.width(),st.depth(),rotation);
                    int xRange=areaMaxX-minX-width+2;
                    int zRange=areaMaxZ-minZ-depth+2;
                    if(xRange<1||zRange<1)continue;
                    Mirror mirror=plugin.getConfig().getBoolean("generation.random-mirror",false)
                            ?(ThreadLocalRandom.current().nextBoolean()?Mirror.LEFT_RIGHT:Mirror.FRONT_BACK):Mirror.NONE;
                    int x=minX+ThreadLocalRandom.current().nextInt(xRange);
                    int z=minZ+ThreadLocalRandom.current().nextInt(zRange);
                    var baseY=engine.findPlacementBaseY(p.getWorld(),x,z,width,depth,st.height(),st.name());
                    if(baseY.isEmpty())continue;
                    Location at=new Location(p.getWorld(),x,baseY.getAsInt(),z);
                    checked++;
                    var report=engine.inspectPlacement(st,at,rotation,mirror);
                    if(!report.valid())continue;
                    com.vissmp.smartgen.structure.PlacementUndoManager.Snapshot snapshot=null;
                    boolean pasted=false;
                    try{
                        snapshot=undo.begin(p,st,at,rotation,mirror);
                        store.paste(st,at,rotation,mirror,false);
                        pasted=true;
                        plugin.mobSpawns().spawnSafely(st, at, width, depth);
                        engine.recordManualPlacement(p.getUniqueId(),at,st.name(),width,depth);
                        undo.commit(p,snapshot,true);
                        placed++;
                    }catch(Exception ex){
                        if(snapshot!=null&&pasted){
                            undo.commit(p,snapshot,false);
                            undo.undo(p,1,engine);
                        }
                        sender.sendMessage(plugin.msg("&cRandom generation stopped; the failed placement was rolled back: "+ex.getMessage()));
                        break;
                    }
                }
                sender.sendMessage(plugin.msg("&aRandom area generation finished: &f"+placed+"&a/&f"+requested
                        +" &astructure(s) placed after checking &f"+checked+"&a candidate location(s)."));
                sender.sendMessage(plugin.msg("&7Area: X "+area.minX()+".."+area.maxX()+", Z "+area.minZ()+".."+area.maxZ()
                        +". Undo with /"+label+" undo."));
            }
            case "test","spawn","generate","paste"->{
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
                int placementWidth=com.vissmp.smartgen.structure.StructureTransform.transformedWidth(st.width(),st.depth(),rotation);
                int placementDepth=com.vissmp.smartgen.structure.StructureTransform.transformedDepth(st.width(),st.depth(),rotation);
                var safeLocation=engine.findNearestSafePlacement(st,p.getLocation(),rotation,mirror);
                if(safeLocation.isEmpty()){
                    if(sub.equals("test")){
                        int diagnosticY=engine.findPlacementBaseY(p.getWorld(),p.getLocation().getBlockX(),
                                p.getLocation().getBlockZ(),placementWidth,placementDepth,st.height(),st.name())
                                .orElse(p.getLocation().getBlockY());
                        Location diagnosticAt=new Location(p.getWorld(),p.getLocation().getBlockX(),
                                diagnosticY,p.getLocation().getBlockZ());
                        var diagnostic=engine.inspectPlacement(st,diagnosticAt,rotation,mirror);
                        engine.showPlacementPreview(st,diagnosticAt,rotation,mirror,false);
                        sender.sendMessage(plugin.msg("&cTest failed: &f"+st.name()));
                        sender.sendMessage(plugin.msg("&7Footprint: "+diagnostic.width()+"x"+diagnostic.height()+"x"+diagnostic.depth()
                                +" at "+diagnosticAt.getBlockX()+", "+diagnosticAt.getBlockY()+", "+diagnosticAt.getBlockZ()+"."));
                        sender.sendMessage(plugin.msg("&7Terrain: surface Y "+diagnostic.minSurfaceY()+" to "+diagnostic.maxSurfaceY()
                                +" (delta "+diagnostic.terrainDelta()+", limit "+plugin.getConfig().getInt("generation.max-terrain-delta",4)+")."));
                        sender.sendMessage(plugin.msg("&7Collision scan: "+diagnostic.blockedBlocks()+" blocked block(s), "
                                +diagnostic.protectedLiquidBlocks()+" liquid block(s)."));
                        for(String issue:diagnostic.issues())sender.sendMessage(plugin.msg("&cIssue: "+issue));
                        sender.sendMessage(plugin.msg("&cRed outline: placement is unsafe. No blocks or entities were changed."));
                        return true;
                    }
                    int radius=Math.max(0,Math.min(64,plugin.getConfig().getInt("generation.manual-search-radius",16)));
                    sender.sendMessage(plugin.msg("&cNo safe placement found in the bounded search (radius "+radius+" blocks). Nearby terrain may be too steep, blocked, liquid-filled, too close to another structure, or outside the allowed biome."));
                    sender.sendMessage(plugin.msg("&7Try another area or inspect the terrain settings in config.yml."));
                    return true;
                }
                Location at=safeLocation.get();
                if(at.getBlockX()!=p.getLocation().getBlockX()||at.getBlockZ()!=p.getLocation().getBlockZ()){
                    sender.sendMessage(plugin.msg("&eYour exact position was unsuitable. SmartGen selected the nearest safe position: &f"
                            +at.getBlockX()+" "+at.getBlockY()+" "+at.getBlockZ()+"&e."));
                }
                var report=engine.inspectPlacement(st,at,rotation,mirror);
                if(sub.equals("test")){
                    engine.showPlacementPreview(st,at,rotation,mirror,report.valid());
                    sender.sendMessage(plugin.msg((report.valid()?"&aTest passed: &f":"&cTest failed: &f")+st.name()));
                    sender.sendMessage(plugin.msg("&7Footprint: "+report.width()+"x"+report.height()+"x"+report.depth()
                            +" at "+at.getBlockX()+", "+at.getBlockY()+", "+at.getBlockZ()+" in "+at.getWorld().getName()+"."));
                    sender.sendMessage(plugin.msg("&7Terrain: surface Y "+report.minSurfaceY()+" to "+report.maxSurfaceY()
                            +" (delta "+report.terrainDelta()+", limit "+plugin.getConfig().getInt("generation.max-terrain-delta",4)+")."));
                    sender.sendMessage(plugin.msg("&7Collision scan: "+report.blockedBlocks()+" blocked block(s), "
                            +report.protectedLiquidBlocks()+" liquid block(s)."));
                    if(report.valid()){
                        sender.sendMessage(plugin.msg("&aGreen outline: all placement checks passed."));
                        sender.sendMessage(plugin.msg("&7Use /"+label+" spawn "+st.name()+" "+rotation+" "+mirror+" to place it."));
                    }else{
                        for(String issue:report.issues())sender.sendMessage(plugin.msg("&cIssue: "+issue));
                        sender.sendMessage(plugin.msg("&cRed outline: placement is currently unsafe. No blocks or entities were changed."));
                    }
                }else{
                    if(!report.valid()){
                        sender.sendMessage(plugin.msg("&cSpawn blocked: "+report.issues().get(0)));
                        return true;
                    }
                    com.vissmp.smartgen.structure.PlacementUndoManager.Snapshot undoSnapshot=null;
                    boolean pasted=false;
                    try{
                        undoSnapshot=undo.begin(p,st,at,rotation,mirror);
                        store.paste(st,at,rotation,mirror,false);
                        pasted=true;
                        plugin.mobSpawns().spawnSafely(st, at, placementWidth, placementDepth);
                        engine.recordManualPlacement(p.getUniqueId(),at,st.name(),
                                com.vissmp.smartgen.structure.StructureTransform.transformedWidth(st.width(),st.depth(),rotation),
                                com.vissmp.smartgen.structure.StructureTransform.transformedDepth(st.width(),st.depth(),rotation));
                        undo.commit(p,undoSnapshot,true);
                        sender.sendMessage(plugin.msg("&aSpawned "+st.name()+" (&f"+rotation+", "+mirror+"&a)."));
                        sender.sendMessage(plugin.msg("&7Undo available: /"+label+" undo. Recent history: "+undo.available(p)+"/5."));
                    }catch(Exception ex){
                        if(undoSnapshot!=null&&pasted){
                            undo.commit(p,undoSnapshot,false);
                            undo.undo(p,1,engine);
                        }
                        sender.sendMessage(plugin.msg("&cSpawn failed; any partial placement was rolled back: "+ex.getMessage()));
                    }
                }
            }
            case "tune"->{
                if(a.length<3){sender.sendMessage(plugin.msg("&cUsage: /"+label+" tune <chance|spacing|mindistance|maxdistance|terrain|repeatcooldown|attempts|candidates|rotation|mirror|mode|searchradius|searchstep|searchcandidates|searchsamples> <value>"));return true;}
                try{
                    var setting=com.vissmp.smartgen.generation.GenerationSettingsValidator.parse(a[1],a[2]);
                    if(setting.path().equals("generation.min-distance-from-spawn")
                            && ((Number)setting.value()).doubleValue()>plugin.getConfig().getDouble("generation.max-distance-from-spawn"))
                        throw new IllegalArgumentException("Minimum spawn distance cannot exceed maximum distance.");
                    if(setting.path().equals("generation.max-distance-from-spawn")
                            && ((Number)setting.value()).doubleValue()<plugin.getConfig().getDouble("generation.min-distance-from-spawn"))
                        throw new IllegalArgumentException("Maximum spawn distance cannot be below minimum distance.");
                    plugin.getConfig().set(setting.path(),setting.value());
                    plugin.saveConfig();
                    sender.sendMessage(plugin.msg("&aUpdated generation setting &f"+a[1]+"&a to &f"+a[2]+"&a."));
                }catch(IllegalArgumentException ex){sender.sendMessage(plugin.msg("&cInvalid setting: "+ex.getMessage()));}
            }
            case "info"->{
                if(a.length<2||store.get(a[1])==null){
                    sender.sendMessage(plugin.msg("&cUsage: /"+label+" info <name>"));
                }else{
                    var s=store.get(a[1]);
                    for(String line:StructureInfoFormatter.format(s,store))sender.sendMessage(plugin.msg("&7"+line));
                }
            }
            default->help(sender);
        }return true;
    }
    @Override
    public java.util.List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        java.util.List<String> suggestions=CommandSuggestions.complete(args,
                store.all().stream().map(StructureStore.Structure::name).toList(),
                plugin.mobSpawns().availableMobs(),
                org.bukkit.Bukkit.getWorlds().stream().map(org.bukkit.World::getName).toList());
        return CommandAccessPolicy.visibleSuggestions(suggestions,
                sender.hasPermission("vissmpgen.admin"),sender.hasPermission("vissmpgen.use"));
    }


    private boolean mobCommand(CommandSender sender, String[] args, String label) {
        if (args[0].equalsIgnoreCase("mobtypes")) {
            sender.sendMessage(plugin.msg("&eSelectable mob types (bosses excluded):"));
            sender.sendMessage(plugin.msg("&7" + String.join(", ", plugin.mobSpawns().availableMobs())));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.msg("&eUsage: /"+label+" mobs <structure> <list|add|remove|clear> [mob]"));
            sender.sendMessage(plugin.msg("&eGlobal limits: /"+label+" mobs limits <minimum> <maximum>"));
            return true;
        }
        if (args[1].equalsIgnoreCase("limits")) {
            if (args.length < 4) {
                sender.sendMessage(plugin.msg("&eCurrent global mob limits: &f"
                        + plugin.getConfig().getInt("mobs.min-per-structure", 5) + "-"
                        + plugin.getConfig().getInt("mobs.max-per-structure", 20)));
                sender.sendMessage(plugin.msg("&7Usage: /"+label+" mobs limits <minimum> <maximum>"));
                return true;
            }
            try {
                int min = Integer.parseInt(args[2]), max = Integer.parseInt(args[3]);
                if (min < 1 || max > 100 || min > max)
                    throw new IllegalArgumentException("Limits must satisfy 1 <= minimum <= maximum <= 100.");
                plugin.getConfig().set("mobs.min-per-structure", min);
                plugin.getConfig().set("mobs.max-per-structure", max);
                plugin.saveConfig();
                sender.sendMessage(plugin.msg("&aGlobal mob count limits updated to "+min+"-"+max+"."));
            } catch (IllegalArgumentException ex) {
                sender.sendMessage(plugin.msg("&cInvalid limits: "+ex.getMessage()));
            }
            return true;
        }
        String structure = args[1];
        if (store.get(structure) == null) {
            sender.sendMessage(plugin.msg("&cUnknown structure. Use /"+label+" list."));
            return true;
        }
        String action = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : "list";
        try {
            switch (action) {
                case "list" -> {
                    var selected = plugin.mobSpawns().selected(structure);
                    sender.sendMessage(plugin.msg("&eMob profile for &f"+structure+"&e:"));
                    sender.sendMessage(plugin.msg(selected.isEmpty() ? "&cNo mobs selected; automatic mob spawning is disabled."
                            : "&aRandom selection from: &f"+String.join(", ", selected)));
                    sender.sendMessage(plugin.msg("&7Global count: "
                            + plugin.getConfig().getInt("mobs.min-per-structure", 5) + "-"
                            + plugin.getConfig().getInt("mobs.max-per-structure", 20)));
                }
                case "add", "remove" -> {
                    if (args.length < 4) {
                        sender.sendMessage(plugin.msg("&eUsage: /"+label+" mobs "+structure+" "+action+" <mob_type>"));
                        return true;
                    }
                    if (action.equals("add")) plugin.mobSpawns().add(structure, args[3]);
                    else plugin.mobSpawns().remove(structure, args[3]);
                    sender.sendMessage(plugin.msg("&aUpdated "+structure+" mob profile: "+action+" "+args[3]+"."));
                }
                case "clear" -> {
                    plugin.mobSpawns().clear(structure);
                    sender.sendMessage(plugin.msg("&aCleared mob selections for "+structure+"."));
                }
                default -> sender.sendMessage(plugin.msg("&eActions: list, add <mob>, remove <mob>, clear."));
            }
        } catch (IOException | IllegalArgumentException ex) {
            sender.sendMessage(plugin.msg("&cCould not update mob profile: "+ex.getMessage()));
        }
        return true;
    }

    private void lootCommand(Player player,String[] args,String label){
        if(args.length<2||(!args[1].equalsIgnoreCase("mark")&&!args[1].equalsIgnoreCase("unmark"))){
            player.sendMessage(plugin.msg("&eUsage: /"+label+" loot <mark|unmark>"));
            player.sendMessage(plugin.msg("&7Look at an empty chest, barrel or shulker box within 6 blocks."));
            return;
        }
        Block target=player.getTargetBlockExact(6);
        if(target==null||!(target.getState() instanceof Container container)){
            player.sendMessage(plugin.msg("&cLook directly at a chest, barrel or shulker box within 6 blocks."));
            return;
        }
        if(!LootRandomizer.isLootContainer(target.getType())) {
            player.sendMessage(plugin.msg("&cOnly chests, trapped chests, barrels and shulker boxes can be marked."));
            return;
        }
        var inventory=container.getInventory();
        if(args[1].equalsIgnoreCase("mark")){
            for(var item:inventory.getContents()){
                if(item!=null&&!item.getType().isAir()&&!LootRandomizer.isMarker(plugin,item)){
                    player.sendMessage(plugin.msg("&cThis container is not empty. Empty it before marking it as a SmartGen loot container."));
                    return;
                }
            }
            inventory.clear();
            inventory.setItem(0,LootRandomizer.createMarker(plugin));
            if(!container.update(true,false)){
                player.sendMessage(plugin.msg("&cCould not save the loot marker to this container."));
                return;
            }
            player.sendMessage(plugin.msg("&aMarked this container as a SmartGen random-loot container. Capture the structure to save it."));
        }else{
            boolean removed=false;
            for(int slot=0;slot<inventory.getSize();slot++){
                if(LootRandomizer.isMarker(plugin,inventory.getItem(slot))){
                    inventory.setItem(slot,null);
                    removed=true;
                }
            }
            if(!removed){
                player.sendMessage(plugin.msg("&cThis container is not marked as a SmartGen loot container."));
                return;
            }
            if(!container.update(true,false)){
                player.sendMessage(plugin.msg("&cCould not remove the loot marker."));
                return;
            }
            player.sendMessage(plugin.msg("&aRemoved the SmartGen loot marker."));
        }
    }

    private void help(CommandSender s){
        if(!s.hasPermission("vissmpgen.admin")){
            s.sendMessage(plugin.msg("&eSelection commands: &fpos1 <x> <y> <z>, pos2 <x> <y> <z>."));
            s.sendMessage(plugin.msg("&7Use the configured golden axe: left-click = pos1, right-click = pos2."));
            return;
        }
        s.sendMessage(plugin.msg("&eCommands: &fpos1/pos2, loot mark|unmark, mobs <structure> <list|add|remove|clear>, mobs limits <min> <max>, mobtypes, remove confirm (selected world blocks; undoable), mode <name> <SKY|LAND|UNDERGROUND>, copy <name> [confirm], capture <name> [confirm], import <filename[.schem]> [confirm], imports, random <name> <count>, test <name> [rotation] [mirror], spawn <name> [rotation] [mirror], paste <name> [rotation] [mirror], undo [1-5], tune <setting> <value> (mode SKY|LAND|UNDERGROUND), generate <name>, rarity <name> <weight>, biome <name> [<BIOME|all> <amount|off>], delete <name> confirm, list, info, status, stats [structure], chance <name> <0-1|default>, world <name> <world1,world2|all|default>, height <name> <minY> <maxY> OR height <name> default, spacing <name> <blocks|default>, rotation <name> <value|default>, retry, reload"));
        s.sendMessage(plugin.msg("&7Use the configured golden axe: left-click = pos1, right-click = pos2."));
    }
}