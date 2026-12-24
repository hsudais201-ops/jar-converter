package com.vissmp.smartgen.command;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Central permission policy for the SmartGen command tree. */
public final class CommandAccessPolicy {
    private CommandAccessPolicy() {}

    public static String requiredPermission(String subcommand) {
        String sub = subcommand == null ? "" : subcommand.toLowerCase(Locale.ROOT);
        return sub.equals("pos1") || sub.equals("pos2") || sub.equals("help")
                ? "vissmpgen.use" : "vissmpgen.admin";
    }

    public static List<String> visibleSuggestions(Collection<String> suggestions,
                                                   boolean admin, boolean selectionUser) {
        if (admin) return List.copyOf(suggestions);
        if (!selectionUser) return List.of();
        return suggestions.stream()
                .filter(value -> value.equals("pos1") || value.equals("pos2") || value.equals("help"))
                .toList();
    }
}
