package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardRepetitionTest {
    private final MoveGenerator generator = new MoveGenerator();

    @Test
    void detectsThreefoldRepetition() {
        Board board = Board.startingPosition();

        play(board, "g1f3");
        play(board, "g8f6");
        play(board, "f3g1");
        play(board, "f6g8");
        play(board, "g1f3");
        play(board, "g8f6");
        play(board, "f3g1");
        play(board, "f6g8");

        assertEquals(3, board.repetitionCount());
        assertTrue(board.isThreefoldRepetition());
    }

    @Test
    void unmakeRestoresRepetitionHistory() {
        Board board = Board.startingPosition();
        String fen = board.toFen();
        long key = board.zobristKey();

        play(board, "g1f3");
        play(board, "g8f6");
        play(board, "f3g1");
        play(board, "f6g8");

        assertEquals(2, board.repetitionCount());

        board.unmakeMove();
        board.unmakeMove();
        board.unmakeMove();
        board.unmakeMove();

        assertEquals(fen, board.toFen());
        assertEquals(key, board.zobristKey());
        assertEquals(1, board.repetitionCount());
        assertFalse(board.isThreefoldRepetition());
    }

    @Test
    void nullMoveHistoryUnwinds() {
        Board board = Board.startingPosition();
        String fen = board.toFen();
        long key = board.zobristKey();

        board.makeNullMove();
        board.unmakeNullMove();

        assertEquals(fen, board.toFen());
        assertEquals(key, board.zobristKey());
        assertEquals(1, board.repetitionCount());
    }

    @Test
    void detectsFiftyMoveRule() {
        Board board = Board.fromFen(
                "4k3/8/8/8/8/8/8/4K3 w - - 100 1");

        assertTrue(board.isDrawByFiftyMoveRule());
    }

    private void play(Board board, String moveText) {
        int move = generator.parseUciMove(board, moveText);
        board.makeMove(move);
    }
}
