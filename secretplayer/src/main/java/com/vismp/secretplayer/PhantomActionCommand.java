package com.vismp.secretplayer;

import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Dynamic per-phantom command, e.g. /sleepyhed follow Steve. */
public final class PhantomActionCommand extends Command {
    private final SecretPlayerPlugin plugin;
    private final String phantom;

    public PhantomActionCommand(SecretPlayerPlugin plugin, String phantom) {
        super(phantom.toLowerCase(Locale.ROOT), "Control phantom " + phantom,
                "/" + phantom + " <follow|stalk|stare|peek|goto|hold|scene|stop>", List.of());
        this.plugin = plugin;
        this.phantom = phantom;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        if (!sender.hasPermission("secretplayer.admin")) return List.of();
        if (args.length == 1) return matching(List.of("follow", "stalk", "stare", "peek", "goto", "hold", "scene", "stop"), args[0]);
        if (args.length == 2 && List.of("follow", "stalk", "stare", "peek").contains(args[0].toLowerCase(Locale.ROOT))) {
            return matching(plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("scene")) {
            return matching(java.util.stream.Stream.concat(plugin.scenes().keySet().stream(), java.util.stream.Stream.of("random")).toList(), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("hold")) {
            return matching(java.util.Arrays.stream(Material.values()).filter(Material::isItem)
                    .map(material -> material.name().toLowerCase(Locale.ROOT)).toList(), args[1]);
        }
        return List.of();
    }

    private static List<String> matching(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String value : values) if (value.toLowerCase(Locale.ROOT).startsWith(lower)) matches.add(value);
        return matches;
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission("secretplayer.admin")) {
            sender.sendMessage("§cYou do not have permission.");
            return true;
        }
        if (!plugin.registry().contains(phantom)) {
            sender.sendMessage("§cThis phantom no longer exists.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e/" + label + " follow|stalk|stare|peek <player>, goto <x> <y> <z>, hold <item>, scene <name>, stop");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "follow", "stalk", "stare", "peek" -> {
                if (!(sender instanceof Player) || args.length != 2) {
                    sender.sendMessage("§cUsage: /" + label + " " + args[0] + " <player> (in-game only)");
                    return true;
                }
                Player target = plugin.getServer().getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage("§cThat player is not online.");
                    return true;
                }
                if (args[0].equalsIgnoreCase("peek")) {
                    if (!plugin.actors().peek(phantom, target)) {
                        sender.sendMessage("§cNo safe cover-peek position is available for " + phantom + ".");
                        return true;
                    }
                } else {
                    boolean started = args[0].equalsIgnoreCase("stare")
                            ? plugin.actors().stare(phantom, target)
                            : plugin.actors().follow(phantom, target, args[0].equalsIgnoreCase("stalk"));
                    if (!started) {
                        sender.sendMessage("§cNo safe, already-loaded spawn position is available for "
                                + phantom + ".");
                        return true;
                    }
                }
                String verb = switch (args[0].toLowerCase(Locale.ROOT)) {
                    case "follow" -> "following";
                    case "stalk" -> "stalking";
                    case "stare" -> "staring";
                    case "peek" -> "peeking";
                    default -> args[0].toLowerCase(Locale.ROOT);
                };
                sender.sendMessage("§a" + phantom + " is now " + verb + " " + target.getName() + ".");
            }
            case "goto" -> {
                if (!(sender instanceof Player executor) || args.length != 4) {
                    sender.sendMessage("§cUsage: /" + label + " goto <x> <y> <z> (in-game only)");
                    return true;
                }
                try {
                    double x = Double.parseDouble(args[1]);
                    double y = Double.parseDouble(args[2]);
                    double z = Double.parseDouble(args[3]);
                    if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                            || y < executor.getWorld().getMinHeight() || y >= executor.getWorld().getMaxHeight()) {
                        throw new NumberFormatException();
                    }
                    if (!plugin.actors().goTo(phantom, executor.getWorld(), x, y, z)) {
                        sender.sendMessage("§cDestination must be safe, inside the world border, and in an already-loaded chunk.");
                        return true;
                    }
                    sender.sendMessage("§a" + phantom + " moved to " + x + " " + y + " " + z + ".");
                } catch (NumberFormatException exception) {
                    sender.sendMessage("§cCoordinates must be finite numbers inside the world's height.");
                }
            }
            case "hold" -> {
                if (!(sender instanceof Player executor) || args.length != 2) {
                    sender.sendMessage("§cUsage: /" + label + " hold <item> (in-game only)");
                    return true;
                }
                Material material = Material.matchMaterial(args[1]);
                if (material == null || !material.isItem()) {
                    sender.sendMessage("§cUnknown item: " + args[1]);
                    return true;
                }
                if (!plugin.actors().hold(phantom, material, executor.getLocation())) {
                    sender.sendMessage("§cNo safe, already-loaded spawn position is available for " + phantom + ".");
                    return true;
                }
                sender.sendMessage("§a" + phantom + " is now holding " + material.name().toLowerCase(Locale.ROOT) + ".");
            }
            case "scene" -> {
                if (!(sender instanceof Player target) || args.length != 2) {
                    sender.sendMessage("§cUsage: /" + label + " scene <" + String.join("|", plugin.scenes().keySet()) + "|random> (in-game only)");
                    return true;
                }
                PhantomScene scene = args[1].equalsIgnoreCase("random")
                        ? plugin.randomScene()
                        : plugin.scenes().get(args[1].toLowerCase(Locale.ROOT));
                if (scene == null) {
                    sender.sendMessage("§cUnknown scene. Available: " + String.join(", ", plugin.scenes().keySet()));
                    return true;
                }
                if (!plugin.actors().playScene(phantom, target, scene)) {
                    sender.sendMessage("§cCould not start scene; check the target and phantom state.");
                    return true;
                }
                sender.sendMessage("§aStarted scene '" + scene.id() + "' for " + phantom + ".");
            }
            case "stop" -> {
                plugin.actors().stop(phantom);
                sender.sendMessage("§eStopped " + phantom + "'s current behaviour.");
            }
            default -> sender.sendMessage("§cUnknown action. Use follow, stalk, stare, peek, goto, hold, scene, or stop.");
        }
        return true;
    }
}
