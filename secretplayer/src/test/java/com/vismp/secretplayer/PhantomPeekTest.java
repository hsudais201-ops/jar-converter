package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.List;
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
    void diagonalOffsetsRemainPerpendicularAndBounded() {
        PhantomPeek.Offset[] offsets=PhantomPeek.sideOffsets(1,2,4,6,2.0);
        for(PhantomPeek.Offset offset:offsets){
            assertEquals(0.0,3*offset.x()+4*offset.z(),0.0001);
            assertEquals(2.0,Math.hypot(offset.x(),offset.z()),0.0001);
        }
        assertEquals(0.0,offsets[0].x()+offsets[1].x(),0.0001);
        assertEquals(0.0,offsets[0].z()+offsets[1].z(),0.0001);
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
    @Test
    void choosesSafeVisibleCandidateNearPreferredDistance() {
        var near = new PhantomPeek.Candidate(1, 0, 2.0, true, true, false);
        var preferred = new PhantomPeek.Candidate(2, 0, 3.4, true, true, false);
        assertSame(preferred, PhantomPeek.choose(List.of(near, preferred)));
    }
    @Test
    void rejectsUnsafeHiddenAndRecentlyUsedCandidates() {
        var unsafe = new PhantomPeek.Candidate(0, 0, 3.5, false, true, false);
        var hidden = new PhantomPeek.Candidate(1, 0, 3.5, true, false, false);
        var recent = new PhantomPeek.Candidate(2, 0, 3.5, true, true, true);
        assertNull(PhantomPeek.choose(List.of(unsafe, hidden, recent)));
    }
    @Test
    void deterministicallyBreaksEqualScores() {
        var right = new PhantomPeek.Candidate(2, 0, 3.5, true, true, false);
        var left = new PhantomPeek.Candidate(-2, 0, 3.5, true, true, false);
        assertSame(left, PhantomPeek.choose(List.of(right, left)));
    }
    @Test
    void ignoresMalformedCandidateMeasurements() {
        var malformed = new PhantomPeek.Candidate(0, 0, Double.NaN, true, true, false);
        var valid = new PhantomPeek.Candidate(1, 0, 3.5, true, true, false);
        assertSame(valid, PhantomPeek.choose(List.of(malformed, valid)));
    }
}
