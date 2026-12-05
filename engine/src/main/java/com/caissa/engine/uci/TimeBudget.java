package com.caissa.engine.uci;

/**
 * Preferred and absolute per-move time budget in milliseconds.
 */
record TimeBudget(long softMillis, long hardMillis) {
    TimeBudget {
        if (softMillis < 0L || hardMillis < 0L) {
            throw new IllegalArgumentException(
                    "Time budget cannot be negative");
        }

        if (softMillis > 0L
                && hardMillis > 0L
                && softMillis > hardMillis) {
            throw new IllegalArgumentException(
                    "Soft time cannot exceed hard time");
        }
    }

    static TimeBudget none() {
        return new TimeBudget(0L, 0L);
    }
}
