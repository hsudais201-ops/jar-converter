package com.vismp.secretplayer;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Pure domain model for phantom identities; contains no Bukkit dependencies. */
public final class PhantomRegistry {
    public enum AddResult {
        ADDED, INVALID_NAME, ALREADY_PHANTOM, REAL_PLAYER_NAME, COMMAND_COLLISION, LIMIT_REACHED
    }

    private final Map<String, String> phantoms = new LinkedHashMap<>();
    private final Set<String> everJoined = new LinkedHashSet<>();
    private int maxPhantoms;

    public PhantomRegistry(int maxPhantoms) {
        setMaxPhantoms(maxPhantoms);
    }

    public AddResult add(String name, Set<String> onlineNames, Set<String> commandLabels) {
        if (!NamePolicy.isValid(name)) return AddResult.INVALID_NAME;
        String key = normalize(name);
        if (phantoms.containsKey(key)) return AddResult.ALREADY_PHANTOM;
        if (containsIgnoreCase(everJoined, name) || containsIgnoreCase(onlineNames, name)) {
            return AddResult.REAL_PLAYER_NAME;
        }
        if (containsIgnoreCase(commandLabels, name)) return AddResult.COMMAND_COLLISION;
        if (phantoms.size() >= maxPhantoms) return AddResult.LIMIT_REACHED;
        phantoms.put(key, name);
        return AddResult.ADDED;
    }

    public boolean remove(String name) {
        return name != null && phantoms.remove(normalize(name)) != null;
    }

    public void removeAll() { phantoms.clear(); }

    public void recordJoined(String realPlayerName) {
        if (NamePolicy.isValid(realPlayerName)) everJoined.add(normalize(realPlayerName));
    }

    public boolean contains(String name) {
        return name != null && phantoms.containsKey(normalize(name));
    }

    public Set<String> names() { return Set.copyOf(phantoms.values()); }
    public Set<String> everJoinedNames() { return Set.copyOf(everJoined); }

    public void loadPhantoms(Iterable<String> names) {
        phantoms.clear();
        for (String name : names) {
            if (phantoms.size() >= maxPhantoms) break;
            if (NamePolicy.isValid(name)) phantoms.putIfAbsent(normalize(name), name);
        }
    }

    public void loadEverJoined(Iterable<String> names) {
        everJoined.clear();
        for (String name : names) {
            if (NamePolicy.isValid(name)) everJoined.add(normalize(name));
        }
    }

    public int maxPhantoms() { return maxPhantoms; }

    public void setMaxPhantoms(int maxPhantoms) {
        if (maxPhantoms < 1 || maxPhantoms > 100) {
            throw new IllegalArgumentException("maxPhantoms must be between 1 and 100");
        }
        this.maxPhantoms = maxPhantoms;
    }

    private static String normalize(String value) { return value.toLowerCase(Locale.ROOT); }

    private static boolean containsIgnoreCase(Set<String> values, String candidate) {
        String key = normalize(candidate);
        return values.stream().anyMatch(value -> normalize(value).equals(key));
    }
}
