package com.vissmp.smartgen.structure;

import com.vissmp.smartgen.VisSMP;
import com.vissmp.smartgen.loot.LootRandomizer;
import com.vissmp.smartgen.selection.SelectionManager.Selection;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.block.sign.Side;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.Mirror;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class StructureStore {
    public record BlockEntry(int x,int y,int z,String data,String inventory,String[] signLines) {}
    public record EntityEntry(String type,double x,double y,double z,float yaw,float pitch,
            String customName,boolean customNameVisible,boolean invulnerable,boolean gravity,
            boolean small,boolean arms,boolean basePlate,String facing,String itemRotation,String itemData,String mobData) {}
    public record Structure(String name,int width,int height,int depth,List<BlockEntry> blocks,
            List<EntityEntry> entities,double rarity,Set<String> biomes) {}
    private final VisSMP plugin;
    private final Map<String,Structure> cache=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,String> placementModes=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,Double> spacingOverrides=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,Double> chanceOverrides=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,String> rotationOverrides=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,Set<String>> worldOverrides=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,com.vissmp.smartgen.generation.StructureGenerationOverrides.HeightRange> heightOverrides=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,Map<String,Integer>> biomeLimits=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final File biomeLimitsFile;
    private final File folder;
    public StructureStore(VisSMP plugin){this.plugin=plugin;folder=new File(plugin.getDataFolder(),"structures");biomeLimitsFile=new File(plugin.getDataFolder(),"biome-limits.yml");try{Files.createDirectories(new File(plugin.getDataFolder(),"schematics").toPath());}catch(IOException ex){plugin.getLogger().warning("Could not create schematics folder: "+ex.getMessage());}loadAll();}
    public synchronized int count(){return cache.size();}
    public synchronized Collection<Structure> all(){return List.copyOf(cache.values());}
    public synchronized Structure get(String name){return cache.get(name);}
    /** Returns the per-structure mode, or null when it inherits the global default. */
    public synchronized String placementMode(String name){return placementModes.get(name);}
    public synchronized void setPlacementMode(String name,String mode) throws IOException {
        if(mode==null) throw new IllegalArgumentException("Mode is required.");
        String normalized=mode.trim().toUpperCase(Locale.ROOT);
        try { com.vissmp.smartgen.generation.PlacementModeCalculator.Mode.valueOf(normalized); }
        catch(IllegalArgumentException ex){throw new IllegalArgumentException("Mode must be SKY, LAND or UNDERGROUND.");}
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file);
        y.set("placement-mode",normalized);
        saveAtomically(y,file);
        placementModes.put(old.name(),normalized);
    }
    /** Returns a per-structure natural-generation chance override, or null to inherit normal candidate behavior. */
    public synchronized Double chanceOverride(String name){return chanceOverrides.get(name);}
    public synchronized void setChanceOverride(String name,Double chance) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        if(chance!=null)com.vissmp.smartgen.generation.StructureGenerationOverrides.chance(chance);
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file);
        y.set("generation.chance",chance);
        saveAtomically(y,file);
        if(chance==null)chanceOverrides.remove(old.name());else chanceOverrides.put(old.name(),chance);
    }

    /** Null inherits the global world policy; an empty set means all globally allowed worlds. */
    public synchronized Set<String> worldsOverride(String name){return worldOverrides.get(name);}
    public synchronized void setWorldsOverride(String name,Set<String> worlds) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        Set<String> normalized=worlds==null?null:com.vissmp.smartgen.generation.StructureGenerationOverrides.worlds(worlds);
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file);
        y.set("generation.worlds",normalized==null?null:new ArrayList<>(normalized));
        saveAtomically(y,file);
        if(normalized==null)worldOverrides.remove(old.name());else worldOverrides.put(old.name(),normalized);
    }
    public synchronized com.vissmp.smartgen.generation.StructureGenerationOverrides.HeightRange heightOverride(String name){return heightOverrides.get(name);}
    public synchronized void setHeightOverride(String name,com.vissmp.smartgen.generation.StructureGenerationOverrides.HeightRange range) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file);
        y.set("generation.min-y",range==null?null:range.minY());
        y.set("generation.max-y",range==null?null:range.maxY());
        saveAtomically(y,file);
        if(range==null)heightOverrides.remove(old.name());else heightOverrides.put(old.name(),range);
    }

    /** Returns a per-structure spacing override, or null to inherit the global value. */
    public synchronized Double spacingOverride(String name){return spacingOverrides.get(name);}
    public synchronized String rotationOverride(String name){return rotationOverrides.get(name);}
    public synchronized void setSpacingOverride(String name,Double spacing) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        if(spacing!=null)com.vissmp.smartgen.generation.StructureGenerationOverrides.spacing(spacing);
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file);
        y.set("generation.min-spacing",spacing);
        saveAtomically(y,file);
        if(spacing==null)spacingOverrides.remove(old.name());else spacingOverrides.put(old.name(),spacing);
    }
    public synchronized void setRotationOverride(String name,String rotation) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        String normalized=rotation==null?null:com.vissmp.smartgen.generation.StructureGenerationOverrides.rotation(rotation);
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file);
        y.set("generation.rotation",normalized);
        saveAtomically(y,file);
        if(normalized==null)rotationOverrides.remove(old.name());else rotationOverrides.put(old.name(),normalized);
    }
    public synchronized void setRarity(String name,double rarity) throws IOException {
        if(!Double.isFinite(rarity)||rarity<0||rarity>1000000) throw new IllegalArgumentException("Rarity must be between 0 and 1000000.");
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file); y.set("rarity",rarity); saveAtomically(y,file);
        cache.put(old.name(),new Structure(old.name(),old.width(),old.height(),old.depth(),old.blocks(),old.entities(),rarity,old.biomes()));
    }
    public synchronized void setBiomes(String name,Set<String> biomes) throws IOException {
        Structure old=cache.get(name); if(old==null)throw new IllegalArgumentException("Unknown structure.");
        Set<String> normalized=normalizeBiomes(biomes);
        File file=StructureFileResolver.resolve(folder,name);
        YamlConfiguration y=loadStructureForUpdate(old,file); y.set("biomes",new ArrayList<>(normalized)); saveAtomically(y,file);
        cache.put(old.name(),new Structure(old.name(),old.width(),old.height(),old.depth(),old.blocks(),old.entities(),old.rarity(),normalized));
    }

    private static YamlConfiguration loadStructureForUpdate(Structure structure,File file) throws IOException {
        if(!file.isFile())throw new IOException("Structure file is missing; recapture or reload the structure before editing it.");
        YamlConfiguration yaml=new YamlConfiguration();
        try { yaml.load(file); }
        catch(org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new IOException("Structure YAML is invalid; refusing to overwrite it.",ex);
        }
        String storedName=yaml.getString("name",structure.name());
        if(!storedName.equalsIgnoreCase(structure.name())||!yaml.contains("width")
                ||!yaml.contains("height")||!yaml.contains("depth")||yaml.getList("blocks")==null)
            throw new IOException("Structure YAML is incomplete or does not match the loaded structure; refusing to overwrite it.");
        return yaml;
    }

    static Set<String> normalizeBiomes(Collection<String> biomes) {
        return normalizeBiomes(biomes, StructureStore::isKnownBiome);
    }

    static Set<String> normalizeBiomes(Collection<String> biomes,
                                       java.util.function.Predicate<String> knownBiome) {
        if(biomes==null)throw new IllegalArgumentException("Biome list is required.");
        if(knownBiome==null)throw new IllegalArgumentException("Biome validator is required.");
        Set<String> normalized=new TreeSet<>();
        for(String raw:biomes) {
            if(raw==null||raw.isBlank())throw new IllegalArgumentException("Biome names cannot be blank.");
            String name=raw.trim().toUpperCase(Locale.ROOT);
            if(!knownBiome.test(name))throw new IllegalArgumentException("Unknown biome: "+raw);
            normalized.add(name);
        }
        return Collections.unmodifiableSet(normalized);
    }
    /** Returns a configured successful natural-generation cap for one biome, or null when unlimited. */
    public synchronized Integer biomeLimit(String name,String biome){
        Map<String,Integer> limits=biomeLimits.get(name);
        return limits==null?null:limits.get(normalizeBiome(biome));
    }
    public synchronized Map<String,Integer> biomeLimits(String name){
        Map<String,Integer> limits=biomeLimits.get(name);
        return limits==null?Map.of():Collections.unmodifiableMap(new TreeMap<>(limits));
    }
    public synchronized void setBiomeLimit(String name,String biome,Integer amount) throws IOException {
        Structure structure=cache.get(name);
        if(structure==null)throw new IllegalArgumentException("Unknown structure.");
        String normalized=normalizeBiome(biome);
        if(!normalized.equals("*")) {
            try { Biome.valueOf(normalized); }
            catch(IllegalArgumentException ex){throw new IllegalArgumentException("Unknown biome: "+normalized);}
        }
        if(amount!=null&&(amount<1||amount>1000000))
            throw new IllegalArgumentException("Biome amount must be between 1 and 1000000.");
        Map<String,Integer> current=biomeLimits.get(structure.name());
        Map<String,Integer> previous=current==null?null:new TreeMap<>(current);
        Map<String,Integer> limits=biomeLimits.computeIfAbsent(structure.name(),ignored->new TreeMap<>());
        if(amount==null)limits.remove(normalized);else limits.put(normalized,amount);
        if(limits.isEmpty())biomeLimits.remove(structure.name());
        try {
            saveBiomeLimits();
        } catch(IOException ex) {
            if(previous==null)biomeLimits.remove(structure.name());
            else biomeLimits.put(structure.name(),previous);
            throw ex;
        }
    }
    private void saveBiomeLimits() throws IOException {
        YamlConfiguration y=new YamlConfiguration();
        for(var entry:biomeLimits.entrySet())for(var limit:entry.getValue().entrySet())
            y.set("limits."+entry.getKey()+"."+limit.getKey(),limit.getValue());
        Files.createDirectories(biomeLimitsFile.getParentFile().toPath());
        File temporary=File.createTempFile("biome-limits-",".yml.tmp",biomeLimitsFile.getParentFile());
        try {
            Files.writeString(temporary.toPath(),y.saveToString(),StandardCharsets.UTF_8);
            try { Files.move(temporary.toPath(),biomeLimitsFile.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(temporary.toPath(),biomeLimitsFile.toPath(),StandardCopyOption.REPLACE_EXISTING);}
        } finally { Files.deleteIfExists(temporary.toPath()); }
    }
    private void loadBiomeLimits(){
        biomeLimits.clear();
        YamlConfiguration y=YamlConfiguration.loadConfiguration(biomeLimitsFile);
        var root=y.getConfigurationSection("limits");
        if(root==null)return;
        for(String structure:root.getKeys(false)){
            var section=root.getConfigurationSection(structure);
            Structure loaded=cache.get(structure);
            if(section==null||loaded==null)continue;
            Map<String,Integer> limits=new TreeMap<>();
            for(String biome:section.getKeys(false)){
                try {
                    int amount=section.getInt(biome,-1);
                    String normalized=normalizeBiome(biome);
                    if(amount>=1&&amount<=1000000
                            &&(normalized.equals("*")||isKnownBiome(normalized))) {
                        limits.put(normalized,amount);
                    } else {
                        plugin.getLogger().warning("Ignoring invalid biome limit for "
                                +loaded.name()+" / "+biome+" in biome-limits.yml.");
                    }
                } catch(IllegalArgumentException ex) {
                    // One malformed key must not prevent every other structure's limits
                    // from loading or stop the plugin from enabling.
                    plugin.getLogger().warning("Ignoring malformed biome limit for "
                            +loaded.name()+" / "+biome+" in biome-limits.yml: "+ex.getMessage());
                }
            }
            if(!limits.isEmpty())biomeLimits.put(loaded.name(),limits);
        }
    }
    private static boolean isKnownBiome(String biome){
        try{Biome.valueOf(biome);return true;}catch(IllegalArgumentException ex){return false;}
    }
    private static String normalizeBiome(String biome){
        if(biome==null||biome.isBlank())throw new IllegalArgumentException("Biome is required.");
        String value=biome.trim().toUpperCase(Locale.ROOT);
        return value.equals("ALL")?"*":value;
    }

    public synchronized void delete(String name) throws IOException {
        Structure old=cache.get(name);
        if(old==null)throw new IllegalArgumentException("Unknown structure.");
        File file=StructureFileResolver.resolve(folder,name);
        File schematicsFolder=new File(plugin.getDataFolder(),"schematics");
        File source=SchematicFileResolver.resolve(schematicsFolder,name);
        File marker=new File(schematicsFolder,name.toLowerCase(Locale.ROOT)+".disabled");
        boolean createdMarker=false;
        if(source!=null&&!marker.exists()) {
            Files.writeString(marker.toPath(),"Suppressed by /vissmpgen delete on "
                    +java.time.Instant.now()+System.lineSeparator(),StandardCharsets.UTF_8);
            createdMarker=true;
        }

        // Persist the limit removal before deleting the structure file. If either
        // operation fails, restore the in-memory limits and keep the old structure.
        Map<String,Integer> previousLimits=biomeLimits.remove(old.name());
        if(previousLimits!=null)previousLimits=new TreeMap<>(previousLimits);
        try {
            saveBiomeLimits();
            Files.delete(file.toPath());
        } catch(IOException failure) {
            if(previousLimits!=null)biomeLimits.put(old.name(),previousLimits);
            try {
                saveBiomeLimits();
            } catch(IOException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            if(createdMarker) {
                try { Files.deleteIfExists(marker.toPath()); }
                catch(IOException markerFailure) { failure.addSuppressed(markerFailure); }
            }
            throw failure;
        }
        cache.remove(old.name());
        placementModes.remove(old.name());
        spacingOverrides.remove(old.name());
        chanceOverrides.remove(old.name());
        rotationOverrides.remove(old.name());
        worldOverrides.remove(old.name());
        heightOverrides.remove(old.name());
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
            if(state instanceof Chest chest) inv=encodeItems(LootRandomizer.prepareForCapture(plugin,b.getType(),chest.getBlockInventory().getContents()));
            else if(state instanceof Container c) inv=encodeItems(LootRandomizer.prepareForCapture(plugin,b.getType(),c.getInventory().getContents()));
            if(state instanceof Sign sign){lines=new String[8]; for(int i=0;i<4;i++){lines[i]=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(sign.getSide(Side.FRONT).line(i));lines[i+4]=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(sign.getSide(Side.BACK).line(i));}}
            entries.add(new BlockEntry(x-s.minX(),y-s.minY(),z-s.minZ(),b.getBlockData().getAsString(),inv,lines));
        }
        int width=s.maxX()-s.minX()+1,height=s.maxY()-s.minY()+1,depth=s.maxZ()-s.minZ()+1;
        List<EntityEntry> entities=new ArrayList<>();
        Location corner=new Location(w,s.minX()+width/2.0,s.minY()+height/2.0,s.minZ()+depth/2.0);
        for(org.bukkit.entity.Entity entity:w.getNearbyEntities(corner,width,height,depth)){
            Location at=entity.getLocation();
            double rx=at.getX()-s.minX(),ry=at.getY()-s.minY(),rz=at.getZ()-s.minZ();
            if(!StructureDataValidator.isEntityWithinBounds(rx,ry,rz,width,height,depth))continue;
            if(entity instanceof ArmorStand stand){
                var equipment=stand.getEquipment();
                entities.add(new EntityEntry("ARMOR_STAND",rx,ry,rz,at.getYaw(),at.getPitch(),
                    stand.getCustomName(),stand.isCustomNameVisible(),stand.isInvulnerable(),stand.hasGravity(),
                    stand.isSmall(),stand.hasArms(),stand.hasBasePlate(),null,null,
                    encodeItems(new ItemStack[]{equipment.getHelmet(),equipment.getChestplate(),equipment.getLeggings(),
                        equipment.getBoots(),equipment.getItemInMainHand(),equipment.getItemInOffHand()}),null));
            }else if(entity instanceof ItemFrame frame){
                String type=entity instanceof GlowItemFrame?"GLOW_ITEM_FRAME":"ITEM_FRAME";
                entities.add(new EntityEntry(type,rx,ry,rz,at.getYaw(),at.getPitch(),null,false,
                    frame.isInvulnerable(),frame.hasGravity(),false,false,false,frame.getFacing().name(),
                    frame.getRotation().name(),encodeItems(new ItemStack[]{frame.getItem()}),null));
            }else if(entity instanceof Painting painting){
                entities.add(new EntityEntry("PAINTING",rx,ry,rz,at.getYaw(),at.getPitch(),null,false,
                    painting.isInvulnerable(),painting.hasGravity(),false,false,false,
                    painting.getFacing().name(),painting.getArt().name(),null,null));
            }else if(entity instanceof LivingEntity living
                    && !(entity instanceof ArmorStand)
                    && isSupportedEntityType(entity.getType().name())){
                EntityEquipment equipment=living.getEquipment();
                ItemStack[] gear=equipment==null?new ItemStack[0]:new ItemStack[]{
                    equipment.getHelmet(),equipment.getChestplate(),equipment.getLeggings(),
                    equipment.getBoots(),equipment.getItemInMainHand(),equipment.getItemInOffHand()};
                boolean hasAi=!(living instanceof Mob mob)||mob.hasAI();
                boolean persistent=living.isPersistent();
                entities.add(new EntityEntry(entity.getType().name(),rx,ry,rz,at.getYaw(),at.getPitch(),
                    living.getCustomName(),living.isCustomNameVisible(),living.isInvulnerable(),living.hasGravity(),
                    living.isSilent(),hasAi,persistent,null,null,encodeItems(gear),encodeMobData(living)));
            }
        }
        if(entities.size()>10000)throw new IllegalArgumentException("Selection contains too many supported entities.");
        StructureDataValidator.validate(name,width,height,depth,entries,1.0,Set.of());
        Structure previous=cache.get(name);
        double rarity=previous==null?1.0:previous.rarity();
        Set<String> biomes=previous==null?Set.of():previous.biomes();
        String placementMode=previous==null?null:placementModes.get(previous.name());
        YamlConfiguration yml=new YamlConfiguration();
        yml.set("name",name); yml.set("width",width); yml.set("height",height); yml.set("depth",depth);
        yml.set("rarity",rarity); yml.set("biomes",new ArrayList<>(biomes));
        if(placementMode!=null)yml.set("placement-mode",placementMode);
        List<Map<String,Object>> rows=new ArrayList<>();
        for(BlockEntry e:entries){Map<String,Object> m=new LinkedHashMap<>();m.put("x",e.x());m.put("y",e.y());m.put("z",e.z());m.put("data",e.data());if(e.inventory()!=null)m.put("inventory",e.inventory());if(e.signLines()!=null)m.put("sign",Arrays.asList(e.signLines()));rows.add(m);}
        yml.set("blocks",rows);
        List<Map<String,Object>> entityRows=new ArrayList<>();
        for(EntityEntry e:entities){Map<String,Object> m=new LinkedHashMap<>();
            m.put("type",e.type());m.put("x",e.x());m.put("y",e.y());m.put("z",e.z());
            m.put("yaw",e.yaw());m.put("pitch",e.pitch());m.put("customName",e.customName());
            m.put("customNameVisible",e.customNameVisible());m.put("invulnerable",e.invulnerable());
            m.put("gravity",e.gravity());m.put("small",e.small());m.put("arms",e.arms());m.put("basePlate",e.basePlate());
            m.put("facing",e.facing());m.put("itemRotation",e.itemRotation());m.put("itemData",e.itemData());m.put("mobData",e.mobData());entityRows.add(m);}
        yml.set("entities",entityRows); File out=StructureFileResolver.resolve(folder,name); if(!folder.exists())Files.createDirectories(folder.toPath()); saveAtomically(yml,out);
        Structure st=new Structure(name,width,height,depth,List.copyOf(entries),List.copyOf(entities),rarity,Set.copyOf(biomes));cache.put(name,st);
        if(placementMode!=null)placementModes.put(name,placementMode);
        return true;
    }

    static BlockEntry importedEntry(BlockEntry entry, String inventory) {
        return new BlockEntry(entry.x(), entry.y(), entry.z(), entry.data(), inventory,
                entry.signLines() == null ? null : entry.signLines().clone());
    }

    /** Imports a Sponge .schem file into SmartGen's native YAML structure store. */
    public synchronized Structure importSchematic(String name) throws IOException {
        if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".schem"))
            name = name.substring(0, name.length() - 6);
        if (name == null || !name.matches("[A-Za-z0-9_-]{1,32}"))
            throw new IllegalArgumentException("Use a schematic name with 1-32 letters, numbers, _ or - (optional .schem extension).");
        File schematicsFolder = new File(plugin.getDataFolder(), "schematics");
        Files.createDirectories(schematicsFolder.toPath());
        File source = SchematicFileResolver.resolve(schematicsFolder,name);
        if (source==null) throw new FileNotFoundException("Missing "+name+".schem in plugins/VisSMP-SmartGen/schematics/.");
        long maxBlocks = plugin.getConfig().getLong("selection.max-blocks", 50000);
        SpongeSchematicReader.Parsed parsed = SpongeSchematicReader.read(source, maxBlocks);
        StructureDataValidator.validate(name, parsed.width(), parsed.height(), parsed.length(),
                parsed.blocks(), 1.0, Set.of());
        Structure previous = cache.get(name);
        double rarity = previous == null ? 1.0 : previous.rarity();
        Set<String> biomes = previous == null ? Set.of() : previous.biomes();
        String placementMode = previous == null ? null : placementModes.get(previous.name());
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("name", name);
        yaml.set("width", parsed.width());
        yaml.set("height", parsed.height());
        yaml.set("depth", parsed.length());
        yaml.set("rarity", rarity);
        yaml.set("biomes", new ArrayList<>(biomes));
        if (placementMode != null) yaml.set("placement-mode", placementMode);
        List<Map<String,Object>> rows = new ArrayList<>(parsed.blocks().size());
        List<BlockEntry> importedBlocks = new ArrayList<>(parsed.blocks().size());
        for (BlockEntry entry : parsed.blocks()) {
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("x", entry.x()); row.put("y", entry.y()); row.put("z", entry.z());
            row.put("data", entry.data());
            String inventory = entry.inventory();
            Material material = Bukkit.createBlockData(entry.data()).getMaterial();
            if (plugin.getConfig().getBoolean("loot.auto-detect", true)
                    && LootRandomizer.isLootContainer(material)) {
                ItemStack[] contents;
                try {
                    contents = inventory == null ? new ItemStack[27] : decodeItems(inventory);
                } catch (ClassNotFoundException ex) {
                    throw new IOException("Could not decode imported container inventory.", ex);
                }
                inventory = encodeItems(LootRandomizer.prepareForCapture(plugin, material, contents));
            }
            if(inventory!=null) row.put("inventory",inventory);
            if(entry.signLines()!=null) row.put("sign",Arrays.asList(entry.signLines()));
            rows.add(row);
            importedBlocks.add(importedEntry(entry, inventory));
        }
        yaml.set("blocks", rows);
        yaml.set("entities", List.of());
        if (!folder.exists()) Files.createDirectories(folder.toPath());
        File destination = StructureFileResolver.resolve(folder, name);
        saveAtomically(yaml, destination);
        Structure imported = new Structure(name, parsed.width(), parsed.height(), parsed.length(),
                List.copyOf(importedBlocks), List.of(), rarity, Set.copyOf(biomes));
        cache.put(name, imported);
        if (placementMode != null) placementModes.put(name, placementMode);
        Files.deleteIfExists(new File(schematicsFolder,name.toLowerCase(Locale.ROOT)+".disabled").toPath());
        return imported;
    }

    /** Lists safe, importable Sponge schematic filenames without extensions. */
    public synchronized List<String> availableSchematics() throws IOException {
        File schematicsFolder = new File(plugin.getDataFolder(), "schematics");
        Files.createDirectories(schematicsFolder.toPath());
        File[] files = schematicsFolder.listFiles((dir, file) ->
                file.toLowerCase(Locale.ROOT).endsWith(".schem") && new File(dir, file).isFile());
        if (files == null) return List.of();
        return Arrays.stream(files).map(file -> file.getName().substring(0, file.getName().length() - 6))
                .filter(name -> name.matches("[A-Za-z0-9_-]{1,32}"))
                .collect(java.util.stream.Collectors.toCollection(() -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER)))
                .stream().toList();
    }

    public synchronized void loadAll(){
        cache.clear();
        placementModes.clear();
        spacingOverrides.clear();
        chanceOverrides.clear();
        rotationOverrides.clear();
        worldOverrides.clear();
        heightOverrides.clear();
        try { Files.createDirectories(folder.toPath()); }
        catch(IOException ex){plugin.getLogger().severe("Could not create structures directory: "+ex.getMessage());return;}
        File[] files=folder.listFiles((d,n)->n.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if(files==null) files=new File[0];
        for(File f:files)try{
            String fileName=f.getName();
            String fallback=fileName.substring(0,fileName.length()-4);
            File safe=StructureFileResolver.resolve(folder,fallback);
            if(!safe.getCanonicalFile().equals(f.getCanonicalFile())) throw new IllegalArgumentException("Structure file path is not canonical.");
            if(Files.size(f.toPath())>64L*1024*1024)
                throw new IllegalArgumentException("Structure file exceeds the 64 MiB safety limit.");
            YamlConfiguration y=YamlConfiguration.loadConfiguration(f);
            String name=y.getString("name",fallback);
            StructureFileResolver.validateStoredName(fallback,name);
            int width=requiredInt(y,"width"),height=requiredInt(y,"height"),depth=requiredInt(y,"depth");
            double rarity=y.getDouble("rarity",1.0);
            String savedMode=y.getString("placement-mode");
            if(y.contains("generation.chance")) {
                try { chanceOverrides.put(name,com.vissmp.smartgen.generation.StructureGenerationOverrides.chance(y.getDouble("generation.chance"))); }
                catch(IllegalArgumentException ex) { plugin.getLogger().warning("Ignoring invalid generation chance override for "+name+": "+ex.getMessage()); }
            }
            if(y.contains("generation.min-spacing")) {
                try { spacingOverrides.put(name,com.vissmp.smartgen.generation.StructureGenerationOverrides.spacing(y.getDouble("generation.min-spacing"))); }
                catch(IllegalArgumentException ex) { plugin.getLogger().warning("Ignoring invalid spacing override for "+name+": "+ex.getMessage()); }
            }
            if(y.contains("generation.worlds")) {
                try {
                    List<String> savedWorlds=y.getStringList("generation.worlds");
                    worldOverrides.put(name,com.vissmp.smartgen.generation.StructureGenerationOverrides.worlds(new TreeSet<>(savedWorlds)));
                } catch(IllegalArgumentException ex) { plugin.getLogger().warning("Ignoring invalid world override for "+name+": "+ex.getMessage()); }
            }
            if(y.contains("generation.min-y") || y.contains("generation.max-y")) {
                try {
                    if(!y.contains("generation.min-y") || !y.contains("generation.max-y")) throw new IllegalArgumentException("Both min-y and max-y are required.");
                    heightOverrides.put(name,new com.vissmp.smartgen.generation.StructureGenerationOverrides.HeightRange(
                            y.getInt("generation.min-y"),y.getInt("generation.max-y")));
                } catch(IllegalArgumentException ex) { plugin.getLogger().warning("Ignoring invalid height override for "+name+": "+ex.getMessage()); }
            }
            String savedRotation=y.getString("generation.rotation");
            if(savedRotation!=null) {
                try { rotationOverrides.put(name,com.vissmp.smartgen.generation.StructureGenerationOverrides.rotation(savedRotation)); }
                catch(IllegalArgumentException ex) { plugin.getLogger().warning("Ignoring invalid rotation override for "+name+": "+ex.getMessage()); }
            }
            if(savedMode!=null){
                savedMode=savedMode.trim().toUpperCase(Locale.ROOT);
                try { com.vissmp.smartgen.generation.PlacementModeCalculator.Mode.valueOf(savedMode); }
                catch(IllegalArgumentException ex){throw new IllegalArgumentException("Invalid placement-mode: "+savedMode);}
            }
            List<?> rawBlocks=y.getList("blocks");
            if(rawBlocks==null||rawBlocks.size()>100000)throw new IllegalArgumentException("Missing or excessive block list.");
            List<BlockEntry> entries=new ArrayList<>(rawBlocks.size());
            for(Object raw:rawBlocks){
                if(!(raw instanceof Map<?,?> m))throw new IllegalArgumentException("Invalid block entry.");
                int x=requiredInt(m,"x"),by=requiredInt(m,"y"),z=requiredInt(m,"z");
                Object data=m.get("data");
                if(!(data instanceof String blockData))throw new IllegalArgumentException("Missing block data.");
                try { Bukkit.createBlockData(blockData); }
                catch(IllegalArgumentException ex) { throw new IllegalArgumentException("Invalid block data at "+x+","+by+","+z,ex); }
                String inventory=m.get("inventory") instanceof String v?v:null;
                String[] sign=null;
                if(m.containsKey("sign")){
                    if(!(m.get("sign") instanceof List<?> lines))throw new IllegalArgumentException("Invalid sign data.");
                    sign=lines.stream().map(v->v instanceof String s?s:null).toArray(String[]::new);
                }
                entries.add(new BlockEntry(x,by,z,blockData,inventory,sign));
            }
            Set<String> biomes=normalizeBiomes(y.getStringList("biomes"));
            StructureDataValidator.validate(name,width,height,depth,entries,rarity,biomes);
            List<EntityEntry> entities=new ArrayList<>();
            List<?> rawEntities=y.getList("entities",List.of());
            if(rawEntities.size()>10000)throw new IllegalArgumentException("Excessive entity count.");
            for(Object raw:rawEntities){
                if(!(raw instanceof Map<?,?> m))throw new IllegalArgumentException("Invalid entity entry.");
                String type=String.valueOf(m.get("type"));
                if(!isSupportedEntityType(type))
                    throw new IllegalArgumentException("Unsupported entity type: "+type);
                double ex=requiredDouble(m,"x"),ey=requiredDouble(m,"y"),ez=requiredDouble(m,"z");
                float yaw=(float)requiredDouble(m,"yaw"),pitch=(float)requiredDouble(m,"pitch");
                if(ex<0||ex>=width||ey<0||ey>=height||ez<0||ez>=depth
                        ||!Float.isFinite(yaw)||!Float.isFinite(pitch)||pitch < -90.0f||pitch > 90.0f)
                    throw new IllegalArgumentException("Entity position or rotation outside structure bounds.");
                String itemData=m.get("itemData") instanceof String v?v:null;
                StructureDataValidator.validateEntityItemData(itemData, !type.equals("PAINTING"));
                String facing=m.get("facing") instanceof String v?v:null;
                String itemRotation=m.get("itemRotation") instanceof String v?v:null;
                if(type.equals("ITEM_FRAME")||type.equals("GLOW_ITEM_FRAME")||type.equals("PAINTING"))
                    validateEntityOrientation(type,facing,itemRotation);
                else if(!isSupportedEntityType(type))
                    throw new IllegalArgumentException("Unsupported entity type: "+type);
                String mobData=m.get("mobData") instanceof String mob?mob:null;
                StructureDataValidator.validateMobData(mobData);
                entities.add(new EntityEntry(type,ex,ey,ez,yaw,pitch,m.get("customName") instanceof String v?v:null,
                    Boolean.TRUE.equals(m.get("customNameVisible")),Boolean.TRUE.equals(m.get("invulnerable")),
                    !Boolean.FALSE.equals(m.get("gravity")),Boolean.TRUE.equals(m.get("small")),
                    Boolean.TRUE.equals(m.get("arms")),!Boolean.FALSE.equals(m.get("basePlate")),facing,itemRotation,itemData,
                    mobData));
            }
            if(cache.containsKey(name))throw new IllegalArgumentException("Duplicate structure name.");
            cache.put(name,new Structure(name,width,height,depth,List.copyOf(entries),List.copyOf(entities),rarity,Set.copyOf(biomes)));
            if(savedMode!=null)placementModes.put(name,savedMode);
        }catch(Exception ex){plugin.getLogger().warning("Skipped invalid structure "+f.getName()+": "+ex.getMessage());}
        if (plugin.getConfig().getBoolean("schematics.auto-import", true)) {
            autoImportSchematics();
        }
        loadBiomeLimits();
    }

    /**
     * Automatically registers uploaded Sponge schematics as natural-generation candidates.
     * Existing saved structures are left untouched; use the explicit import command with
     * confirmation when intentionally replacing a saved structure from a schematic.
     */
    public synchronized int autoImportSchematics() {
        if (!plugin.getConfig().getBoolean("schematics.auto-import", true)) return 0;
        int imported = 0;
        try {
            for (String name : availableSchematics()) {
                if (cache.containsKey(name)) continue;
                File marker=new File(new File(plugin.getDataFolder(),"schematics"),name.toLowerCase(Locale.ROOT)+".disabled");
                if(marker.isFile()) continue;
                try {
                    Structure structure = importSchematic(name);
                    imported++;
                    plugin.getLogger().info("Auto-imported schematic '" + structure.name()
                            + "' (" + structure.width() + "x" + structure.height() + "x"
                            + structure.depth() + ") as a natural-generation candidate.");
                } catch (Exception ex) {
                    plugin.getLogger().warning("Could not auto-import schematic '" + name + "': " + ex.getMessage());
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not scan schematic folder for automatic import: " + ex.getMessage());
        }
        return imported;
    }

    /** Writes a complete YAML snapshot before replacing the previous valid file. */
    private static void saveAtomically(YamlConfiguration yaml, File destination) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        File temporary = File.createTempFile(destination.getName(), ".tmp", parent);
        try {
            Files.writeString(temporary.toPath(), yaml.saveToString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary.toPath(), destination.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary.toPath());
        }
    }

    static boolean isSupportedEntityType(String type){
        if("ARMOR_STAND".equals(type)||"ITEM_FRAME".equals(type)
                ||"GLOW_ITEM_FRAME".equals(type)||"PAINTING".equals(type)) return true;
        try {
            EntityType entityType=EntityType.valueOf(type);
            return entityType.isAlive() && entityType.isSpawnable() && entityType!=EntityType.PLAYER;
        } catch (IllegalArgumentException | NullPointerException ex) {
            return false;
        }
    }

    static void validateEntityOrientation(String type,String facing,String rotation){
        org.bukkit.block.BlockFace.valueOf(Objects.requireNonNull(facing,"Missing entity facing."));
        if("PAINTING".equals(type))Art.valueOf(Objects.requireNonNull(rotation,"Missing painting art."));
        else org.bukkit.Rotation.valueOf(Objects.requireNonNull(rotation,"Missing item-frame rotation."));
    }

    private static int requiredInt(YamlConfiguration y,String path){
        Object raw=y.get(path);
        if(!(raw instanceof Number n))throw new IllegalArgumentException("Missing or invalid "+path+".");
        double numeric=n.doubleValue();
        if(!Double.isFinite(numeric)||numeric!=Math.rint(numeric)||numeric<Integer.MIN_VALUE||numeric>Integer.MAX_VALUE)
            throw new IllegalArgumentException("Out-of-range or non-integral "+path+".");
        return (int)numeric;
    }
    private static double requiredDouble(Map<?,?> map,String key){
        Object value=map.get(key);if(!(value instanceof Number n))throw new IllegalArgumentException("Missing or invalid "+key+".");
        double number=n.doubleValue();if(!Double.isFinite(number))throw new IllegalArgumentException("Invalid "+key+".");return number;
    }
    private static int requiredInt(Map<?,?> map,String key){
        Object value=map.get(key); if(!(value instanceof Number n))throw new IllegalArgumentException("Missing or invalid "+key+".");
        double number=n.doubleValue();
        if(!Double.isFinite(number)||number!=Math.rint(number)||number<Integer.MIN_VALUE||number>Integer.MAX_VALUE)
            throw new IllegalArgumentException("Out-of-range or non-integral "+key+".");
        return (int)number;
    }
    public void paste(Structure s,Location origin,boolean clearAir){
        paste(s,origin,StructureRotation.NONE,Mirror.NONE,clearAir);
    }

    /**
     * Places a structure as one bounded transaction. If any block, inventory, sign or entity
     * restoration fails, all changed blocks and newly spawned entities are rolled back.
     */
    public void paste(Structure s,Location origin,StructureRotation rotation,Mirror mirror,boolean clearAir){
        World world=origin.getWorld();
        if(world==null)throw new IllegalArgumentException("World is unavailable.");
        int width=StructureTransform.transformedWidth(s.width(),s.depth(),rotation);
        int depth=StructureTransform.transformedDepth(s.width(),s.depth(),rotation);
        Location center=origin.clone().add(width/2.0,s.height()/2.0,depth/2.0);
        Set<UUID> existingEntities=new HashSet<>();
        for(Entity entity:world.getNearbyEntities(center,width/2.0+1.0,s.height()/2.0+1.0,depth/2.0+1.0))
            existingEntities.add(entity.getUniqueId());
        Map<String,BlockSnapshot> originalBlocks=new LinkedHashMap<>();
        try{
            for(BlockEntry entry:s.blocks()){
                org.bukkit.block.data.BlockData sourceData=Bukkit.createBlockData(entry.data());
                if(!clearAir&&sourceData.getMaterial().isAir())continue;
                StructureTransform.Offset offset=StructureTransform.apply(entry.x(),entry.z(),s.width(),s.depth(),rotation,mirror);
                Block block=world.getBlockAt(origin.getBlockX()+offset.x(),origin.getBlockY()+entry.y(),
                        origin.getBlockZ()+offset.z());
                String key=block.getX()+":"+block.getY()+":"+block.getZ();
                if(!originalBlocks.containsKey(key)){
                    BlockState before=block.getState();
                    ItemStack[] inventory=null;
                    if(before instanceof Chest chest)inventory=cloneItems(chest.getBlockInventory().getContents());
                    else if(before instanceof Container container)inventory=cloneItems(container.getInventory().getContents());
                    originalBlocks.put(key,new BlockSnapshot(before,inventory));
                }
                org.bukkit.block.data.BlockData transformed=Bukkit.createBlockData(entry.data());
                if(mirror!=Mirror.NONE)transformed.mirror(mirror);
                if(rotation!=StructureRotation.NONE)transformed.rotate(rotation);
                block.setBlockData(transformed,false);
                BlockState state=block.getState();
                if(entry.inventory()!=null){
                    ItemStack[] contents=LootRandomizer.randomizeIfMarked(plugin,decodeItems(entry.inventory()));
                    if(state instanceof Chest chest)chest.getBlockInventory().setContents(contents);
                    else if(state instanceof Container container)container.getInventory().setContents(contents);
                    else throw new IllegalStateException("Inventory data is attached to a non-container block at "+key+".");
                    if(!state.update(true,false))
                        throw new IllegalStateException("Could not update container state at "+key+".");
                }
                if(entry.signLines()!=null){
                    if(!(state instanceof Sign sign))throw new IllegalStateException("Sign data is attached to a non-sign block at "+key+".");
                    if(entry.signLines().length!=8)throw new IllegalStateException("Invalid sign line count at "+key+".");
                    for(int i=0;i<4;i++){
                        sign.getSide(Side.FRONT).line(i,net.kyori.adventure.text.Component.text(entry.signLines()[i]));
                        sign.getSide(Side.BACK).line(i,net.kyori.adventure.text.Component.text(entry.signLines()[i+4]));
                    }
                    if(!sign.update(true,false))
                        throw new IllegalStateException("Could not update sign state at "+key+".");
                }
            }
            for(EntityEntry entry:s.entities()){
                StructureTransform.EntityOffset transformed=StructureTransform.applyEntity(entry.x(),entry.z(),
                        s.width(),s.depth(),entry.yaw(),rotation,mirror);
                Location at=origin.clone().add(transformed.x(),entry.y(),transformed.z());
                if(entry.type().equals("ARMOR_STAND")){
                    ArmorStand stand=(ArmorStand)world.spawnEntity(at,EntityType.ARMOR_STAND);
                    stand.setRotation(transformed.yaw(),entry.pitch());
                    stand.setCustomName(entry.customName());
                    stand.setCustomNameVisible(entry.customNameVisible());
                    stand.setInvulnerable(entry.invulnerable());
                    stand.setGravity(entry.gravity());
                    stand.setSmall(entry.small());
                    stand.setArms(entry.arms());
                    stand.setBasePlate(entry.basePlate());
                    ItemStack[] gear=decodeItems(entry.itemData());
                    if(gear.length==6){
                        var equipment=stand.getEquipment();
                        equipment.setHelmet(gear[0]);equipment.setChestplate(gear[1]);
                        equipment.setLeggings(gear[2]);equipment.setBoots(gear[3]);
                        equipment.setItemInMainHand(gear[4]);equipment.setItemInOffHand(gear[5]);
                    }
                }else if(entry.type().equals("PAINTING")){
                    Painting painting=(Painting)world.spawnEntity(at,EntityType.PAINTING);
                    painting.setFacingDirection(StructureTransform.transformFacing(
                            org.bukkit.block.BlockFace.valueOf(entry.facing()),rotation,mirror),true);
                    if(!painting.setArt(Art.valueOf(entry.itemRotation()),true))
                        throw new IllegalStateException("Could not restore painting art "+entry.itemRotation()+".");
                    painting.setInvulnerable(entry.invulnerable());
                    painting.setGravity(entry.gravity());
                }else if(!entry.type().equals("ITEM_FRAME")&&!entry.type().equals("GLOW_ITEM_FRAME")){
                    EntityType entityType=EntityType.valueOf(entry.type());
                    if(!isSupportedEntityType(entry.type()))
                        throw new IllegalStateException("Unsupported living entity type "+entry.type()+".");
                    Entity spawned=world.spawnEntity(at,entityType);
                    if(!(spawned instanceof LivingEntity living))
                        throw new IllegalStateException("Entity type "+entry.type()+" did not create a living entity.");
                    living.setRotation(transformed.yaw(),entry.pitch());
                    living.setCustomName(entry.customName());
                    living.setCustomNameVisible(entry.customNameVisible());
                    living.setInvulnerable(entry.invulnerable());
                    living.setGravity(entry.gravity());
                    living.setSilent(entry.small());
                    living.setPersistent(entry.basePlate());
                    if(living instanceof Mob mob)mob.setAI(entry.arms());
                    ItemStack[] gear=decodeItems(entry.itemData());
                    EntityEquipment equipment=living.getEquipment();
                    if(equipment!=null&&gear.length==6){
                        equipment.setHelmet(gear[0]);equipment.setChestplate(gear[1]);
                        equipment.setLeggings(gear[2]);equipment.setBoots(gear[3]);
                        equipment.setItemInMainHand(gear[4]);equipment.setItemInOffHand(gear[5]);
                    }
                    restoreMobData(living,entry.mobData());
                }else{
                    EntityType type=entry.type().equals("GLOW_ITEM_FRAME")?EntityType.GLOW_ITEM_FRAME:EntityType.ITEM_FRAME;
                    ItemFrame frame=(ItemFrame)world.spawnEntity(at,type);
                    frame.setRotation(org.bukkit.Rotation.valueOf(entry.itemRotation()));
                    frame.setFacingDirection(StructureTransform.transformFacing(
                            org.bukkit.block.BlockFace.valueOf(entry.facing()),rotation,mirror),true);
                    ItemStack[] item=decodeItems(entry.itemData());
                    if(item.length>0&&item[0]!=null)frame.setItem(item[0],false);
                    frame.setInvulnerable(entry.invulnerable());
                    frame.setGravity(entry.gravity());
                }
            }
        }catch(Exception failure){
            for(Entity entity:world.getNearbyEntities(center,width/2.0+1.0,s.height()/2.0+1.0,depth/2.0+1.0))
                if(!existingEntities.contains(entity.getUniqueId()))entity.remove();
            for(BlockSnapshot snapshot:originalBlocks.values()){
                BlockState before=snapshot.state();
                try{
                    if(!before.update(true,false))
                        plugin.getLogger().severe("Block-state rollback returned false at "
                                +before.getX()+","+before.getY()+","+before.getZ()+".");
                }catch(RuntimeException rollbackFailure){
                    plugin.getLogger().severe("Could not restore block during placement rollback at "
                            +before.getX()+","+before.getY()+","+before.getZ()+": "+rollbackFailure.getMessage());
                    continue;
                }
                if(snapshot.inventory()!=null){
                    Block restored=world.getBlockAt(before.getX(),before.getY(),before.getZ());
                    BlockState state=restored.getState();
                    try{
                        if(state instanceof Chest chest)chest.getBlockInventory().setContents(cloneItems(snapshot.inventory()));
                        else if(state instanceof Container container)container.getInventory().setContents(cloneItems(snapshot.inventory()));
                        if(!state.update(true,false))
                            plugin.getLogger().severe("Inventory rollback returned false at "
                                    +before.getX()+","+before.getY()+","+before.getZ()+".");
                    }catch(RuntimeException rollbackFailure){
                        plugin.getLogger().severe("Could not restore container during placement rollback at "
                                +before.getX()+","+before.getY()+","+before.getZ()+": "+rollbackFailure.getMessage());
                    }
                }
            }
            throw new IllegalStateException("Structure placement failed and was rolled back: "+failure.getMessage(),failure);
        }
    }

    private static String encodeMobData(LivingEntity living) throws IOException {
        YamlConfiguration data=new YamlConfiguration();
        if(living instanceof Ageable ageable) data.set("age",ageable.getAge());
        if(living instanceof Tameable tameable) {
            data.set("tamed",tameable.isTamed());
            if(tameable.isTamed()&&tameable.getOwner()!=null)
                data.set("owner",tameable.getOwner().getUniqueId().toString());
        }
        if(living instanceof Sheep sheep) {
            data.set("sheep.color",sheep.getColor().name());
            data.set("sheep.sheared",sheep.isSheared());
        }
        if(living instanceof Villager villager) {
            data.set("villager.profession",villager.getProfession().name());
            data.set("villager.type",villager.getVillagerType().name());
            data.set("villager.level",villager.getVillagerLevel());
            data.set("villager.experience",villager.getVillagerExperience());
        }
        if(living instanceof Horse horse) {
            data.set("horse.color",horse.getColor().name());
            data.set("horse.style",horse.getStyle().name());
            data.set("horse.domestication",horse.getDomestication());
            data.set("horse.maxDomestication",horse.getMaxDomestication());
            data.set("horse.jumpStrength",horse.getJumpStrength());
        }
        if(living instanceof Cat cat) {
            data.set("cat.type",cat.getCatType().name());
            data.set("cat.collar",cat.getCollarColor().name());
        }
        if(living instanceof Wolf wolf) {
            data.set("wolf.collar",wolf.getCollarColor().name());
            data.set("wolf.angry",wolf.isAngry());
        }
        if(living instanceof Rabbit rabbit) data.set("rabbit.type",rabbit.getRabbitType().name());
        if(living instanceof Parrot parrot) data.set("parrot.variant",parrot.getVariant().name());
        if(living instanceof Fox fox) data.set("fox.type",fox.getFoxType().name());
        if(living instanceof Axolotl axolotl) data.set("axolotl.variant",axolotl.getVariant().name());
        if(living instanceof Frog frog) data.set("frog.variant",frog.getVariant().name());
        if(living instanceof Goat goat) data.set("goat.screaming",goat.isScreaming());
        if(living instanceof Panda panda) {
            data.set("panda.mainGene",panda.getMainGene().name());
            data.set("panda.hiddenGene",panda.getHiddenGene().name());
        }
        if(living instanceof Llama llama) {
            data.set("llama.color",llama.getColor().name());
            data.set("llama.strength",llama.getStrength());
        }
        if(living instanceof TropicalFish fish) {
            data.set("tropicalFish.pattern",fish.getPattern().name());
            data.set("tropicalFish.bodyColor",fish.getBodyColor().name());
            data.set("tropicalFish.patternColor",fish.getPatternColor().name());
        }
        return data.saveToString();
    }

    private static void restoreMobData(LivingEntity living,String encoded) {
        if(encoded==null||encoded.isBlank()) return;
        YamlConfiguration data=new YamlConfiguration();
        try { data.loadFromString(encoded); }
        catch(org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new IllegalStateException("Invalid saved mob-specific data.",ex);
        }
        if(living instanceof Ageable ageable&&data.contains("age"))
            ageable.setAge(data.getInt("age"));
        if(living instanceof Tameable tameable&&data.contains("tamed")) {
            boolean tamed=data.getBoolean("tamed");
            tameable.setTamed(tamed);
            String owner=data.getString("owner");
            if(tamed&&owner!=null) {
                try { tameable.setOwner(Bukkit.getOfflinePlayer(UUID.fromString(owner))); }
                catch(IllegalArgumentException ex) { throw new IllegalStateException("Invalid tame owner UUID.",ex); }
            }
        }
        if(living instanceof Sheep sheep) {
            String color=data.getString("sheep.color");
            if(color!=null) sheep.setColor(DyeColor.valueOf(color));
            if(data.contains("sheep.sheared")) sheep.setSheared(data.getBoolean("sheep.sheared"));
        }
        if(living instanceof Villager villager) {
            String profession=data.getString("villager.profession");
            String villagerType=data.getString("villager.type");
            if(profession!=null) villager.setProfession(Villager.Profession.valueOf(profession));
            if(villagerType!=null) villager.setVillagerType(Villager.Type.valueOf(villagerType));
            if(data.contains("villager.level")) villager.setVillagerLevel(data.getInt("villager.level"));
            if(data.contains("villager.experience")) villager.setVillagerExperience(data.getInt("villager.experience"));
        }
        if(living instanceof Horse horse) {
            String color=data.getString("horse.color"), style=data.getString("horse.style");
            if(color!=null) horse.setColor(Horse.Color.valueOf(color));
            if(style!=null) horse.setStyle(Horse.Style.valueOf(style));
            if(data.contains("horse.maxDomestication")) horse.setMaxDomestication(data.getInt("horse.maxDomestication"));
            if(data.contains("horse.domestication")) horse.setDomestication(data.getInt("horse.domestication"));
            if(data.contains("horse.jumpStrength")) horse.setJumpStrength(data.getDouble("horse.jumpStrength"));
        }
        if(living instanceof Cat cat) {
            String type=data.getString("cat.type"), collar=data.getString("cat.collar");
            if(type!=null) cat.setCatType(Cat.Type.valueOf(type));
            if(collar!=null) cat.setCollarColor(DyeColor.valueOf(collar));
        }
        if(living instanceof Wolf wolf) {
            String collar=data.getString("wolf.collar");
            if(collar!=null) wolf.setCollarColor(DyeColor.valueOf(collar));
            if(data.contains("wolf.angry")) wolf.setAngry(data.getBoolean("wolf.angry"));
        }
        if(living instanceof Rabbit rabbit) {
            String type=data.getString("rabbit.type");
            if(type!=null) rabbit.setRabbitType(Rabbit.Type.valueOf(type));
        }
        if(living instanceof Parrot parrot) {
            String variant=data.getString("parrot.variant");
            if(variant!=null) parrot.setVariant(Parrot.Variant.valueOf(variant));
        }
        if(living instanceof Fox fox) {
            String type=data.getString("fox.type");
            if(type!=null) fox.setFoxType(Fox.Type.valueOf(type));
        }
        if(living instanceof Axolotl axolotl) {
            String variant=data.getString("axolotl.variant");
            if(variant!=null) axolotl.setVariant(Axolotl.Variant.valueOf(variant));
        }
        if(living instanceof Frog frog) {
            String variant=data.getString("frog.variant");
            if(variant!=null) frog.setVariant(Frog.Variant.valueOf(variant));
        }
        if(living instanceof Goat goat&&data.contains("goat.screaming"))
            goat.setScreaming(data.getBoolean("goat.screaming"));
        if(living instanceof Panda panda) {
            String main=data.getString("panda.mainGene"), hidden=data.getString("panda.hiddenGene");
            if(main!=null) panda.setMainGene(Panda.Gene.valueOf(main));
            if(hidden!=null) panda.setHiddenGene(Panda.Gene.valueOf(hidden));
        }
        if(living instanceof Llama llama) {
            String color=data.getString("llama.color");
            if(color!=null) llama.setColor(Llama.Color.valueOf(color));
            if(data.contains("llama.strength")) llama.setStrength(data.getInt("llama.strength"));
        }
        if(living instanceof TropicalFish fish) {
            String pattern=data.getString("tropicalFish.pattern");
            String body=data.getString("tropicalFish.bodyColor");
            String patternColor=data.getString("tropicalFish.patternColor");
            if(pattern!=null) fish.setPattern(TropicalFish.Pattern.valueOf(pattern));
            if(body!=null) fish.setBodyColor(DyeColor.valueOf(body));
            if(patternColor!=null) fish.setPatternColor(DyeColor.valueOf(patternColor));
        }
    }

    private static ItemStack[] cloneItems(ItemStack[] source){
        ItemStack[] copy=new ItemStack[source.length];
        for(int i=0;i<source.length;i++)copy[i]=source[i]==null?null:source[i].clone();
        return copy;
    }

    private record BlockSnapshot(BlockState state,ItemStack[] inventory) {}
    private String encodeItems(ItemStack[] items)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();try(BukkitObjectOutputStream o=new BukkitObjectOutputStream(b)){o.writeObject(items);}return Base64.getEncoder().encodeToString(b.toByteArray());}
    private ItemStack[] decodeItems(String data)throws IOException,ClassNotFoundException{byte[] b=Base64.getDecoder().decode(data);try(BukkitObjectInputStream in=new BukkitObjectInputStream(new ByteArrayInputStream(b))){return (ItemStack[])in.readObject();}}
}
