package com.caissa.engine.uci;

import com.caissa.engine.board.Colour;

/**
 * Converts the UCI clock into soft and hard per-move budgets.
 *
 * The soft limit is the normal target. The hard limit is a safety ceiling
 * that preserves emergency time and absorbs JVM scheduling delays.
 */
final class TimeManager {
    static final long MOVE_OVERHEAD_MILLIS = 30L;
    static final long EMERGENCY_RESERVE_MILLIS = 120L;
    private static final int DEFAULT_MOVES_TO_GO = 30;

    TimeBudget computeBudget(GoParams params, int sideToMove) {
        if (params.moveTimeMillis > 0L) {
            long hard = Math.max(
                    1L,
                    params.moveTimeMillis - MOVE_OVERHEAD_MILLIS);
            long soft = Math.max(1L, hard * 9L / 10L);
            return new TimeBudget(soft, hard);
        }

        long remaining = sideToMove == Colour.WHITE
                ? params.whiteTimeMillis
                : params.blackTimeMillis;

        long increment = sideToMove == Colour.WHITE
                ? params.whiteIncrementMillis
                : params.blackIncrementMillis;

        if (remaining <= 0L) {
            return TimeBudget.none();
        }

        long usable = Math.max(
                1L,
                remaining
                        - MOVE_OVERHEAD_MILLIS
                        - EMERGENCY_RESERVE_MILLIS);

        int movesToGo = params.movesToGo > 0
                ? params.movesToGo
                : DEFAULT_MOVES_TO_GO;

        long base = usable / Math.max(1, movesToGo);
        long incrementUse = increment * 3L / 4L;

        long soft = Math.max(1L, base + incrementUse);

        long hard = Math.max(
                soft,
                Math.min(
                        usable,
                        soft * 3L));

        // Never spend more than half the usable clock on one ordinary move.
        hard = Math.min(hard, Math.max(1L, usable / 2L));

        if (soft > hard) {
            soft = hard;
        }

        return new TimeBudget(soft, hard);
    }

    /**
     * Compatibility helper used by older tests.
     */
    long computeBudgetMillis(GoParams params, int sideToMove) {
        return computeBudget(params, sideToMove).hardMillis();
    }
}
