package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;

class BoundedPathfinderTest {
    @Test void findsDeterministicRouteAroundWall() {
        var start = new BoundedPathfinder.Node(0, 0); var goal = new BoundedPathfinder.Node(4, 0);
        var walkable = (java.util.function.Predicate<BoundedPathfinder.Node>) n ->
                !(n.x() >= 1 && n.x() <= 3 && n.z() == 0);
        var first = BoundedPathfinder.nextStep(start, goal, 8, 160, walkable, (a,b) -> true);
        assertTrue(first.isPresent()); assertNotEquals(0, first.get().z());
        assertEquals(first, BoundedPathfinder.nextStep(start, goal, 8, 160, walkable, (a,b) -> true));
    }
    @Test void doesNotCutDiagonallyThroughBlockedCorner() {
        var next = BoundedPathfinder.nextStep(new BoundedPathfinder.Node(0,0),
                new BoundedPathfinder.Node(1,1), 4, 32,
                n -> !n.equals(new BoundedPathfinder.Node(1,0)) && !n.equals(new BoundedPathfinder.Node(0,1)),
                (a,b) -> true);
        assertTrue(next.isEmpty());
    }
    @Test void returnsEmptyWhenNoRouteOrBudgetIsExhausted() {
        var start = new BoundedPathfinder.Node(0,0); var goal = new BoundedPathfinder.Node(4,0);
        assertTrue(BoundedPathfinder.nextStep(start,goal,4,32,n -> false,(a,b)->true).isEmpty());
        assertTrue(BoundedPathfinder.nextStep(start,goal,4,1,n -> true,(a,b)->true).isEmpty());
    }
    @Test void rejectsInvalidBounds() {
        assertThrows(IllegalArgumentException.class, () -> BoundedPathfinder.nextStep(
                new BoundedPathfinder.Node(0,0), new BoundedPathfinder.Node(1,0), 100, 32, n -> true, (a,b) -> true));
    }
    @Test void alreadyAtGoalHasNoNextStep() {
        var node = new BoundedPathfinder.Node(2,3);
        assertEquals(Optional.empty(), BoundedPathfinder.nextStep(node,node,4,32,n->true,(a,b)->true));
    }
}
