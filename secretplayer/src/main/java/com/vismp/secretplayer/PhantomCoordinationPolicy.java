package com.vismp.secretplayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Pure, deterministic spacing and timing assignments for phantoms sharing a target. */
final class PhantomCoordinationPolicy {
    private static final double SLOT_SPACING_BLOCKS = 2.4;
    private static final int STAGGER_TICKS_PER_SLOT = 8;

    record Assignment(int rank, int count, double lateralOffset, int staggerTicks) { }

    private PhantomCoordinationPolicy() { }

    static Assignment single() {
        return new Assignment(0, 1, 0.0, 0);
    }

    static Assignment assign(Collection<String> phantomNames, String phantom) {
        if (phantomNames == null || phantom == null || phantom.isBlank()) return single();
        List<String> ordered = new ArrayList<>();
        for (String name : phantomNames) {
            if (name != null && !name.isBlank()) ordered.add(name.toLowerCase(Locale.ROOT));
        }
        ordered.sort(Comparator.naturalOrder());
        String wanted = phantom.toLowerCase(Locale.ROOT);
        int rank = ordered.indexOf(wanted);
        if (rank < 0 || ordered.isEmpty()) return single();
        int count = ordered.size();
        return new Assignment(rank, count, lateralOffset(rank, count),
                Math.min(40, rank * STAGGER_TICKS_PER_SLOT));
    }

    static double lateralOffset(int rank, int count) {
        if (count <= 1 || rank < 0 || rank >= count) return 0.0;
        return (rank - (count - 1) / 2.0) * SLOT_SPACING_BLOCKS;
    }
}
