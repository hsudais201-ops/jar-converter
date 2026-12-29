package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhantomDeceptionPolicyTest {
    @Test void phantomsTakeOppositeFlanksAroundFocusedActor() {
        assertEquals(-1,PhantomDeceptionPolicy.flankSide(0,1,3));
        assertEquals(1,PhantomDeceptionPolicy.flankSide(2,1,3));
    }

    @Test void actorsOnSameSideReceiveSeparatedFlankDistances() {
        assertEquals(5.5,PhantomDeceptionPolicy.flankDistance(0,1),0.0001);
        assertEquals(7.0,PhantomDeceptionPolicy.flankDistance(0,2),0.0001);
    }

    @Test void focusedActorDoesNotFlankItself() {
        assertEquals(0,PhantomDeceptionPolicy.flankSide(1,1,3));
    }

    @Test void singleActorHasNoGroupFlank() {
        assertEquals(0,PhantomDeceptionPolicy.flankSide(0,0,1));
    }

    @Test void invalidRolesAreNeutralAndDistancesBounded() {
        assertEquals(0,PhantomDeceptionPolicy.flankSide(-1,0,2));
        assertEquals(0.0,PhantomDeceptionPolicy.flankDistance(-1,0));
        assertEquals(8.0,PhantomDeceptionPolicy.flankDistance(0,99));
    }

    @Test void flankAssignmentIsDeterministic() {
        int first=PhantomDeceptionPolicy.flankSide(2,0,3);
        int second=PhantomDeceptionPolicy.flankSide(2,0,3);
        assertEquals(first,second);
    }
}
