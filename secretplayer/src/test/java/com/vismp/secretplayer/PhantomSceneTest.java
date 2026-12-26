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
    void sceneDefinitionIsDefensivelyCopied() {
        var steps = new java.util.ArrayList<PhantomScene.Step>();
        steps.add(new PhantomScene.Step(PhantomScene.Action.VANISH, 0, null));
        PhantomScene scene = new PhantomScene("vanish", steps);
        steps.clear();
        assertEquals(1, scene.steps().size());
    }
}
