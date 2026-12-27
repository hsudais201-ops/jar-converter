package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PhantomCoordinationPolicyTest {
    @Test void assignsDistinctSymmetricLanesToPhantoms() {
        var left = PhantomCoordinationPolicy.assign(List.of("Alpha", "Bravo", "Charlie"), "alpha");
        var middle = PhantomCoordinationPolicy.assign(List.of("Alpha", "Bravo", "Charlie"), "bravo");
        var right = PhantomCoordinationPolicy.assign(List.of("Alpha", "Bravo", "Charlie"), "charlie");
        assertEquals(-2.4, left.lateralOffset(), 0.0001);
        assertEquals(0.0, middle.lateralOffset(), 0.0001);
        assertEquals(2.4, right.lateralOffset(), 0.0001);
    }

    @Test void assignmentIsIndependentOfInputCollectionOrder() {
        var first = PhantomCoordinationPolicy.assign(List.of("Zulu", "Alpha", "Mike"), "mike");
        var second = PhantomCoordinationPolicy.assign(List.of("Mike", "Zulu", "Alpha"), "MIKE");
        assertEquals(first, second);
    }

    @Test void staggersBehaviourStartByStableSlot() {
        var first = PhantomCoordinationPolicy.assign(List.of("a", "b", "c"), "a");
        var second = PhantomCoordinationPolicy.assign(List.of("a", "b", "c"), "b");
        var third = PhantomCoordinationPolicy.assign(List.of("a", "b", "c"), "c");
        assertEquals(0, first.staggerTicks());
        assertEquals(8, second.staggerTicks());
        assertEquals(16, third.staggerTicks());
    }

    @Test void remainingPhantomsReceiveRebalancedLanesAfterMemberLeaves() {
        var remainingLeft = PhantomCoordinationPolicy.assign(List.of("Alpha", "Charlie"), "alpha");
        var remainingRight = PhantomCoordinationPolicy.assign(List.of("Alpha", "Charlie"), "charlie");
        assertEquals(2, remainingLeft.count());
        assertEquals(0, remainingLeft.rank());
        assertEquals(1, remainingRight.rank());
        assertEquals(-1.2, remainingLeft.lateralOffset(), 0.0001);
        assertEquals(1.2, remainingRight.lateralOffset(), 0.0001);
    }

    @Test void singleOrUnknownPhantomUsesNeutralAssignment() {
        assertEquals(PhantomCoordinationPolicy.single(),
                PhantomCoordinationPolicy.assign(List.of("a"), "a"));
        assertEquals(PhantomCoordinationPolicy.single(),
                PhantomCoordinationPolicy.assign(List.of("a"), "missing"));
    }

    @Test void rejectsInvalidLaneIndicesWithoutProducingOffsets() {
        assertEquals(0.0, PhantomCoordinationPolicy.lateralOffset(-1, 3));
        assertEquals(0.0, PhantomCoordinationPolicy.lateralOffset(3, 3));
        assertEquals(0.0, PhantomCoordinationPolicy.lateralOffset(0, 0));
    }

    @Test void capsMaximumStaggerForLargeGroups() {
        var assignment = PhantomCoordinationPolicy.assign(
                java.util.stream.IntStream.range(0, 20).mapToObj(i -> "p" + i).toList(), "p9");
        assertTrue(assignment.staggerTicks() <= 40);
    }
}
