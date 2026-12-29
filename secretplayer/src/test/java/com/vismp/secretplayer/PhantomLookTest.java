package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PhantomLookTest {
    @Test
    void yawFacesNorthAndEastUsingMinecraftRotationConvention() {
        assertEquals(0.0f, PhantomLook.yaw(0, 0, 0, 5), 0.001f);
        assertEquals(-90.0f, PhantomLook.yaw(0, 0, 5, 0), 0.001f);
    }

    @Test
    void pitchLooksUpAndDown() {
        assertEquals(-45.0f, PhantomLook.pitch(0, 0, 0, 0, 5, 5), 0.001f);
        assertEquals(45.0f, PhantomLook.pitch(0, 5, 0, 0, 0, 5), 0.001f);
    }

    @Test
    void pitchIsZeroForLevelTarget() {
        assertEquals(0.0f, PhantomLook.pitch(0, 2, 0, 0, 2, 5), 0.001f);
    }
}
