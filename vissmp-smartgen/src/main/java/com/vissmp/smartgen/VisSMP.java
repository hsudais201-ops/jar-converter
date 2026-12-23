package com.vissmp.smartgen;

import com.vissmp.smartgen.command.SmartGenCommand;
import com.vissmp.smartgen.generation.GenerationEngine;
import com.vissmp.smartgen.generation.MobSpawnManager;
import com.vissmp.smartgen.generation.MobSpawnManager;
import com.vissmp.smartgen.structure.StructureStore;
import com.vissmp.smartgen.selection.SelectionManager;
import org.bukkit.ChatColor;
import org.bukkit.plugin.java.JavaPlugin;

public final class VisSMP extends JavaPlugin {
    private StructureStore structures;
    private SelectionManager selections;
    private GenerationEngine generation;
    private MobSpawnManager mobSpawns;
    private MobSpawnManager mobSpawns;

    @Override public void onEnable() {
        saveDefaultConfig();
        this.selections = new SelectionManager(this);
        this.structures = new StructureStore(this);
        this.mobSpawns = new MobSpawnManager(this);
        this.mobSpawns = new MobSpawnManager(this);
        this.generation = new GenerationEngine(this, structures);
        getServer().getPluginManager().registerEvents(generation, this);
        getServer().getPluginManager().registerEvents(selections, this);
        SmartGenCommand command = new SmartGenCommand(this, structures, selections, generation);
        getCommand("vissmpgen").setExecutor(command);
        getCommand("vissmpgen").setTabCompleter(command);
        getLogger().info("VisSMP SmartGen enabled. Loaded " + structures.count() + " structures.");
    }
    @Override public void onDisable() { if (generation != null) generation.flush(); }
    public String msg(String message) {
        return ChatColor.translateAlternateColorCodes('&', getConfig().getString("messages.prefix", "&8[&6SmartGen&8] &r") + message);
    }
    public StructureStore structures() { return structures; }
    public GenerationEngine generation() { return generation; }
    public MobSpawnManager mobSpawns() { return mobSpawns; }
    public MobSpawnManager mobSpawns() { return mobSpawns; }
}