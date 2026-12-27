package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PhantomSceneTest {
    @Test
    void visitorSceneHasExpectedOrderedBeats() {
        PhantomScene scene = PhantomScene.builtIns().get("visitor");
        assertNotNull(scene);
        assertEquals(List.of(
                PhantomScene.Action.APPROACH_TARGET,
                PhantomScene.Action.KNOCK,
                PhantomScene.Action.WAIT,
                PhantomScene.Action.LEAVE_SIGN,
                PhantomScene.Action.VANISH
        ), scene.steps().stream().map(PhantomScene.Step::action).toList());
        assertEquals("I was here.", scene.steps().get(3).text());
    }

    @Test
    void knockerSceneHasTwoKnocksWithAWaitBetweenThem() {
        PhantomScene scene = PhantomScene.builtIns().get("knocker");
        assertNotNull(scene);
        assertEquals(List.of(
                PhantomScene.Action.APPROACH_TARGET,
                PhantomScene.Action.KNOCK,
                PhantomScene.Action.WAIT,
                PhantomScene.Action.KNOCK,
                PhantomScene.Action.VANISH
        ), scene.steps().stream().map(PhantomScene.Step::action).toList());
    }

    @Test
    void watcherSceneApproachesWaitsAndVanishesWithoutAClue() {
        PhantomScene scene = PhantomScene.builtIns().get("watcher");
        assertNotNull(scene);
        assertEquals(List.of(
                PhantomScene.Action.APPROACH_TARGET,
                PhantomScene.Action.WAIT,
                PhantomScene.Action.VANISH
        ), scene.steps().stream().map(PhantomScene.Step::action).toList());
        assertEquals(60, scene.steps().get(1).delayTicks());
    }

    @Test
    void doorstepSceneLeavesItsOwnDistinctMessage() {
        PhantomScene scene = PhantomScene.builtIns().get("doorstep");
        assertNotNull(scene);
        assertEquals("You heard me.", scene.steps().get(3).text());
        assertEquals(PhantomScene.Action.LEAVE_SIGN, scene.steps().get(3).action());
    }

    @Test
    void visitorTwiceSceneHasTwoKnocksAndAClue() {
        PhantomScene scene = PhantomScene.builtIns().get("visitor_twice");
        assertNotNull(scene);
        assertEquals(2, scene.steps().stream()
                .filter(step -> step.action() == PhantomScene.Action.KNOCK).count());
        assertEquals("Still here.", scene.steps().get(5).text());
        assertEquals(PhantomScene.Action.VANISH,
                scene.steps().get(scene.steps().size() - 1).action());
    }

    @Test
    void lateArrivalSceneUsesAQuietDelayBeforeTheKnockAndLeavesAClue() {
        PhantomScene scene = PhantomScene.builtIns().get("late_arrival");
        assertNotNull(scene);
        assertEquals(100, scene.steps().get(1).delayTicks());
        assertEquals(PhantomScene.Action.KNOCK, scene.steps().get(2).action());
        assertEquals("TOO LATE.", scene.steps().get(4).text());
        assertEquals(PhantomScene.Action.VANISH, scene.steps().get(5).action());
    }

    @Test
    void whisperSceneUsesAQuietSoundBeatBeforeVanishing() {
        PhantomScene scene = PhantomScene.builtIns().get("whisper");
        assertNotNull(scene);
        assertEquals(PhantomScene.Action.WHISPER, scene.steps().get(2).action());
        assertEquals(PhantomScene.Action.WAIT, scene.steps().get(3).action());
        assertEquals(PhantomScene.Action.VANISH, scene.steps().get(4).action());
    }

    @Test
    void footstepsScenePlacesTwoDistantFootstepsBeforeTheKnock() {
        PhantomScene scene = PhantomScene.builtIns().get("footsteps");
        assertNotNull(scene);
        assertEquals(2, scene.steps().stream()
                .filter(step -> step.action() == PhantomScene.Action.FOOTSTEP).count());
        assertEquals(PhantomScene.Action.KNOCK, scene.steps().get(6).action());
        assertEquals(PhantomScene.Action.VANISH, scene.steps().get(7).action());
    }

    @Test
    void blackoutSceneUsesOnlyShortBoundedScreenEffectAndEndsCleanly() {
        PhantomScene scene = PhantomScene.builtIns().get("blackout");
        assertNotNull(scene);
        assertTrue(scene.steps().stream().anyMatch(step -> step.action() == PhantomScene.Action.BLINDNESS_PULSE));
        assertTrue(scene.steps().stream().anyMatch(step -> step.action() == PhantomScene.Action.AMBIENT_SOUND));
        assertEquals("LOOK BEHIND YOU", scene.steps().stream()
                .filter(step -> step.action() == PhantomScene.Action.SHOW_TITLE)
                .findFirst().orElseThrow().text());
        assertEquals(PhantomScene.Action.VANISH, scene.steps().get(scene.steps().size() - 1).action());
    }

    @Test
    void everyBuiltInSceneEndsWithVanishAndHasValidStepCount() {
        assertTrue(PhantomScene.builtIns().size() >= 5);
        PhantomScene.builtIns().values().forEach(scene -> {
            assertEquals(PhantomScene.Action.VANISH,
                    scene.steps().get(scene.steps().size() - 1).action());
            assertTrue(scene.steps().size() <= 32);
        });
    }

    @Test
    void randomBuiltInAlwaysReturnsOneOfTheRegisteredScenes() {
        var scenes = PhantomScene.builtIns();
        for (int i = 0; i < 500; i++) {
            PhantomScene selected = PhantomScene.randomBuiltIn();
            assertNotNull(selected);
            assertTrue(scenes.containsKey(selected.id()));
            assertEquals(scenes.get(selected.id()).id(), selected.id());
        }
    }

    @Test
    void builtInCatalogIsImmutable() {
        assertThrows(UnsupportedOperationException.class,
                () -> PhantomScene.builtIns().put("other", PhantomScene.builtIns().get("visitor")));
    }

    @Test
    void sceneMustEndWithVanish() {
        assertThrows(IllegalArgumentException.class, () -> new PhantomScene("bad_scene",
                List.of(new PhantomScene.Step(PhantomScene.Action.WAIT, 1, null))));
    }

    @Test
    void vanishCannotAppearBeforeTheFinalAction() {
        assertThrows(IllegalArgumentException.class, () -> new PhantomScene("early_vanish",
                List.of(
                        new PhantomScene.Step(PhantomScene.Action.VANISH, 0, null),
                        new PhantomScene.Step(PhantomScene.Action.WAIT, 1, null),
                        new PhantomScene.Step(PhantomScene.Action.VANISH, 0, null))));
    }

    @Test
    void sceneTextRejectsLineBreaksAndControlCharacters() {
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.LEAVE_SIGN, 0, "first\nsecond"));
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.SHOW_TITLE, 0, "first\tsecond"));
    }

    @Test
    void signStepRequiresNonBlankText() {
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.LEAVE_SIGN, 0, " "));
    }

    @Test
    void textIsRejectedForNonSignSteps() {
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.WAIT, 0, "unexpected"));
    }

    @Test
    void rejectsOutOfRangeDelayAndLongSignText() {
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.WAIT, 12_001, null));
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.LEAVE_SIGN, 0, "x".repeat(81)));
    }

    @Test
    void expandedAtmosphereActionsAcceptOnlyTheirRequiredText() {
        assertDoesNotThrow(() -> new PhantomScene.Step(PhantomScene.Action.SHOW_TITLE, 0, "DON'T TURN"));
        assertDoesNotThrow(() -> new PhantomScene.Step(PhantomScene.Action.SHOW_ACTION_BAR, 0, "Behind you."));
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.SHOW_TITLE, 0, null));
        assertThrows(IllegalArgumentException.class,
                () -> new PhantomScene.Step(PhantomScene.Action.PARTICLE_BURST, 0, "unexpected"));
    }

    @Test
    void distantEchoSceneCombinesParticleSoundAndActionBar() {
        PhantomScene scene = PhantomScene.builtIns().get("distant_echo");
        assertNotNull(scene);
        assertTrue(scene.steps().stream().anyMatch(step -> step.action() == PhantomScene.Action.PARTICLE_BURST));
        assertTrue(scene.steps().stream().anyMatch(step -> step.action() == PhantomScene.Action.AMBIENT_SOUND));
        assertEquals("I HEARD YOU.", scene.steps().stream()
                .filter(step -> step.action() == PhantomScene.Action.SHOW_ACTION_BAR)
                .findFirst().orElseThrow().text());
    }

    @Test
    void sceneDefinitionIsDefensivelyCopied() {
        var steps = new java.util.ArrayList<PhantomScene.Step>();
        steps.add(new PhantomScene.Step(PhantomScene.Action.VANISH, 0, null));
        PhantomScene scene = new PhantomScene("vanish", steps);
        steps.clear();
        assertEquals(1, scene.steps().size());
    }

    @Test
    void windowTapSceneContainsQuietGlassCue() {
        PhantomScene scene = PhantomScene.builtIns().get("window_tap");
        assertNotNull(scene);
        assertTrue(scene.steps().stream().anyMatch(step -> step.action() == PhantomScene.Action.GLASS_TAP));
        assertEquals(PhantomScene.Action.VANISH, scene.steps().get(scene.steps().size() - 1).action());
    }

    @Test
    void handleTurnSceneUsesSoundOnlyDoorInteraction() {
        PhantomScene scene = PhantomScene.builtIns().get("handle_turn");
        assertNotNull(scene);
        assertTrue(scene.steps().stream().anyMatch(step -> step.action() == PhantomScene.Action.DOOR_CREAK));
        assertEquals(PhantomScene.Action.VANISH, scene.steps().get(scene.steps().size() - 1).action());
    }
}
