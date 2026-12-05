package com.caissa.engine.search;

public record SearchInfo(
        int depth,
        int selectiveDepth,
        int score,
        long nodes,
        long timeMillis,
        int hashFull,
        int[] principalVariation) {
}
