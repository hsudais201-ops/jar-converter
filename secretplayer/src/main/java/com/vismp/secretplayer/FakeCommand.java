package com.vismp.secretplayer;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class FakeCommand implements CommandExecutor, TabCompleter {
    private static final List<String> GENERATED_PARTS = List.of(
            "Sleepy", "Quiet", "Lost", "Hidden", "Silent", "Wandering", "Misty", "Empty", "Forgotten", "Distant"
    );
    private final SecretPlayerPlugin plugin;

    public FakeCommand(SecretPlayerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("secretplayer.admin")) {
            sender.sendMessage("§cYou do not have permission.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§6SecretPlayer §7— §f/fake add <name|amount>, remove <name|all>, list, auto <on|off|max <number>>, scenes [reload]");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "add" -> add(sender, args);
            case "remove" -> remove(sender, args);
            case "list" -> sender.sendMessage("§ePhantoms (" + plugin.registry().names().size() + "/" + plugin.registry().maxPhantoms() + "): §f"
                    + String.join(", ", plugin.registry().names()));
            case "auto" -> auto(sender, args);\n            case "scenes" -> scenes(sender, args);
            default -> sender.sendMessage("§cUnknown subcommand. Use /fake for help.");
        }
        return true;
    }

    private void scenes(CommandSender sender, String[] args) {\n        if (args.length == 2 && args[1].equalsIgnoreCase("reload")) {\n            plugin.reloadCustomScenes();\n            sender.sendMessage("§aReloaded scene catalog. Available: " + String.join(", ", plugin.scenes().keySet()));\n        } else {\n            sender.sendMessage("§eCustom scenes: " + String.join(", ", plugin.scenes().keySet()));\n            sender.sendMessage("§7Use /fake scenes reload after editing config.yml.");\n        }\n    }\n\n    private void add(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /fake add <name|amount>");
            return;
        }
        int amount = parseAmount(args[1]);
        if (amount > 0) {
            int added = 0;
            int attempts = 0;
            while (added < amount && attempts < amount * 20
                    && plugin.registry().names().size() < plugin.registry().maxPhantoms()) {
                attempts++;
                String candidate = GENERATED_PARTS.get((int) (Math.random() * GENERATED_PARTS.size()))
                        + (100 + (int) (Math.random() * 900));
                if (plugin.addPhantom(candidate) == PhantomRegistry.AddResult.ADDED) added++;
            }
            sender.sendMessage("§aAdded " + added + " phantom(s).");
            return;
        }
        PhantomRegistry.AddResult result = plugin.addPhantom(args[1]);
        switch (result) {
            case ADDED -> sender.sendMessage("§aAdded phantom §f" + args[1] + "§a to the Tab list.");
            case INVALID_NAME -> sender.sendMessage("§cName must be 3–16 letters, numbers, or underscores.");
            case ALREADY_PHANTOM -> sender.sendMessage("§eThat phantom already exists.");
            case REAL_PLAYER_NAME -> sender.sendMessage("§cThat name belongs to a player who has joined this server.");
            case COMMAND_COLLISION -> sender.sendMessage("§cThat name conflicts with a server command.");
            case LIMIT_REACHED -> sender.sendMessage("§cPhantom limit reached (" + plugin.registry().maxPhantoms() + ").");
        }
    }

    private void remove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /fake remove <name|all>");
            return;
        }
        if (args[1].equalsIgnoreCase("all")) {
            int count = plugin.registry().names().size();
            plugin.removeAllPhantoms();
            sender.sendMessage("§aRemoved " + count + " phantom(s).");
        } else if (plugin.removePhantom(args[1])) {
            sender.sendMessage("§aRemoved phantom §f" + args[1] + "§a.");
        } else {
            sender.sendMessage("§cNo phantom named " + args[1] + ".");
        }
    }

    private void auto(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§eAutopilot: " + (plugin.isAutopilotEnabled() ? "§aON" : "§cOFF")
                    + " §7(max " + plugin.autopilotMax() + ")");
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                plugin.setAutopilotEnabled(true);
                sender.sendMessage("§aAutopilot enabled. Automatic horror events are now active.");
            }
            case "off" -> {
                plugin.setAutopilotEnabled(false);
                sender.sendMessage("§eAutopilot disabled.");
            }
            case "max" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /fake auto max <1-3>");
                    return;
                }
                try {
                    int max = Integer.parseInt(args[2]);
                    if (max < 1 || max > 3) throw new NumberFormatException();
                    plugin.setAutopilotMax(max);
                    sender.sendMessage("§aAutopilot maximum set to " + max + ".");
                } catch (NumberFormatException exception) {
                    sender.sendMessage("§cAutopilot maximum must be between 1 and 3.");
                }
            }
            default -> sender.sendMessage("§cUsage: /fake auto <on|off|max <1-3>>");
        }
    }

    private static int parseAmount(String value) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed >= 1 && parsed <= 100 ? parsed : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("secretplayer.admin")) return List.of();
        if (args.length == 1) return startsWith(List.of("add", "remove", "list", "auto", "scenes"), args[0]);
        if (args.length == 2 && args[0].equalsIgnoreCase("remove")) {
            List<String> choices = new ArrayList<>(plugin.registry().names());
            choices.add("all");
            return startsWith(choices, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("scenes")) return startsWith(List.of("reload"), args[1]);\n        if (args.length == 2 && args[0].equalsIgnoreCase("auto")) return startsWith(List.of("on", "off", "max"), args[1]);
        if (args.length == 3 && args[0].equalsIgnoreCase("auto") && args[1].equalsIgnoreCase("max")) {
            return startsWith(List.of("1", "2", "3"), args[2]);
        }
        return List.of();
    }

    private static List<String> startsWith(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
