package com.caissa.engine.uci;

import com.caissa.engine.board.Colour;

/**
 * Converts the remaining clock into a per-move time budget.
 *
 * The budget is a fraction of remaining time plus most of the increment, with
 * a safety margin so the engine never oversteps.
 */
final class TimeManager {
    private static final long MOVE_OVERHEAD_MILLIS = 30L;
    private static final int DEFAULT_MOVES_TO_GO = 30;

    long computeBudgetMillis(GoParams params, int sideToMove) {
        if (params.moveTimeMillis > 0L) {
            return Math.max(1L, params.moveTimeMillis - MOVE_OVERHEAD_MILLIS);
        }

        long remaining = sideToMove == Colour.WHITE
                ? params.whiteTimeMillis
                : params.blackTimeMillis;

        long increment = sideToMove == Colour.WHITE
                ? params.whiteIncrementMillis
                : params.blackIncrementMillis;

        if (remaining <= 0L) {
            return 0L;
        }

        int movesToGo = params.movesToGo > 0
                ? params.movesToGo
                : DEFAULT_MOVES_TO_GO;

        long budget = remaining / movesToGo
                + increment * 3L / 4L;

        long cap = Math.max(1L, remaining - MOVE_OVERHEAD_MILLIS);
        budget = Math.min(budget, remaining / 2L);

        return Math.max(1L, Math.min(budget, cap));
    }
}
