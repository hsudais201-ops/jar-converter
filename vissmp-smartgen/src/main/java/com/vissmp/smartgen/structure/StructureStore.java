package com.vissmp.smartgen.structure;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.selection.SelectionManager.Selection;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.sign.Side;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.Mirror;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

public final class StructureStore {
    public record BlockEntry(int x,int y,int z,String data,String inventory,String[] signLines) {}
    public record Structure(String name,int width,int height,int depth,List<BlockEntry> blocks,double rarity,Set<String> biomes) {}
    private final VisSMP plugin;
    private final Map<String,Structure> cache=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final File folder;
    public StructureStore(VisSMP plugin){this.plugin=plugin;folder=new File(plugin.getDataFolder(),"structures");loadAll();}
    public synchronized int count(){return cache.size();}
    public synchronized Collection<Structure> all(){return List.copyOf(cache.values());}
    public synchronized Structure get(String name){return cache.get(name);}
    public synchronized void setRarity(String name,double rarity) throws IOException {
        if(!Double.isFinite(rarity)||rarity<0||rarity>1000000) throw new IllegalArgumentException("Rarity must be between 0 and 1000000.");
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        File file=new File(folder,name.toLowerCase(Locale.ROOT)+".yml");
        YamlConfiguration y=YamlConfiguration.loadConfiguration(file); y.set("rarity",rarity); y.save(file);
        cache.put(old.name(),new Structure(old.name(),old.width(),old.height(),old.depth(),old.blocks(),rarity,old.biomes()));
    }
    public synchronized void setBiomes(String name,Set<String> biomes) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        File file=new File(folder,name.toLowerCase(Locale.ROOT)+".yml");
        YamlConfiguration y=YamlConfiguration.loadConfiguration(file); y.set("biomes",new ArrayList<>(biomes)); y.save(file);
        cache.put(old.name(),new Structure(old.name(),old.width(),old.height(),old.depth(),old.blocks(),old.rarity(),Set.copyOf(biomes)));
    }
    public synchronized void delete(String name) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        File file=new File(folder,name.toLowerCase(Locale.ROOT)+".yml");
        if(!file.delete())throw new IOException("Could not delete "+file.getName());
        cache.remove(old.name());
    }
    public synchronized boolean capture(String name, Selection s) throws IOException {
        if(!name.matches("[A-Za-z0-9_-]{1,32}")) throw new IllegalArgumentException("Use 1-32 letters, numbers, _ or -.");
        long volume=s.volume(), max=plugin.getConfig().getLong("selection.max-blocks",50000);
        if(volume>max) throw new IllegalArgumentException("Selection has "+volume+" blocks; limit is "+max+".");
        List<BlockEntry> entries=new ArrayList<>();
        World w=s.first().getWorld();
        for(int x=s.minX();x<=s.maxX();x++) for(int y=s.minY();y<=s.maxY();y++) for(int z=s.minZ();z<=s.maxZ();z++){
            Block b=w.getBlockAt(x,y,z); BlockState state=b.getState();
            String inv=null; String[] lines=null;
            if(state instanceof Container c) inv=encodeItems(c.getInventory().getContents());
            if(state instanceof Sign sign){lines=new String[8]; for(int i=0;i<4;i++){lines[i]=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(sign.getSide(Side.FRONT).line(i));lines[i+4]=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(sign.getSide(Side.BACK).line(i));}}
            entries.add(new BlockEntry(x-s.minX(),y-s.minY(),z-s.minZ(),b.getBlockData().getAsString(),inv,lines));
        }
        YamlConfiguration yml=new YamlConfiguration();
        yml.set("name",name); yml.set("width",s.maxX()-s.minX()+1); yml.set("height",s.maxY()-s.minY()+1); yml.set("depth",s.maxZ()-s.minZ()+1);
        yml.set("rarity",1.0); yml.set("biomes",List.of());
        List<Map<String,Object>> rows=new ArrayList<>();
        for(BlockEntry e:entries){Map<String,Object> m=new LinkedHashMap<>();m.put("x",e.x());m.put("y",e.y());m.put("z",e.z());m.put("data",e.data());if(e.inventory()!=null)m.put("inventory",e.inventory());if(e.signLines()!=null)m.put("sign",Arrays.asList(e.signLines()));rows.add(m);}
        yml.set("blocks",rows); File out=new File(folder,name.toLowerCase(Locale.ROOT)+".yml"); if(!folder.exists())Files.createDirectories(folder.toPath()); yml.save(out);
        Structure st=new Structure(name,s.maxX()-s.minX()+1,s.maxY()-s.minY()+1,s.maxZ()-s.minZ()+1,List.copyOf(entries),1.0,Set.of());cache.put(name,st);return true;
    }
    public synchronized void loadAll(){
        cache.clear(); if(!folder.exists())folder.mkdirs(); File[] files=folder.listFiles((d,n)->n.endsWith(".yml"));if(files==null)return;
        for(File f:files)try{
            YamlConfiguration y=YamlConfiguration.loadConfiguration(f);String name=y.getString("name",f.getName().replace(".yml",""));
            List<BlockEntry> entries=new ArrayList<>();
            for(Map<?,?> m:y.getMapList("blocks")){int[] p={(int)m.get("x"),(int)m.get("y"),(int)m.get("z")};List<String> sign=m.get("sign") instanceof List<?> l?l.stream().map(String::valueOf).toList():null;entries.add(new BlockEntry(p[0],p[1],p[2],String.valueOf(m.get("data")),m.get("inventory") instanceof String v?v:null,sign==null?null:sign.toArray(String[]::new)));}
            cache.put(name,new Structure(name,y.getInt("width"),y.getInt("height"),y.getInt("depth"),List.copyOf(entries),y.getDouble("rarity",1),new HashSet<>(y.getStringList("biomes"))));
        }catch(Exception ex){plugin.getLogger().warning("Could not load structure "+f.getName()+": "+ex.getMessage());}
    }
    public void paste(Structure s,Location origin,boolean clearAir){
        paste(s,origin,StructureRotation.NONE,Mirror.NONE,clearAir);
    }
    public void paste(Structure s,Location origin,StructureRotation rotation,Mirror mirror,boolean clearAir){
        World w=origin.getWorld(); if(w==null)throw new IllegalArgumentException("World is unavailable.");
        for(BlockEntry e:s.blocks()){
            if(clearAir==false && Bukkit.createBlockData(e.data()).getMaterial().isAir()) continue;
            int x=e.x(), z=e.z();
            if(mirror==Mirror.LEFT_RIGHT) z=s.depth()-1-z;
            else if(mirror==Mirror.FRONT_BACK) x=s.width()-1-x;
            int tx=x,tz=z;
            switch(rotation){
                case CLOCKWISE_90 -> {tx=s.depth()-1-z;tz=x;}
                case CLOCKWISE_180 -> {tx=s.width()-1-x;tz=s.depth()-1-z;}
                case COUNTERCLOCKWISE_90 -> {tx=z;tz=s.width()-1-x;}
                default -> {}
            }
            Block b=w.getBlockAt(origin.getBlockX()+tx,origin.getBlockY()+e.y(),origin.getBlockZ()+tz);
            try{
                org.bukkit.block.data.BlockData blockData=Bukkit.createBlockData(e.data());
                if(mirror!=Mirror.NONE) blockData.mirror(mirror);
                if(rotation!=StructureRotation.NONE) blockData.rotate(rotation);
                b.setBlockData(blockData,false);
            }catch(IllegalArgumentException ex){plugin.getLogger().warning("Skipped invalid block data in "+s.name()+": "+e.data());continue;}
            BlockState state=b.getState();
            if(e.inventory()!=null && state instanceof Container c)try{c.getInventory().setContents(decodeItems(e.inventory()));c.update(true,false);}catch(Exception ex){plugin.getLogger().warning("Could not restore container in "+s.name()+": "+ex.getMessage());}
            if(e.signLines()!=null && state instanceof Sign sign){for(int i=0;i<4;i++){sign.getSide(Side.FRONT).line(i,net.kyori.adventure.text.Component.text(e.signLines()[i]));sign.getSide(Side.BACK).line(i,net.kyori.adventure.text.Component.text(e.signLines()[i+4]));}sign.update(true,false);}
        }
    }
    private String encodeItems(ItemStack[] items)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();try(BukkitObjectOutputStream o=new BukkitObjectOutputStream(b)){o.writeObject(items);}return Base64.getEncoder().encodeToString(b.toByteArray());}
    private ItemStack[] decodeItems(String data)throws IOException,ClassNotFoundException{byte[] b=Base64.getDecoder().decode(data);try(BukkitObjectInputStream in=new BukkitObjectInputStream(new ByteArrayInputStream(b))){return (ItemStack[])in.readObject();}}
}