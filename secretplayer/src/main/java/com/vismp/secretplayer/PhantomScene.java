package com.vismp.secretplayer;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Immutable, Bukkit-independent description of a chained phantom scene.
 * Runtime execution is deliberately handled by a later service so definitions
 * can be validated and tested without loading a Minecraft server.
 */
public record PhantomScene(String id, List<Step> steps) {
    public enum Action {
        APPROACH_TARGET,
        KNOCK,
        WHISPER,
        FOOTSTEP,
        GLASS_TAP,
        DOOR_CREAK,
        WAIT,
        LEAVE_SIGN,
        VANISH,
        SHOW_TITLE,
        SHOW_ACTION_BAR,
        PARTICLE_BURST,
        AMBIENT_SOUND,
        BLINDNESS_PULSE
    }

    public record Step(Action action, int delayTicks, String text) {
        public Step {
            if (action == null) throw new IllegalArgumentException("action is required");
            if (delayTicks < 0 || delayTicks > 12_000) {
                throw new IllegalArgumentException("delayTicks must be between 0 and 12000");
            }
            if (text != null && text.length() > 80) {
                throw new IllegalArgumentException("scene text cannot exceed 80 characters");
            }
            if (text != null && text.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("scene text cannot contain control characters or line breaks");
            }
            if (requiresText(action) && (text == null || text.isBlank())) {
                throw new IllegalArgumentException(action + " requires text");
            }
            if (!requiresText(action) && text != null) {
                throw new IllegalArgumentException("text is not valid for " + action);
            }
        }
    }

    public PhantomScene {
        if (id == null || !id.matches("[a-z][a-z0-9_]{1,31}")) {
            throw new IllegalArgumentException("scene id must be 2-32 lowercase letters, digits, or underscores");
        }
        if (steps == null || steps.isEmpty() || steps.size() > 32) {
            throw new IllegalArgumentException("scene must contain 1-32 steps");
        }
        steps = List.copyOf(steps);
        if (steps.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("scene steps cannot contain null");
        }
        if (steps.get(steps.size() - 1).action() != Action.VANISH) {
            throw new IllegalArgumentException("scene must end with VANISH");
        }
        for (int i = 0; i < steps.size() - 1; i++) {
            if (steps.get(i).action() == Action.VANISH) {
                throw new IllegalArgumentException("VANISH is only valid as the final scene action");
            }
        }
    }

    private static boolean requiresText(Action action) {
        return action == Action.LEAVE_SIGN || action == Action.SHOW_TITLE || action == Action.SHOW_ACTION_BAR;
    }

    /** Selects one built-in scene uniformly at random. */
    public static PhantomScene randomBuiltIn() {
        List<PhantomScene> scenes = List.copyOf(builtIns().values());
        return scenes.get(ThreadLocalRandom.current().nextInt(scenes.size()));
    }

    /** Built-in, non-destructive scene definitions. */
    public static Map<String, PhantomScene> builtIns() {
        PhantomScene visitor = new PhantomScene("visitor", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.KNOCK, 10, null),
                new Step(Action.WAIT, 40, null),
                new Step(Action.LEAVE_SIGN, 0, "I was here."),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene knocker = new PhantomScene("knocker", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.KNOCK, 10, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.KNOCK, 0, null),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene watcher = new PhantomScene("watcher", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 60, null),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene doorstep = new PhantomScene("doorstep", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.KNOCK, 10, null),
                new Step(Action.WAIT, 40, null),
                new Step(Action.LEAVE_SIGN, 0, "You heard me."),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene visitorTwice = new PhantomScene("visitor_twice", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.KNOCK, 10, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.KNOCK, 0, null),
                new Step(Action.WAIT, 40, null),
                new Step(Action.LEAVE_SIGN, 0, "Still here."),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene lateArrival = new PhantomScene("late_arrival", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 100, null),
                new Step(Action.KNOCK, 0, null),
                new Step(Action.WAIT, 60, null),
                new Step(Action.LEAVE_SIGN, 0, "TOO LATE."),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene whisper = new PhantomScene("whisper", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.WHISPER, 0, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene footsteps = new PhantomScene("footsteps", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 20, null),
                new Step(Action.FOOTSTEP, 0, null),
                new Step(Action.WAIT, 10, null),
                new Step(Action.FOOTSTEP, 0, null),
                new Step(Action.WAIT, 10, null),
                new Step(Action.KNOCK, 0, null),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene windowTap = new PhantomScene("window_tap", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.GLASS_TAP, 0, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene handleTurn = new PhantomScene("handle_turn", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.DOOR_CREAK, 0, null),
                new Step(Action.WAIT, 20, null),
                new Step(Action.KNOCK, 0, null),
                new Step(Action.WAIT, 20, null),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene blackout = new PhantomScene("blackout", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 20, null),
                new Step(Action.AMBIENT_SOUND, 0, null),
                new Step(Action.BLINDNESS_PULSE, 5, null),
                new Step(Action.SHOW_TITLE, 0, "LOOK BEHIND YOU"),
                new Step(Action.WAIT, 20, null),
                new Step(Action.VANISH, 20, null)
        ));
        PhantomScene distantEcho = new PhantomScene("distant_echo", List.of(
                new Step(Action.APPROACH_TARGET, 0, null),
                new Step(Action.WAIT, 30, null),
                new Step(Action.PARTICLE_BURST, 0, null),
                new Step(Action.AMBIENT_SOUND, 10, null),
                new Step(Action.SHOW_ACTION_BAR, 0, "I HEARD YOU."),
                new Step(Action.WAIT, 30, null),
                new Step(Action.VANISH, 20, null)
        ));
        return Map.ofEntries(
                Map.entry(visitor.id(), visitor),
                Map.entry(knocker.id(), knocker),
                Map.entry(watcher.id(), watcher),
                Map.entry(doorstep.id(), doorstep),
                Map.entry(visitorTwice.id(), visitorTwice),
                Map.entry(lateArrival.id(), lateArrival),
                Map.entry(whisper.id(), whisper),
                Map.entry(footsteps.id(), footsteps),
                Map.entry(distantEcho.id(), distantEcho),
                Map.entry(windowTap.id(), windowTap),
                Map.entry(blackout.id(), blackout),
                Map.entry(handleTurn.id(), handleTurn)
        );
    }
}
