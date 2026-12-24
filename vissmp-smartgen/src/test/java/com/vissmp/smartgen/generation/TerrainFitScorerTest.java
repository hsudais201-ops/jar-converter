package com.vissmp.smartgen.generation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerrainFitScorerTest {
    @Test
    void flatFootprintThatBlendsIntoSurroundingsGetsBestScore() {
        double score = TerrainFitScorer.score(
                new int[]{70, 70, 70, 70}, 2, 2,
                new int[]{70, 70, 70, 70, 70, 70, 70, 70}, 0);
        assertEquals(0.0, score, 0.0001);
    }

    @Test
    void abruptTerrainEdgesArePenalized() {
        double natural = TerrainFitScorer.score(
                new int[]{70, 70, 70, 70}, 2, 2,
                new int[]{70, 70, 70, 70, 70, 70, 70, 70}, 0);
        double abrupt = TerrainFitScorer.score(
                new int[]{74, 74, 70, 70}, 2, 2,
                new int[]{70, 70, 70, 70, 70, 70, 70, 70}, 0);
        assertTrue(abrupt > natural);
    }

    @Test
    void handlesOneBlockWideFootprintsWithoutOverweightingTheirEdges() {
        double score = TerrainFitScorer.score(
                new int[]{70, 70, 70}, 1, 3,
                new int[]{70, 70, 70, 70, 70, 70, 70, 70}, 0);
        assertEquals(0.0, score, 0.0001);
    }

    @Test
    void wetColumnsAreStronglyDiscouraged() {
        double dry = TerrainFitScorer.score(
                new int[]{70, 70, 70, 70}, 2, 2,
                new int[]{70, 70, 70, 70}, 0);
        double wet = TerrainFitScorer.score(
                new int[]{70, 70, 70, 70}, 2, 2,
                new int[]{70, 70, 70, 70}, 1);
        assertEquals(100.0, wet - dry, 0.0001);
    }

    @Test
    void rejectsInvalidSamples() {
        assertThrows(IllegalArgumentException.class, () ->
                TerrainFitScorer.score(new int[]{70}, 2, 2, new int[]{70}, 0));
        assertThrows(IllegalArgumentException.class, () ->
                TerrainFitScorer.score(new int[]{70}, 1, 1, new int[0], 0));
    }
}
