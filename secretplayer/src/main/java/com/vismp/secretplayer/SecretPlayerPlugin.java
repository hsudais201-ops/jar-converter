package com.vismp.secretplayer;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SecretPlayerPlugin extends JavaPlugin implements Listener {
    private PhantomRegistry registry;
    private PhantomClientEntityRegistry clientEntities;
    private PhantomClientEntitySessionService clientEntitySessions;
    private PhantomTabService tabService;
    private org.bukkit.scheduler.BukkitTask clientEntityCleanupTask;
    private PhantomActorService actors;
    private HorrorEventService horrorEvents;
    private PlayerActivityTracker activityTracker;
    private final Map<String, Command> dynamicCommands = new java.util.LinkedHashMap<>();
    private boolean autopilotEnabled;
    private int autopilotMax;
    private Map<String, PhantomScene> customScenes = Map.of();
    private Map<String, Integer> customSceneWeights = Map.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadState();
        clientEntities = new PhantomClientEntityRegistry();
        cleanupStaleDynamicCommands();
        loadCustomScenes();
        actors = new PhantomActorService(this);
        horrorEvents = new HorrorEventService(this);
        activityTracker = new PlayerActivityTracker(this);
        for (var world : Bukkit.getWorlds()) {
            for (var chunk : world.getLoadedChunks()) actors.cleanupOwnedSigns(chunk);
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            registry.recordJoined(online.getName());
            registry.remove(online.getName());
        }
        Set<String> reserved = commandLabels();
        for (String phantom : registry.names()) {
            if (containsIgnoreCase(reserved, phantom) || registry.everJoinedNames().stream()
                    .anyMatch(realName -> realName.equalsIgnoreCase(phantom))) {
                registry.remove(phantom);
                getLogger().warning("Removed persisted phantom '" + phantom + "' because its name is protected.");
            }
        }
        if (!registerDynamicCommand(new AllCommand(this))) {
            getLogger().severe("Could not register /all; group phantom commands will be unavailable.");
        }
        for (String phantom : Set.copyOf(registry.names())) {
            if (!registerPhantomCommand(phantom)) {
                registry.remove(phantom);
                getLogger().warning("Removed persisted phantom '" + phantom
                        + "' because its command could not be registered.");
            }
        }
        saveState();

        PluginCommand fake = getCommand("fake");
        if (fake == null) {
            getLogger().severe("Command 'fake' is missing from plugin.yml; disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        FakeCommand handler = new FakeCommand(this);
        fake.setExecutor(handler);
        fake.setTabCompleter(handler);
        PluginCommand calm = getCommand("calm");
        if (calm == null) {
            getLogger().severe("Command 'calm' is missing from plugin.yml; disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        calm.setExecutor(new CalmCommand(this));
        getServer().getPluginManager().registerEvents(this, this);

        boolean tabListEnabled = getConfig().getBoolean("tab-list.enabled", true);
        org.bukkit.plugin.Plugin protocolLib = getServer().getPluginManager().getPlugin("ProtocolLib");
        if (!tabListEnabled) {
            getLogger().info("Phantom Tab-list integration is disabled in config.");
        } else if (protocolLib == null) {
            getLogger().warning("ProtocolLib is not installed. Phantom identities will be stored, but Tab-list packets are unavailable.");
        } else {
            try {
                ProtocolManager protocol = ProtocolLibrary.getProtocolManager();
                tabService = new PhantomTabService(this, protocol);
                ProtocolLibPhantomPlayerTransport playerTransport = new ProtocolLibPhantomPlayerTransport(
                        this, protocol, tabService,
                        phantomId -> registry.names().stream()
                                .filter(name -> PhantomTabService.phantomUuid(name).equals(phantomId))
                                .findFirst().orElse(null)
                );
                clientEntitySessions = new PhantomClientEntitySessionService(playerTransport);
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        tabService.showAllTo(player, registry.names());
                    }
                }, 20L);
            } catch (LinkageError | RuntimeException error) {
                tabService = null;
                getLogger().severe("ProtocolLib was found but its API could not be initialized: "
                        + error.getClass().getSimpleName() + ": " + error.getMessage());
            }
        }
        if (clientEntitySessions != null) {
            clientEntityCleanupTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
                for (Player viewer : Bukkit.getOnlinePlayers()) {
                    try {
                        clientEntitySessions.retryPendingDestroy(viewer.getUniqueId());
                    } catch (RuntimeException error) {
                        getLogger().fine("Pending phantom entity cleanup will be retried: "
                                + error.getClass().getSimpleName());
                    }
                }
            }, 20L, 20L);
        }
        if (autopilotEnabled) horrorEvents.start();
        getLogger().info("SecretPlayer " + getDescription().getVersion() + " enabled with "
                + registry.names().size() + " phantom identity/identities.");
    }

    @Override
    public void onDisable() {
        if (clientEntityCleanupTask != null) {
            clientEntityCleanupTask.cancel();
            clientEntityCleanupTask = null;
        }
        unregisterAllDynamicCommands();
        if (tabService != null && registry != null) {
            for (String name : registry.names()) tabService.hideFromAll(name);
        }
        if (horrorEvents != null) horrorEvents.stop();
        if (actors != null) actors.shutdown();
        if (clientEntitySessions != null) {
            try { clientEntitySessions.clear(); }
            catch (RuntimeException error) { getLogger().log(java.util.logging.Level.WARNING, "Could not clear all client phantom sessions during shutdown", error); }
        }
        if (clientEntities != null) clientEntities.clear();
        saveState();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (actors != null) actors.cleanupOwnedSigns(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(org.bukkit.event.world.ChunkUnloadEvent event) {
        if (actors != null) actors.removeActorsInChunk(event.getChunk());
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        releaseViewerClientEntityMappings(event.getPlayer());
        String joinedName = event.getPlayer().getName();
        registry.recordJoined(joinedName);
        if (registry.remove(joinedName)) {
            if (tabService != null) tabService.hideFromAll(joinedName);
            unregisterDynamicCommand(joinedName);
            if (actors != null) actors.remove(joinedName);
            releaseClientEntityMappings(joinedName);
            Bukkit.broadcastMessage("§e" + joinedName + " left the game");
        }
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
            if (!registerPhantomCommand(name)) {
                registry.remove(name);
                saveState();
                return PhantomRegistry.AddResult.COMMAND_COLLISION;
            }
            saveState();
            if (tabService != null) tabService.showToAll(name);
            Bukkit.broadcastMessage("§e" + name + " joined the game");
        }
        return result;
    }

    public boolean removePhantom(String name) {
        if (!registry.contains(name)) return false;
        if (tabService != null) tabService.hideFromAll(name);
        unregisterDynamicCommand(name);
        registry.remove(name);
        if (actors != null) actors.remove(name);
        releaseClientEntityMappings(name);
        saveState();
        Bukkit.broadcastMessage("§e" + name + " left the game");
        return true;
    }

    public void removeAllPhantoms() {
        for (String name : registry.names()) {
            if (tabService != null) tabService.hideFromAll(name);
            unregisterDynamicCommand(name);
            if (actors != null) actors.remove(name);
            releaseClientEntityMappings(name);
            Bukkit.broadcastMessage("§e" + name + " left the game");
        }
        registry.removeAll();
        saveState();
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        releaseViewerClientEntityMappings(event.getPlayer());
        if (horrorEvents != null) horrorEvents.forget(event.getPlayer());
        if (activityTracker != null) activityTracker.forget(event.getPlayer());
        if (actors != null) actors.stopTarget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        releaseViewerClientEntityMappings(player);
        if (horrorEvents != null) horrorEvents.forget(player);
        if (activityTracker != null) activityTracker.forget(player);
        if (actors != null) actors.stopTarget(player.getUniqueId());
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        // A respawn starts a fresh client entity-tracking session. Clear any mappings
        // created during the death transition before the player receives new entities.
        releaseViewerClientEntityMappings(event.getPlayer());
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        releaseViewerClientEntityMappings(event.getEntity());
        if (horrorEvents != null) horrorEvents.forget(event.getEntity());
        if (activityTracker != null) activityTracker.forget(event.getEntity());
        if (actors != null) actors.stopTarget(event.getEntity().getUniqueId());
    }

    private void releaseClientEntityMappings(String phantomName) {
        if (clientEntities == null) return;
        clientEntities.untrackPhantom(PhantomTabService.phantomUuid(phantomName));
    }

    private void releaseViewerClientEntityMappings(Player viewer) {
        if (viewer == null) return;
        if (clientEntitySessions != null) {
            try { clientEntitySessions.destroyViewer(viewer.getUniqueId()); }
            catch (RuntimeException error) {
                getLogger().log(java.util.logging.Level.WARNING,
                        "Could not fully destroy client phantoms for " + viewer.getName(), error);
            } finally {
                clientEntitySessions.forgetViewer(viewer.getUniqueId());
            }
        }
        if (clientEntities != null) clientEntities.untrackViewer(viewer.getUniqueId());
    }

    public PhantomRegistry registry() { return registry; }
    public PhantomClientEntityRegistry clientEntities() { return clientEntities; }
    public PhantomClientEntitySessionService clientEntitySessions() { return clientEntitySessions; }
    public PhantomActorService actors() { return actors; }
    public PlayerActivityTracker activityTracker() { return activityTracker; }
    public boolean isAutopilotEnabled() { return autopilotEnabled; }
    public int autopilotMax() { return autopilotMax; }
    public Map<String, PhantomScene> customScenes() { return customScenes; }
    public Map<String, Integer> customSceneWeights() { return customSceneWeights; }
    public PhantomScene randomScene() {
        var available = new java.util.ArrayList<>(scenes().values());
        return available.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(available.size()));
    }
    public Map<String, PhantomScene> scenes() {
        Map<String, PhantomScene> scenes = new java.util.LinkedHashMap<>(PhantomScene.builtIns());
        scenes.putAll(customScenes);
        return Map.copyOf(scenes);
    }
    public void reloadCustomScenes() {
        reloadConfig();
        loadCustomScenes();
    }
    private void loadCustomScenes() {
        var section = getConfig().getConfigurationSection("scenes.custom");
        Map<String, Object> definitions = new java.util.LinkedHashMap<>();
        if (section != null) {
            for (String id : section.getKeys(false)) {
                var definition = section.getConfigurationSection(id);
                definitions.put(id, definition == null ? null : definition.getValues(false));
            }
        }
        customScenes = CustomSceneCatalog.parse(definitions, message -> getLogger().warning(message));
        customSceneWeights = CustomSceneCatalog.parseWeights(definitions, customScenes.keySet(),
                message -> getLogger().warning(message));
        getLogger().info("Loaded " + customScenes.size() + " custom scene(s).");
    }

    public void setAutopilotEnabled(boolean enabled) {
        autopilotEnabled = enabled;
        if (horrorEvents != null) {
            if (enabled) horrorEvents.start();
            else horrorEvents.stop();
        }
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

    private boolean registerPhantomCommand(String name) {
        return registerDynamicCommand(new PhantomActionCommand(this, name));
    }

    private boolean registerDynamicCommand(Command command) {
        String key = command.getName().toLowerCase(Locale.ROOT);
        unregisterDynamicCommand(key);
        CommandMap commandMap = Bukkit.getCommandMap();
        boolean primaryLabelRegistered = commandMap.register("secretplayer", command);
        if (!primaryLabelRegistered) {
            commandMap.getKnownCommands().entrySet().removeIf(entry -> entry.getValue() == command);
            command.unregister(commandMap);
            getLogger().warning("Could not claim /" + command.getName()
                    + "; the label is already registered by another command.");
            return false;
        }
        dynamicCommands.put(key, command);
        return true;
    }

    private void unregisterDynamicCommand(String name) {
        if (name == null) return;
        Command command = dynamicCommands.remove(name.toLowerCase(Locale.ROOT));
        if (command == null) return;
        CommandMap commandMap = Bukkit.getCommandMap();
        commandMap.getKnownCommands().entrySet().removeIf(entry -> entry.getValue() == command);
        command.unregister(commandMap);
    }

    private void unregisterAllDynamicCommands() {
        for (String name : Set.copyOf(dynamicCommands.keySet())) {
            unregisterDynamicCommand(name);
        }
    }

    /**
     * Clean commands left behind by older plugin reloads. Dynamic command labels
     * are not declared in plugin.yml, so the plugin owns their command-map entries.
     */
    private void cleanupStaleDynamicCommands() {
        CommandMap commandMap = Bukkit.getCommandMap();
        Set<Command> stale = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Command command : commandMap.getKnownCommands().values()) {
            String className = command.getClass().getName();
            if (className.equals("com.vismp.secretplayer.AllCommand")
                    || className.equals("com.vismp.secretplayer.PhantomActionCommand")) {
                stale.add(command);
            }
        }
        for (Command command : stale) {
            commandMap.getKnownCommands().entrySet().removeIf(entry -> entry.getValue() == command);
            command.unregister(commandMap);
        }
        dynamicCommands.clear();
    }

    private Set<String> commandLabels() {
        Set<String> labels = new LinkedHashSet<>(Set.of(
                "help", "plugins", "version", "bukkit", "paper", "minecraft", "me", "tell", "msg", "w",
                "say", "list", "op", "deop", "ban", "kick", "tp", "teleport", "give", "gamemode", "time",
                "weather", "stop", "reload", "save-all", "whitelist", "seed", "difficulty", "effect", "summon",
                "setblock", "fill", "execute", "scoreboard", "team", "function", "trigger", "fake",
                "add", "remove", "auto", "all", "jumpscare", "calm"
        ));
        for (var installedPlugin : Bukkit.getPluginManager().getPlugins()) {
            var commands = installedPlugin.getDescription().getCommands();
            if (commands == null) continue;
            for (var entry : commands.entrySet()) {
                labels.add(entry.getKey().toLowerCase(Locale.ROOT));
                Object aliases = entry.getValue().get("aliases");
                if (aliases instanceof Iterable<?> iterable) {
                    for (Object alias : iterable) labels.add(String.valueOf(alias).toLowerCase(Locale.ROOT));
                }
            }
        }
        try {
            Method getCommandMap = getServer().getClass().getMethod("getCommandMap");
            Object commandMap = getCommandMap.invoke(getServer());
            Method getKnownCommands = commandMap.getClass().getMethod("getKnownCommands");
            Object known = getKnownCommands.invoke(commandMap);
            if (known instanceof Map<?, ?> map) {
                for (Object label : map.keySet()) labels.add(String.valueOf(label).toLowerCase(Locale.ROOT));
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().fine("Could not inspect Paper's complete command map; using built-in and plugin descriptor labels.");
        }
        return labels;
    }

    private static boolean containsIgnoreCase(Set<String> values, String candidate) {
        return values.stream().anyMatch(value -> value.equalsIgnoreCase(candidate));
    }
}
