package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SceneSignOwnershipPolicyTest {
    @Test
    void recognisesAnUntouchedFrontOnlyClue() {
        assertTrue(SceneSignOwnershipPolicy.isUnedited("I was here.",
                List.of("I was here.", "", "", ""), List.of("", "", "", "")));
    }

    @Test
    void preservesSignWhenAnyOtherFrontLineWasEdited() {
        assertFalse(SceneSignOwnershipPolicy.isUnedited("I was here.",
                List.of("I was here.", "player note", "", ""), List.of("", "", "", "")));
    }

    @Test
    void preservesSignWhenBackSideWasEdited() {
        assertFalse(SceneSignOwnershipPolicy.isUnedited("I was here.",
                List.of("I was here.", "", "", ""), List.of("edited", "", "", "")));
    }

    @Test
    void preservesSignWhenOriginalClueTextWasChangedOrShapeIsUnknown() {
        assertFalse(SceneSignOwnershipPolicy.isUnedited("I was here.",
                List.of("edited", "", "", ""), List.of("", "", "", "")));
        assertFalse(SceneSignOwnershipPolicy.isUnedited("I was here.",
                List.of("I was here."), List.of("", "", "", "")));
    }
}
