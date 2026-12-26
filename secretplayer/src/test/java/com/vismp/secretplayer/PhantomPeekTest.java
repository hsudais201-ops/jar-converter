package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhantomPeekTest {
    @Test
    void createsOppositeSideOffsetsPerpendicularToTargetDirection() {
        PhantomPeek.Offset[] offsets=PhantomPeek.sideOffsets(0,0,0,5,1.25);
        assertEquals(2,offsets.length);
        assertEquals(1.25,Math.abs(offsets[0].x()),0.0001);
        assertEquals(0.0,offsets[0].z(),0.0001);
        assertEquals(1.25,Math.abs(offsets[1].x()),0.0001);
        assertEquals(0.0,offsets[1].z(),0.0001);
        assertEquals(0.0,offsets[0].x()+offsets[1].x(),0.0001);
    }
    @Test
    void handlesCoincidentHorizontalPositions() {
        PhantomPeek.Offset[] offsets=PhantomPeek.sideOffsets(2,3,2,3,1);
        assertEquals(2,offsets.length);
        assertEquals(1.0,Math.hypot(offsets[0].x(),offsets[0].z()),0.0001);
        assertEquals(1.0,Math.hypot(offsets[1].x(),offsets[1].z()),0.0001);
        assertEquals(0.0,offsets[0].x()+offsets[1].x(),0.0001);
        assertEquals(0.0,offsets[0].z()+offsets[1].z(),0.0001);
    }
    @Test
    void rejectsInvalidCoordinatesAndDistance() {
        assertThrows(IllegalArgumentException.class,()->PhantomPeek.sideOffsets(Double.NaN,0,0,1,1));
        assertThrows(IllegalArgumentException.class,()->PhantomPeek.sideOffsets(0,0,0,1,0));
    }
}
