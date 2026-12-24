package com.vissmp.smartgen.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Builds permission-safe, context-aware command suggestions. */
public final class CommandSuggestions {
    private static final List<String> COMMANDS = List.of(
            "biome", "capture", "copy", "delete", "generate", "import", "imports", "info", "list", "paste",
            "pos1", "pos2", "remove", "random", "rarity", "reload", "retry", "spawn", "status",
            "test", "tune", "undo", "mode", "loot", "mobs", "mobtypes", "stats", "spacing", "rotation", "chance", "world", "height", "help"
    );
    private static final List<String> ROTATIONS = List.of(
            "NONE", "CLOCKWISE_90", "CLOCKWISE_180", "COUNTERCLOCKWISE_90", "RANDOM"
    );
    private static final List<String> MIRRORS = List.of("NONE", "LEFT_RIGHT", "FRONT_BACK");
    private static final List<String> TUNING_KEYS = List.of(
            "chance", "spacing", "mindistance", "maxdistance", "terrain",
            "repeatcooldown", "attempts", "candidates", "rotation", "mirror", "mode",
            "searchradius", "searchstep", "searchcandidates", "searchsamples"
    );
    private static final Set<String> STRUCTURE_LOOKUPS = Set.of(
            "test", "spawn", "paste", "generate", "random", "copy", "capture", "info", "delete", "rarity", "biome", "mode", "spacing", "rotation", "chance", "world", "height"
    );
    private static final Set<String> PLACEMENT_COMMANDS = Set.of(
            "test", "spawn", "paste", "generate"
    );

    private CommandSuggestions() {}

    public static List<String> complete(String[] args, Collection<String> structureNames) {
        return complete(args, structureNames, List.of(), List.of());
    }

    public static List<String> complete(String[] args, Collection<String> structureNames,
                                        Collection<String> mobTypes) {
        return complete(args, structureNames, mobTypes, List.of());
    }

    public static List<String> complete(String[] args, Collection<String> structureNames,
                                        Collection<String> mobTypes, Collection<String> worldNames) {
        if (args == null || args.length == 0) return COMMANDS;
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 1) return matching(COMMANDS, args[0]);

        if (args.length == 2) {
            if (sub.equals("remove")) return matching(List.of("confirm"), args[1]);
            if (sub.equals("mobs")) { List<String> options = new ArrayList<>(); options.add("limits"); options.addAll(sorted(structureNames)); return matching(options, args[1]); }
            if (sub.equals("loot")) return matching(List.of("mark", "unmark"), args[1]);
            if (STRUCTURE_LOOKUPS.contains(sub)) return matching(sorted(structureNames), args[1]);
            if (sub.equals("tune")) return matching(TUNING_KEYS, args[1]);
            if (sub.equals("mode")) return matching(sorted(structureNames), args[1]);
            if (sub.equals("spacing") || sub.equals("rotation") || sub.equals("chance") || sub.equals("world") || sub.equals("height")) return matching(sorted(structureNames), args[1]);
            if (sub.equals("undo")) return matching(List.of("1", "2", "3", "4", "5"), args[1]);
        }

        if (args.length == 3) {
            if (sub.equals("capture") || sub.equals("copy")) return matching(List.of("confirm"), args[2]);
            if (sub.equals("delete")) return matching(List.of("confirm"), args[2]);
            if (PLACEMENT_COMMANDS.contains(sub)) return matching(ROTATIONS, args[2]);
            if (sub.equals("biome")) { List<String> options = new ArrayList<>(); options.add("all"); options.addAll(java.util.Arrays.stream(org.bukkit.block.Biome.values()).map(org.bukkit.block.Biome::name).toList()); return matching(options, args[2]); }
            if (sub.equals("rarity")) return matching(List.of("1.0"), args[2]);
            if (sub.equals("mode")) return matching(List.of("SKY", "LAND", "UNDERGROUND"), args[2]);
            if (sub.equals("rotation")) return matching(List.of("NONE", "CLOCKWISE_90", "CLOCKWISE_180", "COUNTERCLOCKWISE_90", "RANDOM", "default"), args[2]);
            if (sub.equals("spacing")) return matching(List.of("default", "100", "250", "300", "500", "1000"), args[2]);
            if (sub.equals("chance")) return matching(List.of("default", "0", "0.01", "0.05", "0.1", "0.25", "0.5", "0.75", "1"), args[2]);
            if (sub.equals("world")) {
                List<String> options = new ArrayList<>(sorted(worldNames));
                options.add("all");
                options.add("default");
                return matching(options, args[2]);
            }
            if (sub.equals("height")) return matching(List.of("default", "-64", "0", "64"), args[2]);
            if (sub.equals("tune")) {
                String setting = args[1].toLowerCase(Locale.ROOT);
                if (setting.equals("rotation")) return matching(ROTATIONS, args[2]);
                if (setting.equals("mirror")) return matching(List.of("true", "false"), args[2]);
                if (setting.equals("mode")) return matching(List.of("SKY", "LAND", "UNDERGROUND"), args[2]);
            }
        }

        if (sub.equals("mobs") && args.length == 3 && !args[1].equalsIgnoreCase("limits"))
            return matching(List.of("list", "add", "remove", "clear"), args[2]);
        if (sub.equals("mobs") && args.length == 4
                && (args[2].equalsIgnoreCase("add") || args[2].equalsIgnoreCase("remove")))
            return matching(sorted(mobTypes), args[3]);
        if (sub.equals("biome") && args.length == 4) return matching(List.of("100", "250", "500", "1000", "off"), args[3]);
        if (sub.equals("height") && args.length == 4) return matching(List.of("-64", "0", "64", "128", "256", "320"), args[3]);
        if (args.length == 4 && PLACEMENT_COMMANDS.contains(sub))
            return matching(MIRRORS, args[3]);
        return List.of();
    }

    private static List<String> sorted(Collection<String> values) {
        if (values == null || values.isEmpty()) return List.of();
        return values.stream().filter(value -> value != null && !value.isBlank())
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private static List<String> matching(Collection<String> values, String prefix) {
        String start = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(start)) matches.add(value);
        }
        return List.copyOf(matches);
    }
}
