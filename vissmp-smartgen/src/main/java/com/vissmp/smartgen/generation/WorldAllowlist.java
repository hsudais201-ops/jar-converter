package com.vissmp.smartgen.generation;

import java.util.List;

/** Case-insensitive global generation world policy. An empty allowlist permits every world. */
public final class WorldAllowlist {
    private WorldAllowlist() {}

    public static boolean isAllowed(List<String> allowedWorlds, String worldName) {
        if (worldName == null || worldName.isBlank()) return false;
        String normalizedWorld = worldName.trim();
        if (allowedWorlds == null || allowedWorlds.isEmpty()) return true;
        return allowedWorlds.stream().filter(name -> name != null && !name.isBlank())
                .map(String::trim)
                .anyMatch(name -> name.equalsIgnoreCase(normalizedWorld));
    }
}
