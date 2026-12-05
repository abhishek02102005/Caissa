package com.caissa.engine.search;

import com.caissa.engine.board.Move;

public record SearchResult(
        int bestMove,
        int score,
        int depth,
        int selectiveDepth,
        long nodes,
        long timeMillis,
        int[] principalVariation,
        boolean stopped) {

    public String bestMoveUci() {
        return Move.toUci(bestMove);
    }
}
