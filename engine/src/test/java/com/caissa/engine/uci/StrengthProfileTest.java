package com.caissa.engine.uci;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrengthProfileTest {
    @Test
    void unlimitedProfileHasNoArtificialLimits() {
        StrengthProfile profile = StrengthProfile.unlimited();

        assertFalse(profile.limited());
        assertEquals(0, profile.applyDepthLimit(0));
        assertEquals(20, profile.applyDepthLimit(20));
        assertEquals(0L, profile.applyNodeLimit(0L));
        assertEquals(1_000_000L, profile.applyNodeLimit(1_000_000L));
        assertEquals(0, profile.evaluationNoiseCp());
        assertEquals(0, profile.alternativeMoveChancePercent());
    }

    @Test
    void minimumEloUsesStrongRestrictions() {
        StrengthProfile profile = StrengthProfile.forElo(600);

        assertTrue(profile.limited());
        assertEquals(600, profile.elo());
        assertEquals(2, profile.maximumDepth());
        assertEquals(800L, profile.maximumNodes());
        assertEquals(220, profile.evaluationNoiseCp());
        assertEquals(60, profile.alternativeMoveChancePercent());
    }

    @Test
    void maximumLimitedEloRemainsBelowUnlimitedMode() {
        StrengthProfile profile = StrengthProfile.forElo(3000);

        assertTrue(profile.limited());
        assertEquals(18, profile.maximumDepth());
        assertEquals(3_000_000L, profile.maximumNodes());
        assertEquals(5, profile.evaluationNoiseCp());
        assertEquals(2, profile.alternativeMoveChancePercent());
    }

    @Test
    void requestedEloIsClampedToSupportedRange() {
        assertEquals(
                StrengthProfile.MIN_ELO,
                StrengthProfile.forElo(100).elo());

        assertEquals(
                StrengthProfile.MAX_ELO,
                StrengthProfile.forElo(5000).elo());
    }

    @Test
    void strengthIncreasesMonotonically() {
        StrengthProfile beginner = StrengthProfile.forElo(800);
        StrengthProfile intermediate = StrengthProfile.forElo(1600);
        StrengthProfile expert = StrengthProfile.forElo(2400);

        assertTrue(beginner.maximumDepth()
                < intermediate.maximumDepth());
        assertTrue(intermediate.maximumDepth()
                < expert.maximumDepth());

        assertTrue(beginner.maximumNodes()
                < intermediate.maximumNodes());
        assertTrue(intermediate.maximumNodes()
                < expert.maximumNodes());

        assertTrue(beginner.evaluationNoiseCp()
                > intermediate.evaluationNoiseCp());
        assertTrue(intermediate.evaluationNoiseCp()
                > expert.evaluationNoiseCp());

        assertTrue(beginner.alternativeMoveChancePercent()
                > intermediate.alternativeMoveChancePercent());
        assertTrue(intermediate.alternativeMoveChancePercent()
                > expert.alternativeMoveChancePercent());
    }

    @Test
    void profileDoesNotExceedExplicitUserLimits() {
        StrengthProfile profile = StrengthProfile.forElo(1200);

        assertEquals(1, profile.applyDepthLimit(1));
        assertEquals(100L, profile.applyNodeLimit(100L));

        assertTrue(profile.applyDepthLimit(0) > 1);
        assertTrue(profile.applyNodeLimit(0L) > 100L);
    }
}
