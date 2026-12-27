package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhantomGroupResponsePolicyTest {
    @Test void approachingPlayerMakesLeadActorRetreatAndOthersHold() {
        assertEquals(PhantomGroupResponsePolicy.Response.RETREAT,
                PhantomGroupResponsePolicy.choose(1,0,1,0,0,3));
        assertEquals(PhantomGroupResponsePolicy.Response.HOLD,
                PhantomGroupResponsePolicy.choose(1,0,1,0,1,3));
    }

    @Test void fleeingPlayerCausesGroupToDisperseByStableOuterRoles() {
        assertEquals(PhantomGroupResponsePolicy.Response.DISPERSE_LEFT,
                PhantomGroupResponsePolicy.choose(-1,0,1,0,0,3));
        assertEquals(PhantomGroupResponsePolicy.Response.HOLD,
                PhantomGroupResponsePolicy.choose(-1,0,1,0,1,3));
        assertEquals(PhantomGroupResponsePolicy.Response.DISPERSE_RIGHT,
                PhantomGroupResponsePolicy.choose(-1,0,1,0,2,3));
    }

    @Test void singleActorRetreatsRatherThanDispersing() {
        assertEquals(PhantomGroupResponsePolicy.Response.RETREAT,
                PhantomGroupResponsePolicy.choose(-1,0,1,0,0,1));
    }

    @Test void ignoresSlowOrSidewaysMovement() {
        assertEquals(PhantomGroupResponsePolicy.Response.NONE,
                PhantomGroupResponsePolicy.choose(0.1,0,1,0,0,2));
        assertEquals(PhantomGroupResponsePolicy.Response.NONE,
                PhantomGroupResponsePolicy.choose(0,1,1,0,0,2));
    }

    @Test void invalidAndNonFiniteInputsAreNeutral() {
        assertEquals(PhantomGroupResponsePolicy.Response.NONE,
                PhantomGroupResponsePolicy.choose(Double.NaN,0,1,0,0,2));
        assertEquals(PhantomGroupResponsePolicy.Response.NONE,
                PhantomGroupResponsePolicy.choose(1,0,1,0,-1,2));
        assertEquals(PhantomGroupResponsePolicy.Response.NONE,
                PhantomGroupResponsePolicy.choose(1,0,1,0,2,2));
    }

    @Test void decisionsAreDeterministicAndBoundedToKnownResponses() {
        var first = PhantomGroupResponsePolicy.choose(-1,0,1,0,0,3);
        var second = PhantomGroupResponsePolicy.choose(-1,0,1,0,0,3);
        assertSame(first, second);
        assertTrue(first == PhantomGroupResponsePolicy.Response.DISPERSE_LEFT);
    }
}
