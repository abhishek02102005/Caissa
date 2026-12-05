package com.caissa.engine.search;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Move;
import com.caissa.engine.board.MoveGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchTest {
    @Test
    void returnsLegalMoveWithoutChangingBoard() {
        Board board = Board.startingPosition();
        String originalFen = board.toFen();
        long originalKey = board.zobristKey();

        Search search = new Search(8);
        SearchResult result = search.search(
                board,
                SearchLimits.depth(3),
                SearchListener.NONE);

        assertNotEquals(Move.NONE, result.bestMove());
        assertNotEquals(
                Move.NONE,
                new MoveGenerator().parseUciMove(
                        board,
                        Move.toUci(result.bestMove())));

        assertEquals(originalFen, board.toFen());
        assertEquals(originalKey, board.zobristKey());
        assertEquals(0, board.undoPly());
        assertTrue(result.nodes() > 0);
        assertEquals(3, result.depth());
    }

    @Test
    void capturesHangingQueen() {
        Board board = Board.fromFen(
                "4k3/8/8/8/8/8/4q3/4R1K1 w - - 0 1");

        Search search = new Search(8);
        SearchResult result = search.search(
                board,
                SearchLimits.depth(3),
                SearchListener.NONE);

        assertEquals("e1e2", Move.toUci(result.bestMove()));
    }

    @Test
    void reportsCheckmateWithoutMove() {
        Board board = Board.fromFen(
                "7k/6Q1/6K1/8/8/8/8/8 b - - 0 1");

        Search search = new Search(8);
        SearchResult result = search.search(
                board,
                SearchLimits.depth(3),
                SearchListener.NONE);

        assertEquals(Move.NONE, result.bestMove());
        assertTrue(result.score() <= -29_000);
    }

    @Test
    void honoursNodeLimit() {
        Board board = Board.startingPosition();

        Search search = new Search(8);
        SearchResult result = search.search(
                board,
                new SearchLimits(20, 0L, 0L, 2_000L),
                SearchListener.NONE);

        assertTrue(result.nodes() <= 2_200L);
        assertTrue(result.stopped());
        assertNotEquals(Move.NONE, result.bestMove());
    }

    @Test
    void emitsIterativeDeepeningInformation() {
        Board board = Board.startingPosition();
        int[] updates = {0};

        Search search = new Search(8);
        SearchResult result = search.search(
                board,
                SearchLimits.depth(2),
                info -> updates[0]++);

        assertEquals(2, updates[0]);
        assertEquals(2, result.depth());
        assertTrue(result.principalVariation().length > 0);
    }
}
