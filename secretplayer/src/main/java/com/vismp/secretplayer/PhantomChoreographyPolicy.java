package com.vismp.secretplayer;

/** Pure timing and spacing rules for coordinated, multi-phantom scene playback. */
final class PhantomChoreographyPolicy {
    private static final int APPROACH_STAGGER_TICKS = 20;
    private static final int KNOCK_STAGGER_TICKS = 30;
    private static final int CLUE_STAGGER_TICKS = 25;
    private static final int VANISH_STAGGER_TICKS = 15;
    private static final double APPROACH_LANE_SPACING = 2.0;

    private PhantomChoreographyPolicy() { }

    static int additionalDelayTicks(PhantomScene.Action action, int rank) {
        if (action == null || rank < 0) return 0;
        int perRank = switch (action) {
            case APPROACH_TARGET -> APPROACH_STAGGER_TICKS;
            case KNOCK, WHISPER, FOOTSTEP, GLASS_TAP, DOOR_CREAK, BLINDNESS_PULSE, PARTICLE_BURST, AMBIENT_SOUND, SHOW_TITLE, SHOW_ACTION_BAR -> KNOCK_STAGGER_TICKS;
            case LEAVE_SIGN -> CLUE_STAGGER_TICKS;
            case VANISH -> VANISH_STAGGER_TICKS;
            case WAIT -> 0;
        };
        return Math.min(1200, rank * perRank);
    }

    static double approachLaneOffset(int rank, int count) {
        if (count <= 1 || rank < 0 || rank >= count) return 0.0;
        return (rank - (count - 1) / 2.0) * APPROACH_LANE_SPACING;
    }

    static int boundedDelay(int baseDelay, PhantomScene.Action action, int rank) {
        int base = Math.max(0, Math.min(12_000, baseDelay));
        return Math.min(12_000, base + additionalDelayTicks(action, rank));
    }
}
