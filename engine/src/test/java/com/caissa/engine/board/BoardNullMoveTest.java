package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BoardNullMoveTest {
    @Test
    void nullMoveFlipsSideAndRestoresExactly() {
        Board board = Board.startingPosition();
        String fen = board.toFen();
        long key = board.zobristKey();

        board.makeNullMove();

        assertEquals(Colour.BLACK, board.sideToMove());
        assertEquals(Zobrist.compute(board), board.zobristKey());

        board.unmakeNullMove();

        assertEquals(fen, board.toFen());
        assertEquals(key, board.zobristKey());
        assertEquals(0, board.undoPly());
    }

    @Test
    void nullMoveClearsEnPassantAndRestoresIt() {
        Board board = Board.fromFen(
                "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");
        String fen = board.toFen();
        long key = board.zobristKey();

        board.makeNullMove();

        assertEquals(Square.NONE, board.enPassantSquare());
        assertEquals(Zobrist.compute(board), board.zobristKey());

        board.unmakeNullMove();

        assertEquals(fen, board.toFen());
        assertEquals(key, board.zobristKey());
    }

    @Test
    void nullMoveInsideRealMovesUnwindsCleanly() {
        Board board = Board.startingPosition();
        MoveGenerator generator = new MoveGenerator();
        String fen = board.toFen();
        long key = board.zobristKey();

        board.makeMove(generator.parseUciMove(board, "e2e4"));
        board.makeNullMove();
        board.makeMove(generator.parseUciMove(board, "d2d4"));

        assertEquals(Zobrist.compute(board), board.zobristKey());

        board.unmakeMove();
        board.unmakeNullMove();
        board.unmakeMove();

        assertEquals(fen, board.toFen());
        assertEquals(key, board.zobristKey());
    }

    @Test
    void mismatchedUnmakeIsRejected() {
        Board board = Board.startingPosition();
        board.makeNullMove();

        assertThrows(IllegalStateException.class, board::unmakeMove);
    }
}
