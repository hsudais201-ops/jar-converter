package com.vissmp.smartgen.command;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CommandSuggestionsTest {
    @Test void suggestsCommandsAndFiltersByPrefix() {
        assertEquals(List.of("spawn", "spacing"), CommandSuggestions.complete(new String[]{"sp"}, List.of()));
        assertEquals(List.of("spawn", "spacing"), CommandSuggestions.complete(new String[]{"spa"}, List.of()));
        assertEquals(List.of("chance"), CommandSuggestions.complete(new String[]{"ch"}, List.of()));
        assertEquals(List.of("height", "help"), CommandSuggestions.complete(new String[]{"he"}, List.of()));
        assertEquals(List.of("world"), CommandSuggestions.complete(new String[]{"wo"}, List.of()));
    }

    @Test void suggestsSavedStructuresForStructureCommands() {
        var names = List.of("castle", "small_house", "tower");
        assertEquals(List.of("small_house"), CommandSuggestions.complete(new String[]{"test", "s"}, names));
        assertEquals(List.of("castle"), CommandSuggestions.complete(new String[]{"delete", "c"}, names));
        assertEquals(List.of("castle"), CommandSuggestions.complete(new String[]{"paste", "c"}, names));
    }

    @Test void suggestsCopyCommandAndReplacementConfirmation() {
        assertTrue(CommandSuggestions.complete(new String[]{"co"}, List.of()).contains("copy"));
        assertEquals(List.of("confirm"), CommandSuggestions.complete(
                new String[]{"copy", "castle", "con"}, List.of("castle")));
    }

    @Test void suggestsCaptureReplacementConfirmation() {
        assertEquals(List.of("confirm"), CommandSuggestions.complete(
                new String[]{"capture", "castle", "con"}, List.of("castle")));
    }

    @Test void suggestsLootMarkAndUnmarkActions() {
        assertEquals(List.of("mark", "unmark"), CommandSuggestions.complete(
                new String[]{"loot", ""}, List.of()));
        assertEquals(List.of("mark"), CommandSuggestions.complete(
                new String[]{"loot", "m"}, List.of()));
    }

    @Test void suggestsLoadedWorldNamesAndWorldResetOptions() {
        assertEquals(List.of("the_end", "world", "world_nether", "all", "default"), CommandSuggestions.complete(
                new String[]{"world", "castle", ""}, List.of("castle"), List.of(),
                List.of("world", "world_nether", "the_end")));
        assertEquals(List.of("world_nether"), CommandSuggestions.complete(
                new String[]{"world", "castle", "world_n"}, List.of("castle"), List.of(),
                List.of("world", "world_nether")));
        assertEquals(List.of("all"), CommandSuggestions.complete(
                new String[]{"world", "castle", "a"}, List.of("castle"), List.of(),
                List.of("world")));
    }

    @Test void suggestsValidHeightRangeArguments() {
        assertEquals(List.of("default"), CommandSuggestions.complete(
                new String[]{"height", "castle", "d"}, List.of("castle")));
        assertEquals(List.of("-64", "0", "64", "128", "256", "320"), CommandSuggestions.complete(
                new String[]{"height", "castle", "-64", ""}, List.of("castle")));
        assertTrue(CommandSuggestions.complete(
                new String[]{"height", "castle", "-64", "default"}, List.of("castle")).isEmpty());
    }

    @Test void suggestsUndoableWorldRemovalConfirmation() {
        assertEquals(List.of("confirm"), CommandSuggestions.complete(
                new String[]{"remove", "con"}, List.of()));
    }

    @Test void suggestsDeleteConfirmationToken() {
        assertEquals(List.of("confirm"), CommandSuggestions.complete(
                new String[]{"delete", "castle", "con"}, List.of("castle")));
        assertTrue(CommandSuggestions.complete(
                new String[]{"delete", "castle", "wrong"}, List.of("castle")).isEmpty());
    }

    @Test void suggestsRotationAndMirrorArguments() {
        assertEquals(List.of("CLOCKWISE_90"), CommandSuggestions.complete(
                new String[]{"paste", "castle", "CLOCKWISE_9"}, List.of("castle")));
        assertEquals(List.of("LEFT_RIGHT"), CommandSuggestions.complete(
                new String[]{"test", "castle", "NONE", "LEFT"}, List.of("castle")));
    }

    @Test void suggestsTuningKeysAndTypedValues() {
        assertTrue(CommandSuggestions.complete(new String[]{"tune", "c"}, List.of()).containsAll(List.of("chance", "candidates")));
        assertEquals(List.of("RANDOM"), CommandSuggestions.complete(
                new String[]{"tune", "rotation", "R"}, List.of()));
        assertEquals(List.of("true"), CommandSuggestions.complete(
                new String[]{"tune", "mirror", "t"}, List.of()));
    }

    @Test void suggestsPlacementModesForTuning() {
        assertEquals(List.of("SKY", "LAND", "UNDERGROUND"), CommandSuggestions.complete(
                new String[]{"tune", "mode", ""}, List.of()));
        assertEquals(List.of("UNDERGROUND"), CommandSuggestions.complete(
                new String[]{"tune", "mode", "u"}, List.of()));
    }

    @Test void suggestsStructureNamesAndPlacementModesForModeCommand() {
        assertEquals(List.of("Castle", "Dungeon"), CommandSuggestions.complete(
                new String[]{"mode", ""}, List.of("Castle", "Dungeon")));
        assertEquals(List.of("SKY", "LAND", "UNDERGROUND"), CommandSuggestions.complete(
                new String[]{"mode", "Castle", ""}, List.of("Castle", "Dungeon")));
        assertEquals(List.of("UNDERGROUND"), CommandSuggestions.complete(
                new String[]{"mode", "Castle", "u"}, List.of("Castle", "Dungeon")));
    }

    @Test void suggestsEveryAvailableMobTypeForMobProfiles() {
        assertEquals(List.of("COD", "COW"), CommandSuggestions.complete(
                new String[]{"mobs", "Castle", "add", "C"}, List.of("Castle"),
                List.of("COW", "COD", "ZOMBIE")));
    }

    @Test void returnsNoSuggestionsForUnknownOrExcessArguments() {
        assertTrue(CommandSuggestions.complete(new String[]{"unknown", "x"}, List.of()).isEmpty());
        assertTrue(CommandSuggestions.complete(new String[]{"spawn", "castle", "NONE", "NONE", "extra"}, List.of()).isEmpty());
    }
}
