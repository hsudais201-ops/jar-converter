package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhantomProfileTest {
    @Test
    void profileIdentityIsStableAndCaseInsensitive() {
        PhantomProfile first = PhantomProfile.forName("Watcher_01");
        PhantomProfile same = PhantomProfile.forName("watcher_01");
        assertEquals(first.uniqueId(), same.uniqueId());
        assertEquals("Watcher_01", first.name());
        assertEquals("watcher_01", same.name());
    }

    @Test
    void differentNamesHaveDifferentIdentities() {
        assertNotEquals(PhantomProfile.forName("Watcher_01").uniqueId(),
                PhantomProfile.forName("Watcher_02").uniqueId());
    }

    @Test
    void rejectsInvalidMinecraftNames() {
        assertThrows(IllegalArgumentException.class, () -> PhantomProfile.forName("ab"));
        assertThrows(IllegalArgumentException.class, () -> PhantomProfile.forName("name with spaces"));
        assertThrows(IllegalArgumentException.class, () -> PhantomProfile.forName("this_name_is_way_too_long"));
        assertThrows(IllegalArgumentException.class, () -> new PhantomProfile(null, "Watcher_01"));
    }
}
