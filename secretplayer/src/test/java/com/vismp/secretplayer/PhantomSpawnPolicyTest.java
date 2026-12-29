package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PhantomSpawnPolicyTest {
    @Test
    void fallbackPositionsAreBoundedDeterministicAndUnique() {
        var offsets = PhantomSpawnPolicy.fallbackOffsets();
        assertFalse(offsets.isEmpty());
        assertEquals(offsets.size(), new HashSet<>(offsets).size());
        assertFalse(offsets.contains(new PhantomSpawnPolicy.Offset(0, 0)));
        assertTrue(offsets.stream().allMatch(o ->
                Math.max(Math.abs(o.x()), Math.abs(o.z())) <= 3));
        assertEquals(new PhantomSpawnPolicy.Offset(2, 0), offsets.get(0));
    }
}
