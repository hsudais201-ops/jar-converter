package com.vismp.secretplayer;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * Stable, validated identity data shared by client-side player representations.
 * This is profile metadata only; it does not create a Bukkit Player or NPC entity.
 */
public record PhantomProfile(UUID uniqueId, String name) {
    public PhantomProfile {
        if (uniqueId == null) throw new IllegalArgumentException("uniqueId cannot be null");
        if (!NamePolicy.isValid(name)) throw new IllegalArgumentException("Invalid Minecraft profile name");
    }

    public static PhantomProfile forName(String name) {
        if (!NamePolicy.isValid(name)) throw new IllegalArgumentException("Invalid Minecraft profile name");
        UUID id = UUID.nameUUIDFromBytes(("secretplayer:" + name.toLowerCase(Locale.ROOT))
                .getBytes(StandardCharsets.UTF_8));
        return new PhantomProfile(id, name);
    }
}
