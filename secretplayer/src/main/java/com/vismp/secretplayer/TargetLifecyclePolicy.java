package com.vismp.secretplayer;

import java.util.LinkedHashSet;
import java.util.Set;

/** Combines every behaviour kind that must stop when a target leaves or dies. */
final class TargetLifecyclePolicy {
    private TargetLifecyclePolicy() { }

    static boolean shouldRemoveProxy(boolean targetOnline, boolean actorValid) {
        return !targetOnline || !actorValid;
    }

    static Set<String> collectAssigned(Set<String> persistentBehaviours, Set<String> sceneBehaviours) {
        LinkedHashSet<String> assigned = new LinkedHashSet<>();
        if (persistentBehaviours != null) assigned.addAll(persistentBehaviours);
        if (sceneBehaviours != null) assigned.addAll(sceneBehaviours);
        return Set.copyOf(assigned);
    }
}
