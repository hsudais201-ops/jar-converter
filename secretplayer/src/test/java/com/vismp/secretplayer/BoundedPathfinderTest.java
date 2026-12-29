package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;

class BoundedPathfinderTest {
    @Test void findsDeterministicRouteAroundWall() {
        var start = new BoundedPathfinder.Node(0, 0, 0);
        var goal = new BoundedPathfinder.Node(4, 0, 0);
        var walkable = (java.util.function.Predicate<BoundedPathfinder.Node>) n ->
                !(n.x() >= 1 && n.x() <= 3 && n.z() == 0);
        var first = BoundedPathfinder.nextStep(start, goal, 8, 2, 200, walkable, (a,b) -> true);
        assertTrue(first.isPresent()); assertNotEquals(0, first.get().z());
        assertEquals(first, BoundedPathfinder.nextStep(start, goal, 8, 2, 200, walkable, (a,b) -> true));
    }

    @Test void plansOneBlockStepUpAndDown() {
        var start = new BoundedPathfinder.Node(0, 0, 0);
        var upper = new BoundedPathfinder.Node(1, 1, 0);
        var lower = new BoundedPathfinder.Node(1, -1, 0);
        var walkable = (java.util.function.Predicate<BoundedPathfinder.Node>) n ->
                n.equals(start) || n.equals(upper) || n.equals(lower);
        assertEquals(Optional.of(upper), BoundedPathfinder.nextStep(
                start, upper, 4, 2, 32, walkable, (a,b) -> true));
        assertEquals(Optional.of(lower), BoundedPathfinder.nextStep(
                start, lower, 4, 2, 32, walkable, (a,b) -> true));
    }

    @Test void doesNotAllowPureVerticalMovementOrExceedHeightBudget() {
        var start = new BoundedPathfinder.Node(0,0,0);
        var vertical = new BoundedPathfinder.Node(0,1,0);
        var high = new BoundedPathfinder.Node(1,3,0);
        assertTrue(BoundedPathfinder.nextStep(start,vertical,4,2,32,n->true,(a,b)->true).isEmpty());
        assertTrue(BoundedPathfinder.nextStep(start,high,4,2,32,n->true,(a,b)->true).isEmpty());
    }

    @Test void doesNotCutDiagonallyThroughBlockedCorner() {
        var start = new BoundedPathfinder.Node(0,0,0);
        var goal = new BoundedPathfinder.Node(1,0,1);
        var walkable = (java.util.function.Predicate<BoundedPathfinder.Node>) n ->
                n.equals(start) || n.equals(goal);
        assertTrue(BoundedPathfinder.nextStep(start,goal,4,2,32,walkable,(a,b)->true).isEmpty());
    }

    @Test void returnsEmptyWhenNoRouteOrBudgetIsExhausted() {
        var start = new BoundedPathfinder.Node(0,0,0);
        var goal = new BoundedPathfinder.Node(4,0,0);
        assertTrue(BoundedPathfinder.nextStep(start,goal,4,2,32,n -> false,(a,b)->true).isEmpty());
        assertTrue(BoundedPathfinder.nextStep(start,goal,4,2,1,n -> true,(a,b)->true).isEmpty());
    }

    @Test void rejectsInvalidBounds() {
        assertThrows(IllegalArgumentException.class, () -> BoundedPathfinder.nextStep(
                new BoundedPathfinder.Node(0,0,0), new BoundedPathfinder.Node(1,0,0),
                100, 2, 32, n -> true, (a,b) -> true));
    }

    @Test void alreadyAtGoalHasNoNextStep() {
        var node = new BoundedPathfinder.Node(2,3,4);
        assertEquals(Optional.empty(), BoundedPathfinder.nextStep(
                node,node,4,2,32,n->true,(a,b)->true));
    }
}
