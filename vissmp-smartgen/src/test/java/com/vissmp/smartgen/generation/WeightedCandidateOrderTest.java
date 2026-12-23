package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class WeightedCandidateOrderTest {
    private record Candidate(String name, double weight) {}

    @Test void returnsAtMostTheRequestedNumberWithoutRepeatingCandidates() {
        List<Candidate> candidates = List.of(
                new Candidate("ruins", 5), new Candidate("tower", 2),
                new Candidate("camp", 1), new Candidate("shrine", 3));
        List<Candidate> result = WeightedCandidateOrder.select(
                candidates, Candidate::weight, 3, new Random(42));
        assertEquals(3, result.size());
        assertEquals(3, result.stream().map(Candidate::name).distinct().count());
        assertTrue(candidates.containsAll(result));
    }

    @Test void ignoresNonPositiveAndNonFiniteWeights() {
        List<Candidate> candidates = List.of(
                new Candidate("valid", 1), new Candidate("zero", 0),
                new Candidate("negative", -2), new Candidate("nan", Double.NaN),
                new Candidate("infinite", Double.POSITIVE_INFINITY));
        assertEquals(List.of(new Candidate("valid", 1)),
                WeightedCandidateOrder.select(candidates, Candidate::weight, 10, new Random(1)));
    }

    @Test void capsSelectionToAvailableCandidatesAndHandlesEmptyInput() {
        List<String> candidates = List.of("a", "b");
        assertEquals(2, WeightedCandidateOrder.select(candidates, ignored -> 1, 10, new Random(2)).size());
        assertTrue(WeightedCandidateOrder.select(List.<String>of(), ignored -> 1, 5, new Random(2)).isEmpty());
        assertTrue(WeightedCandidateOrder.select(candidates, ignored -> 1, 0, new Random(2)).isEmpty());
    }

    @Test void rejectsMissingDependencies() {
        assertThrows(NullPointerException.class,
                () -> WeightedCandidateOrder.select(null, ignored -> 1, 2, new Random(1)));
        assertThrows(NullPointerException.class,
                () -> WeightedCandidateOrder.select(List.of("a"), null, 2, new Random(1)));
        assertThrows(NullPointerException.class,
                () -> WeightedCandidateOrder.select(List.of("a"), ignored -> 1, 2, null));
    }
}
