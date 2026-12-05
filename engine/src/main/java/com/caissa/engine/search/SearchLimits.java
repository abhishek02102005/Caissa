package com.caissa.engine.search;

/**
 * Search limits. A value of zero means unlimited for that field.
 *
 * softTimeMillis is the preferred thinking time. The engine may stop after a
 * completed iteration when the best move is stable.
 *
 * hardTimeMillis is the absolute safety stop checked inside the search.
 */
public record SearchLimits(
        int depth,
        long softTimeMillis,
        long hardTimeMillis,
        long nodeLimit) {

    public SearchLimits {
        if (depth < 0
                || softTimeMillis < 0
                || hardTimeMillis < 0
                || nodeLimit < 0) {
            throw new IllegalArgumentException(
                    "Search limits cannot be negative");
        }

        if (softTimeMillis > 0
                && hardTimeMillis > 0
                && softTimeMillis > hardTimeMillis) {
            throw new IllegalArgumentException(
                    "Soft limit cannot exceed hard limit");
        }
    }

    public static SearchLimits depth(int depth) {
        return new SearchLimits(depth, 0L, 0L, 0L);
    }

    public static SearchLimits moveTime(long milliseconds) {
        return new SearchLimits(0, milliseconds, milliseconds, 0L);
    }

    public static SearchLimits nodes(long nodes) {
        return new SearchLimits(0, 0L, 0L, nodes);
    }
}
