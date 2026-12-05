package com.caissa.engine.uci;

/**
 * Maps UCI_Elo onto several independent strength controls.
 *
 * Low levels use shallower searches, node limits, evaluation noise and a
 * greater probability of choosing a plausible non-best move. Maximum
 * strength removes every artificial restriction.
 */
record StrengthProfile(
        boolean limited,
        int elo,
        int maximumDepth,
        long maximumNodes,
        int evaluationNoiseCp,
        int alternativeMoveChancePercent,
        int alternativeMoveWindowCp) {

    static final int MIN_ELO = 600;
    static final int MAX_ELO = 3000;

    static StrengthProfile unlimited() {
        return new StrengthProfile(
                false,
                MAX_ELO,
                0,
                0L,
                0,
                0,
                0);
    }

    static StrengthProfile forElo(int requestedElo) {
        int elo = Math.max(MIN_ELO, Math.min(MAX_ELO, requestedElo));

        double progress = (elo - MIN_ELO)
                / (double) (MAX_ELO - MIN_ELO);

        /*
         * A curved mapping gives the lower half useful separation while
         * allowing high levels to grow rapidly in search cost.
         */
        double curve = progress * progress;

        int depth = interpolateInt(2, 18, curve);
        long nodes = interpolateLong(800L, 3_000_000L, curve * curve);

        int noise = interpolateInt(220, 5, progress);
        int alternativeChance = interpolateInt(60, 2, progress);
        int alternativeWindow = interpolateInt(350, 20, progress);

        return new StrengthProfile(
                true,
                elo,
                depth,
                nodes,
                noise,
                alternativeChance,
                alternativeWindow);
    }

    int applyDepthLimit(int requestedDepth) {
        if (!limited || maximumDepth == 0) {
            return requestedDepth;
        }

        if (requestedDepth == 0) {
            return maximumDepth;
        }

        return Math.min(requestedDepth, maximumDepth);
    }

    long applyNodeLimit(long requestedNodes) {
        if (!limited || maximumNodes == 0L) {
            return requestedNodes;
        }

        if (requestedNodes == 0L) {
            return maximumNodes;
        }

        return Math.min(requestedNodes, maximumNodes);
    }

    private static int interpolateInt(
            int low,
            int high,
            double progress) {

        return (int) Math.round(low + (high - low) * progress);
    }

    private static long interpolateLong(
            long low,
            long high,
            double progress) {

        return Math.round(low + (high - low) * progress);
    }
}
