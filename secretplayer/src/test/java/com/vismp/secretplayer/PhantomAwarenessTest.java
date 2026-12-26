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
 @Test void stalkerIsHiddenWhileWatched() {
  assertFalse(PhantomAwareness.shouldBeVisible(true));
 }
 @Test void stalkerReappearsWhenPlayerLooksAway() {
  assertTrue(PhantomAwareness.shouldBeVisible(false));
 }
 @Test void blockedRetreatDoesNotConsumeAttempt() {
  assertEquals(3,PhantomAwareness.remainingRetreats(3,false));
 }
 @Test void successfulRetreatConsumesOneAttempt() {
  assertEquals(2,PhantomAwareness.remainingRetreats(3,true));
 }
 @Test void retreatAttemptsNeverBecomeNegative() {
  assertEquals(0,PhantomAwareness.remainingRetreats(0,true));
 }
 @Test void rejectsNegativeRetreatCount() {
  assertThrows(IllegalArgumentException.class,()->PhantomAwareness.remainingRetreats(-1,true));
 }
 @Test void rejectsInvalidVectorsAndCone() {
  assertFalse(PhantomAwareness.isLookingAt(0,0,0,0,0,0,0,0,1,true,30));
  assertFalse(PhantomAwareness.isLookingAt(Double.NaN,0,1,0,0,0,0,0,1,true,30));
  assertFalse(PhantomAwareness.isLookingAt(0,0,1,0,0,0,0,0,1,true,181));
 }
}
