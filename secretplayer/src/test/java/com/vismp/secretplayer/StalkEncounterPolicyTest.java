package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StalkEncounterPolicyTest {
    @Test void detectsTargetMovingTowardNearbyHidingArea() {
        assertTrue(StalkEncounterPolicy.targetApproachingArea(1,0,5,0,0.12,0.55,10));
    }

    @Test void ignoresTargetsMovingAwayAcrossOrTooFarFromHidingArea() {
        assertFalse(StalkEncounterPolicy.targetApproachingArea(-1,0,5,0,0.12,0.55,10));
        assertFalse(StalkEncounterPolicy.targetApproachingArea(0,1,5,0,0.12,0.55,10));
        assertFalse(StalkEncounterPolicy.targetApproachingArea(1,0,12,0,0.12,0.55,10));
    }

    @Test void pauseScheduleIsReproducibleAndBounded() {
        int first=StalkEncounterPolicy.pauseDuration(42L,7,false,100,100,3);
        assertEquals(first,StalkEncounterPolicy.pauseDuration(42L,7,false,100,100,3));
        assertTrue(first>=1&&first<=3);
    }

    @Test void zeroChanceNeverPausesAndCertainChanceAlwaysPauses() {
        assertEquals(0,StalkEncounterPolicy.pauseDuration(5L,1,false,0,0,3));
        assertTrue(StalkEncounterPolicy.pauseDuration(5L,1,false,100,100,3)>=1);
    }

    @Test void movingTargetsReceiveLowerPauseChance() {
        int stationary=0,moving=0;
        for(int sample=0;sample<500;sample++){
            if(StalkEncounterPolicy.pauseDuration(91L,sample,false,20,5,3)>0)stationary++;
            if(StalkEncounterPolicy.pauseDuration(91L,sample,true,20,5,3)>0)moving++;
        }
        assertTrue(stationary>moving);
    }

    @Test void rejectsInvalidMeasurementsAndPauseSettings() {
        assertThrows(IllegalArgumentException.class,()->StalkEncounterPolicy.targetApproachingArea(
                Double.NaN,0,1,0,0.1,0.5,5));
        assertThrows(IllegalArgumentException.class,()->StalkEncounterPolicy.pauseDuration(1,0,false,101,5,3));
        assertThrows(IllegalArgumentException.class,()->StalkEncounterPolicy.pauseDuration(1,0,false,10,5,0));
    }
}
