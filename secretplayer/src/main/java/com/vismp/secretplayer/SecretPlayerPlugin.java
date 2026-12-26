package com.vismp.secretplayer;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public final class SecretPlayerPlugin extends JavaPlugin implements Listener {
    private PhantomRegistry registry;
    private PhantomTabService tabService;
    private boolean autopilotEnabled;
    private int autopilotMax;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadState();
        PluginCommand fake = getCommand("fake");
        if (fake == null) {
            getLogger().severe("Command 'fake' is missing from plugin.yml; disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        FakeCommand handler = new FakeCommand(this);
        fake.setExecutor(handler);
        fake.setTabCompleter(handler);
        getServer().getPluginManager().registerEvents(this, this);

        if (getConfig().getBoolean("tab-list.enabled", true)
                && getServer().getPluginManager().getPlugin("ProtocolLib") != null) {
            try {
                ProtocolManager protocol = ProtocolLibrary.getProtocolManager();
                tabService = new PhantomTabService(this, protocol);
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        tabService.showAllTo(player, registry.names());
                    }
                }, 20L);
            } catch (LinkageError error) {
                getLogger().severe("ProtocolLib was found but its API could not be loaded: " + error.getMessage());
            }
        } else {
            getLogger().warning("ProtocolLib is not installed. Phantom identities will be stored, but Tab-list packets are unavailable.");
        }
        getLogger().info("SecretPlayer 1.0.0 enabled with " + registry.names().size() + " phantom identity/identities.");
    }

    @Override
    public void onDisable() {
        if (tabService != null && registry != null) {
            for (String name : registry.names()) tabService.hideFromAll(name);
        }
        saveState();
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        String joinedName = event.getPlayer().getName();
        registry.recordJoined(joinedName);
        if (registry.remove(joinedName) && tabService != null) tabService.hideFromAll(joinedName);
        saveState();
        if (tabService != null) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                if (event.getPlayer().isOnline()) tabService.showAllTo(event.getPlayer(), registry.names());
            }, 20L);
        }
    }

    public PhantomRegistry.AddResult addPhantom(String name) {
        Set<String> online = new LinkedHashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) online.add(player.getName());
        PhantomRegistry.AddResult result = registry.add(name, online, commandLabels());
        if (result == PhantomRegistry.AddResult.ADDED) {
            saveState();
            if (tabService != null) tabService.showToAll(name);
        }
        return result;
    }

    public boolean removePhantom(String name) {
        if (!registry.contains(name)) return false;
        if (tabService != null) tabService.hideFromAll(name);
        registry.remove(name);
        saveState();
        return true;
    }

    public void removeAllPhantoms() {
        if (tabService != null) {
            for (String name : registry.names()) tabService.hideFromAll(name);
        }
        registry.removeAll();
        saveState();
    }

    public PhantomRegistry registry() { return registry; }
    public boolean isAutopilotEnabled() { return autopilotEnabled; }
    public int autopilotMax() { return autopilotMax; }

    public void setAutopilotEnabled(boolean enabled) {
        autopilotEnabled = enabled;
        getConfig().set("autopilot.enabled", enabled);
        saveConfig();
    }

    public void setAutopilotMax(int max) {
        if (max < 1 || max > 3) throw new IllegalArgumentException("max must be 1..3");
        autopilotMax = max;
        getConfig().set("autopilot.max", max);
        saveConfig();
    }

    private void loadState() {
        FileConfiguration config = getConfig();
        int configuredLimit = Math.max(1, Math.min(100, config.getInt("phantoms.max", 10)));
        registry = new PhantomRegistry(configuredLimit);
        registry.loadPhantoms(config.getStringList("phantoms.names"));
        registry.loadEverJoined(config.getStringList("phantoms.ever-joined"));
        autopilotEnabled = config.getBoolean("autopilot.enabled", false);
        autopilotMax = Math.max(1, Math.min(3, config.getInt("autopilot.max", 3)));
    }

    private void saveState() {
        if (registry == null) return;
        getConfig().set("phantoms.max", registry.maxPhantoms());
        getConfig().set("phantoms.names", registry.names().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList());
        getConfig().set("phantoms.ever-joined", registry.everJoinedNames().stream().sorted().toList());
        getConfig().set("autopilot.enabled", autopilotEnabled);
        getConfig().set("autopilot.max", autopilotMax);
        saveConfig();
    }

    private Set<String> commandLabels() {
        Set<String> labels = new LinkedHashSet<>(Set.of(
                "help", "plugins", "version", "bukkit", "paper", "minecraft", "me", "tell", "msg", "w",
                "say", "list", "op", "deop", "ban", "kick", "tp", "teleport", "give", "gamemode", "time",
                "weather", "stop", "reload", "save-all", "whitelist", "seed", "difficulty", "effect", "summon",
                "setblock", "fill", "execute", "scoreboard", "team", "function", "trigger", "fake"
        ));
        for (var installedPlugin : Bukkit.getPluginManager().getPlugins()) {
            var commands = installedPlugin.getDescription().getCommands();
            if (commands != null) {
                for (String label : commands.keySet()) labels.add(label.toLowerCase(Locale.ROOT));
            }
        }
        return labels;
    }
}
