package com.vismp.secretplayer;

import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Applies a supported action to every registered phantom. */
public final class AllCommand extends Command {
    private final SecretPlayerPlugin plugin;

    public AllCommand(SecretPlayerPlugin plugin) {
        super("all", "Apply an action to every SecretPlayer phantom",
                "/all <follow|stalk|stare|peek|hold|scene|stop|goto>", List.of());
        this.plugin = plugin;
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission("secretplayer.admin")) {
            sender.sendMessage("§cYou do not have permission.");
            return true;
        }
        List<String> phantoms = new ArrayList<>(plugin.registry().names());
        if (phantoms.isEmpty()) {
            sender.sendMessage("§eThere are no registered phantoms.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§eUsage: /all <follow|stalk|stare|peek|hold|scene|stop|goto> [arguments]");
            return true;
        }

        String action = args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "stop" -> {
                for (String phantom : phantoms) plugin.actors().stop(phantom);
                sender.sendMessage("§aStopped all behaviour for " + phantoms.size() + " phantom(s).");
            }
            case "follow", "stalk", "stare", "peek" -> {
                if (!(sender instanceof Player) || args.length != 2) {
                    sender.sendMessage("§cUsage: /all " + action + " <online-player> (in-game only)");
                    return true;
                }
                Player target = plugin.getServer().getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage("§cThat player is not online.");
                    return true;
                }
                int successful = 0;
                for (String phantom : phantoms) {
                    boolean started = switch (action) {
                        case "peek" -> plugin.actors().peek(phantom, target);
                        case "stare" -> plugin.actors().stare(phantom, target);
                        default -> plugin.actors().follow(phantom, target, action.equals("stalk"));
                    };
                    if (started) successful++;
                }
                sender.sendMessage("§a" + successful + " of " + phantoms.size() + " phantom(s) started "
                        + action + " for " + target.getName() + ".");
                if (successful < phantoms.size()) {
                    sender.sendMessage("§eSome phantoms could not find a safe, already-loaded spawn position.");
                }
            }
            case "scene" -> {
                if (!(sender instanceof Player target) || args.length != 2) {
                    sender.sendMessage("§cUsage: /all scene <" + String.join("|", plugin.scenes().keySet()) + "|random> (in-game only)");
                    return true;
                }
                PhantomScene scene = args[1].equalsIgnoreCase("random")
                        ? plugin.randomScene()
                        : plugin.scenes().get(args[1].toLowerCase(Locale.ROOT));
                if (scene == null) {
                    sender.sendMessage("§cUnknown scene. Available: " + String.join(", ", plugin.scenes().keySet()));
                    return true;
                }
                int started = 0;
                for (String phantom : phantoms) {
                    if (plugin.actors().playScene(phantom, target, scene)) started++;
                }
                sender.sendMessage("§aStarted scene '" + scene.id() + "' for " + started + " of "
                        + phantoms.size() + " phantom(s), targeting " + target.getName() + ".");
            }
            case "hold" -> {
                if (!(sender instanceof Player player) || args.length != 2) {
                    sender.sendMessage("§cUsage: /all hold <item> (in-game only)");
                    return true;
                }
                Material material = Material.matchMaterial(args[1]);
                if (material == null || !material.isItem()) {
                    sender.sendMessage("§cUnknown item: " + args[1]);
                    return true;
                }
                int held = 0;
                int index = 0;
                for (String phantom : phantoms) {
                    PhantomSpawnPolicy.Offset offset = PhantomSpawnPolicy.fallbackOffsets()
                            .get(index % PhantomSpawnPolicy.fallbackOffsets().size());
                    org.bukkit.Location slot = player.getLocation().clone().add(offset.x(), 0, offset.z());
                    if (plugin.actors().hold(phantom, material, slot)) held++;
                    index++;
                }
                sender.sendMessage("§a" + held + " of " + phantoms.size() + " phantom(s) are now holding "
                        + material.name().toLowerCase(Locale.ROOT) + ".");
                if (held < phantoms.size()) sender.sendMessage("§eSome phantoms had no safe spawn position.");
            }
            case "goto" -> {
                if (!(sender instanceof Player player) || args.length != 4) {
                    sender.sendMessage("§cUsage: /all goto <x> <y> <z> (in-game only)");
                    return true;
                }
                try {
                    double x = Double.parseDouble(args[1]);
                    double y = Double.parseDouble(args[2]);
                    double z = Double.parseDouble(args[3]);
                    if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                            || y < player.getWorld().getMinHeight() || y >= player.getWorld().getMaxHeight()) {
                        throw new NumberFormatException();
                    }
                    org.bukkit.Location destination = new org.bukkit.Location(player.getWorld(), x, y, z);
                    if (!player.getWorld().getWorldBorder().isInside(destination)) {
                        sender.sendMessage("§cThat destination is outside the world border.");
                        return true;
                    }
                    int moved = 0;
                    for (String phantom : phantoms) {
                        if (plugin.actors().goTo(phantom, player.getWorld(), x, y, z)) moved++;
                    }
                    sender.sendMessage("§aMoved " + moved + " of " + phantoms.size() + " phantom(s) to the selected coordinates.");
                    if (moved < phantoms.size()) {
                        sender.sendMessage("§eSome destinations were unsafe or in unloaded chunks; those phantoms were not moved.");
                    }
                } catch (NumberFormatException exception) {
                    sender.sendMessage("§cCoordinates must be finite numbers inside the world's height.");
                }
            }
            default -> sender.sendMessage("§cSupported actions: follow, stalk, stare, peek, hold, scene, goto, stop.");
        }
        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        if (!sender.hasPermission("secretplayer.admin")) return List.of();
        if (args.length == 1) return matching(List.of("follow", "stalk", "stare", "peek", "hold", "scene", "goto", "stop"), args[0]);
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
}
