package com.vismp.secretplayer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PhantomAwarenessTest {
 @Test void detectsTargetAhead() {
  assertTrue(PhantomAwareness.isLookingAt(0,0,1,0,1.6,0,0,1.6,5,true,30));
 }
 @Test void rejectsTargetOutsideCone() {
  assertFalse(PhantomAwareness.isLookingAt(0,0,1,0,1.6,0,5,1.6,0,true,30));
 }
 @Test void requiresLineOfSight() {
  assertFalse(PhantomAwareness.isLookingAt(0,0,1,0,1.6,0,0,1.6,5,false,30));
 }
 @Test void rejectsInvalidVectorsAndCone() {
  assertFalse(PhantomAwareness.isLookingAt(0,0,0,0,0,0,0,0,1,true,30));
  assertFalse(PhantomAwareness.isLookingAt(Double.NaN,0,1,0,0,0,0,0,1,true,30));
  assertFalse(PhantomAwareness.isLookingAt(0,0,1,0,0,0,0,0,1,true,181));
 }
}
