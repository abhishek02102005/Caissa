package com.caissa.engine.search;

/**
 * Search limits. A value of zero means unlimited for that field.
 */
public record SearchLimits(
        int depth,
        long moveTimeMillis,
        long nodeLimit) {

    public SearchLimits {
        if (depth < 0 || moveTimeMillis < 0 || nodeLimit < 0) {
            throw new IllegalArgumentException(
                    "Search limits cannot be negative");
        }
    }

    public static SearchLimits depth(int depth) {
        return new SearchLimits(depth, 0L, 0L);
    }

    public static SearchLimits moveTime(long milliseconds) {
        return new SearchLimits(0, milliseconds, 0L);
    }
}
