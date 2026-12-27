package com.vismp.secretplayer;

import java.util.List;

/** Only remove a temporary clue when every sign text line is still in its original state. */
final class SceneSignOwnershipPolicy {
    private SceneSignOwnershipPolicy() { }

    static boolean isUnedited(String expectedText, List<String> frontLines, List<String> backLines) {
        if (expectedText == null || frontLines == null || backLines == null
                || frontLines.size() != 4 || backLines.size() != 4
                || !expectedText.equals(frontLines.get(0))) {
            return false;
        }
        for (int line = 1; line < 4; line++) {
            if (!"".equals(frontLines.get(line))) return false;
        }
        for (String line : backLines) {
            if (!"".equals(line)) return false;
        }
        return true;
    }
}
