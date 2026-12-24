package com.vissmp.smartgen.command;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandAccessPolicyTest {
    @Test void onlyPositionCommandsUseSelectionPermission() {
        assertEquals("vissmpgen.use", CommandAccessPolicy.requiredPermission("pos1"));
        assertEquals("vissmpgen.use", CommandAccessPolicy.requiredPermission("POS2"));
        assertEquals("vissmpgen.admin", CommandAccessPolicy.requiredPermission("copy"));
        assertEquals("vissmpgen.admin", CommandAccessPolicy.requiredPermission("reload"));
    }

    @Test void helpIsAvailableToSelectionUsers() {
        assertEquals("vissmpgen.use", CommandAccessPolicy.requiredPermission("help"));
    }

    @Test void worldRemovalIsAdminOnly() {
        assertEquals("vissmpgen.admin", CommandAccessPolicy.requiredPermission("remove"));
    }

    @Test void lootAdministrationIsAdminOnly() {
        assertEquals("vissmpgen.admin", CommandAccessPolicy.requiredPermission("loot"));
    }

    @Test void placementModeIsAdminOnly() {
        assertEquals("vissmpgen.admin", CommandAccessPolicy.requiredPermission("mode"));
    }

    @Test void limitsNonAdminSuggestionsToSelectionCommands() {
        var suggestions = List.of("pos1", "pos2", "help", "paste", "copy");
        assertEquals(suggestions, CommandAccessPolicy.visibleSuggestions(suggestions, true, true));
        assertEquals(List.of("pos1", "pos2", "help"),
                CommandAccessPolicy.visibleSuggestions(suggestions, false, true));
        assertTrue(CommandAccessPolicy.visibleSuggestions(suggestions, false, false).isEmpty());
    }
}
