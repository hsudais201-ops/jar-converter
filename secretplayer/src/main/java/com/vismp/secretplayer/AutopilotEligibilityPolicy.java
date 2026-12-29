package com.vismp.secretplayer;

import java.util.Collection;
import java.util.Locale;

/** Pure world and player opt-out checks for automatic horror events. */
public final class AutopilotEligibilityPolicy {
    private AutopilotEligibilityPolicy() { }

    public static boolean isEligible(String worldName, Collection<String> disabledWorlds,
                                     boolean optedOut) {
        if (worldName == null || worldName.isBlank() || optedOut) return false;
        if (disabledWorlds == null || disabledWorlds.isEmpty()) return true;
        String candidate = worldName.toLowerCase(Locale.ROOT);
        return disabledWorlds.stream().filter(java.util.Objects::nonNull)
                .map(name -> name.toLowerCase(Locale.ROOT))
                .noneMatch(candidate::equals);
    }
}
