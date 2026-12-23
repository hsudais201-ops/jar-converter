package com.vissmp.smartgen.generation;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.structure.StructureStore;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.Mirror;
import org.bukkit.event.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class GenerationEngine implements Listener {
    private final VisSMP plugin; private final StructureStore store; private final Set<String> generated=new HashSet<>(); private final File ledger;
    private YamlConfiguration data;
    public GenerationEngine(VisSMP plugin,StructureStore store){this.plugin=plugin;this.store=store;ledger=new File(plugin.getDataFolder(),"generated.yml");data=YamlConfiguration.loadConfiguration(ledger);generated.addAll(data.getStringList("locations"));}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void onChunkLoad(ChunkLoadEvent event){
        if(!event.isNewChunk() || !plugin.getConfig().getBoolean("generation.enabled",true))return;
        Chunk chunk=event.getChunk(); World world=chunk.getWorld();
        if(!plugin.getConfig().getStringList("generation.worlds").isEmpty()&&!plugin.getConfig().getStringList("generation.worlds").contains(world.getName()))return;
        if(ThreadLocalRandom.current().nextDouble()>=plugin.getConfig().getDouble("generation.chance-per-chunk",0.015))return;
        Bukkit.getScheduler().runTask(plugin,()->tryGenerate(chunk));
    }
    public void tryGenerate(Chunk chunk){
        if(!plugin.isEnabled())return;
        String key=key(chunk.getWorld(),chunk.getX(),chunk.getZ()); if(generated.contains(key))return;
        List<StructureStore.Structure> candidates=new ArrayList<>();
        for(var s:store.all()) if(s.rarity()>0)candidates.add(s);
        if(candidates.isEmpty())return;
        Location spawn=chunk.getWorld().getSpawnLocation(); int x=(chunk.getX()<<4)+ThreadLocalRandom.current().nextInt(16),z=(chunk.getZ()<<4)+ThreadLocalRandom.current().nextInt(16);
        int y=chunk.getWorld().getHighestBlockYAt(x,z)+1; Location at=new Location(chunk.getWorld(),x,y,z);
        double distance=at.distance(spawn); if(distance<plugin.getConfig().getDouble("generation.min-distance-from-spawn",500)||distance>plugin.getConfig().getDouble("generation.max-distance-from-spawn",10000))return;
        if(tooClose(at))return;
        StructureStore.Structure s=weighted(candidates); if(s==null)return;
        try{
            if(!s.biomes().isEmpty()&&!s.biomes().contains(chunk.getWorld().getBiome(x,y-1,z).name()))return;
            if(!terrainOkay(at,s))return;
            if(!spaceOkay(at,s))return;
            StructureRotation rotation=chooseRotation();
            Mirror mirror=plugin.getConfig().getBoolean("generation.random-mirror",false)
                    ? (ThreadLocalRandom.current().nextBoolean()?Mirror.LEFT_RIGHT:Mirror.FRONT_BACK) : Mirror.NONE;
            store.paste(s,at,rotation,mirror,false);generated.add(key);save();
            plugin.getLogger().info("Generated "+s.name()+" at "+chunk.getWorld().getName()+" "+x+" "+y+" "+z);
        }catch(Exception ex){plugin.getLogger().warning("SmartGen placement failed: "+ex.getMessage());}
    }
    private StructureRotation chooseRotation(){
        String setting=plugin.getConfig().getString("generation.rotation","RANDOM");
        if(setting==null||setting.equalsIgnoreCase("RANDOM")){
            StructureRotation[] values={StructureRotation.NONE,StructureRotation.CLOCKWISE_90,StructureRotation.CLOCKWISE_180,StructureRotation.COUNTERCLOCKWISE_90};
            return values[ThreadLocalRandom.current().nextInt(values.length)];
        }
        try{return StructureRotation.valueOf(setting.toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException ex){plugin.getLogger().warning("Invalid generation.rotation '"+setting+"'; using NONE.");return StructureRotation.NONE;}
    }
    private StructureStore.Structure weighted(List<StructureStore.Structure> list){
        double total=list.stream().mapToDouble(StructureStore.Structure::rarity).sum();if(total<=0)return null;
        double roll=ThreadLocalRandom.current().nextDouble(total);
        for(var s:list){roll-=s.rarity();if(roll<=0)return s;}return list.get(list.size()-1);
    }
    private boolean tooClose(Location at){
        double min=plugin.getConfig().getDouble("generation.min-spacing",300);if(min<=0)return false;
        for(String k:generated){String[] p=k.split(":");if(p.length!=4||!p[0].equals(at.getWorld().getName()))continue;try{double dx=(Double.parseDouble(p[1])*16.0+8.0)-at.getX(),dz=(Double.parseDouble(p[2])*16.0+8.0)-at.getZ();if(dx*dx+dz*dz<min*min)return true;}catch(NumberFormatException ignored){}}
        return false;
    }
    private boolean terrainOkay(Location at,StructureStore.Structure s){
        int max=plugin.getConfig().getInt("generation.max-terrain-delta",4),minY=Integer.MAX_VALUE,maxY=Integer.MIN_VALUE;
        for(int x=0;x<s.width();x++)for(int z=0;z<s.depth();z++){int h=at.getWorld().getHighestBlockYAt(at.getBlockX()+x,at.getBlockZ()+z);minY=Math.min(minY,h);maxY=Math.max(maxY,h);}
        return maxY-minY<=max;
    }
    private boolean spaceOkay(Location at,StructureStore.Structure s){
        World w=at.getWorld();
        for(var e:s.blocks()){
            Material m;try{m=Bukkit.createBlockData(e.data()).getMaterial();}catch(Exception ex){return false;}
            if(m.isAir())continue;
            var target=w.getBlockAt(at.getBlockX()+e.x(),at.getBlockY()+e.y(),at.getBlockZ()+e.z());
            if(plugin.getConfig().getBoolean("generation.avoid-water",true)&&(target.isLiquid()||target.getType()==Material.WATER))return false;
            if(plugin.getConfig().getBoolean("generation.avoid-lava",true)&&target.getType()==Material.LAVA)return false;
            if(plugin.getConfig().getBoolean("generation.avoid-existing-blocks",true)&&!target.isEmpty()&&!target.isReplaceable())return false;
        }return true;
    }
    private String key(World w,int cx,int cz){return w.getName()+":"+cx+":"+cz+":0";}
    private void save(){data.set("locations",new ArrayList<>(generated));try{data.save(ledger);}catch(IOException e){plugin.getLogger().severe("Could not save generation ledger: "+e.getMessage());}}
    public void flush(){save();}
    public void reloadLedger(){data=YamlConfiguration.loadConfiguration(ledger);generated.clear();generated.addAll(data.getStringList("locations"));}
    public int generatedCount(){return generated.size();}
}