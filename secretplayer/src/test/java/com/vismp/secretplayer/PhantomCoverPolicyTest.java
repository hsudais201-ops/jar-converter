package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PhantomCoverPolicyTest {
    @Test
    void prefersConcealedPositionNearFiveBlocks() {
        var close = new PhantomCoverPolicy.Candidate(1, 0, 3.0, true, true, false);
        var preferred = new PhantomCoverPolicy.Candidate(2, 0, 4.9, true, true, false);
        assertSame(preferred, PhantomCoverPolicy.choose(List.of(close, preferred)));
    }

    @Test
    void rejectsExposedUnsafeRecentAndOutOfRangeCandidates() {
        var exposed = new PhantomCoverPolicy.Candidate(0, 0, 5, true, false, false);
        var unsafe = new PhantomCoverPolicy.Candidate(1, 0, 5, false, true, false);
        var recent = new PhantomCoverPolicy.Candidate(2, 0, 5, true, true, true);
        var tooClose = new PhantomCoverPolicy.Candidate(3, 0, 2.0, true, true, false);
        var tooFar = new PhantomCoverPolicy.Candidate(4, 0, 9.5, true, true, false);
        assertNull(PhantomCoverPolicy.choose(List.of(exposed, unsafe, recent, tooClose, tooFar)));
    }

    @Test
    void deterministicallyBreaksEqualScores() {
        var right = new PhantomCoverPolicy.Candidate(2, 0, 5, true, true, false);
        var left = new PhantomCoverPolicy.Candidate(-2, 0, 5, true, true, false);
        assertSame(left, PhantomCoverPolicy.choose(List.of(right, left)));
    }

    @Test
    void ignoresMalformedCandidateMeasurements() {
        var malformed = new PhantomCoverPolicy.Candidate(0, 0, Double.NaN, true, true, false);
        var valid = new PhantomCoverPolicy.Candidate(1, 0, 5, true, true, false);
        assertSame(valid, PhantomCoverPolicy.choose(List.of(malformed, valid)));
    }

    @Test
    void emptyAndNullCandidateListsHaveNoSelection() {
        assertNull(PhantomCoverPolicy.choose(List.of()));
        assertNull(PhantomCoverPolicy.choose(null));
    }
}
