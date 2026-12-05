package com.caissa.engine.search;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Move;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchStrengthTest {
    @Test
    void findsBackRankMateInOne() {
        Board board = Board.fromFen(
                "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1");

        SearchResult result = new Search(8).search(
                board, SearchLimits.depth(4), SearchListener.NONE);

        assertEquals("a1a8", Move.toUci(result.bestMove()));
        assertTrue(result.score() >= 29_000);
    }

    @Test
    void deepSearchLeavesBoardUntouched() {
        Board board = Board.fromFen(
                "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/"
                        + "2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        String fen = board.toFen();
        long key = board.zobristKey();

        new Search(16).search(
                board, SearchLimits.depth(6), SearchListener.NONE);

        assertEquals(fen, board.toFen());
        assertEquals(key, board.zobristKey());
        assertEquals(0, board.undoPly());
    }

    @Test
    void movetimeUsesHardLimitButStillReturnsMove() {
        Board board = Board.startingPosition();

        long start = System.nanoTime();
        SearchResult result = new Search(16).search(
                board,
                SearchLimits.moveTime(150),
                SearchListener.NONE);
        long millis = Math.max(
                1L,
                (System.nanoTime() - start) / 1_000_000L);

        assertTrue(result.bestMove() != Move.NONE);
        assertTrue(millis < 1_000L,
                "Search should respect hard movetime limit, took "
                        + millis + " ms");
    }

    @Test
    void startposDepthEightStaysWithinNodeBudget() {
        SearchResult result = new Search(16).search(
                Board.startingPosition(),
                SearchLimits.depth(8),
                SearchListener.NONE);

        assertEquals(8, result.depth());
        assertTrue(result.nodes() < 5_617_571L,
                "Stage 3A should search fewer nodes than Stage 2: "
                        + result.nodes());
    }
}
