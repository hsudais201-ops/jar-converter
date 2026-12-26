package com.vismp.secretplayer;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Tracks active phantom behaviours by their real-player target. */
final class PhantomTargetRegistry {
    private final Map<String, UUID> targets = new LinkedHashMap<>();

    void track(String phantom, UUID target) {
        targets.put(normalize(phantom), target);
    }

    void clear(String phantom) {
        targets.remove(normalize(phantom));
    }

    Set<String> matching(UUID target) {
        return targets.entrySet().stream()
                .filter(entry -> entry.getValue().equals(target))
                .map(Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    void clearAll() {
        targets.clear();
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
