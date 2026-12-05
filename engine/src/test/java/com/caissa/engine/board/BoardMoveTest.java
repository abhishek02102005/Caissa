package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardMoveTest {
    @Test
    void makesAndUnmakesDoublePawnPush() {
        Board board = Board.startingPosition();
        String originalFen = board.toFen();
        long originalKey = board.zobristKey();

        int move = Move.encode(
                Square.parse("e2"),
                Square.parse("e4"),
                Move.DOUBLE_PAWN_PUSH);

        board.makeMove(move);

        assertEquals(Piece.WHITE_PAWN,
                board.pieceAt(Square.parse("e4")));
        assertEquals(Piece.EMPTY,
                board.pieceAt(Square.parse("e2")));
        assertEquals(Square.parse("e3"),
                board.enPassantSquare());
        assertEquals(Colour.BLACK, board.sideToMove());
        assertEquals(Zobrist.compute(board), board.zobristKey());
        assertNotEquals(originalKey, board.zobristKey());

        board.unmakeMove();

        assertEquals(originalFen, board.toFen());
        assertEquals(originalKey, board.zobristKey());
        assertEquals(0, board.undoPly());
    }

    @Test
    void makesAndUnmakesCapture() {
        Board board = Board.fromFen(
                "4k3/8/8/3p4/4P3/8/8/4K3 w - - 7 20");

        String originalFen = board.toFen();
        long originalKey = board.zobristKey();

        int move = Move.encode(
                Square.parse("e4"),
                Square.parse("d5"),
                Move.CAPTURE);

        board.makeMove(move);

        assertEquals(Piece.WHITE_PAWN,
                board.pieceAt(Square.parse("d5")));
        assertEquals(0, board.halfmoveClock());
        assertEquals(Zobrist.compute(board), board.zobristKey());

        board.unmakeMove();

        assertEquals(originalFen, board.toFen());
        assertEquals(originalKey, board.zobristKey());
    }

    @Test
    void makesAndUnmakesEnPassant() {
        Board board = Board.fromFen(
                "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");

        String originalFen = board.toFen();
        long originalKey = board.zobristKey();

        int move = Move.encode(
                Square.parse("e5"),
                Square.parse("d6"),
                Move.EN_PASSANT);

        board.makeMove(move);

        assertEquals(Piece.WHITE_PAWN,
                board.pieceAt(Square.parse("d6")));
        assertEquals(Piece.EMPTY,
                board.pieceAt(Square.parse("d5")));
        assertEquals(Zobrist.compute(board), board.zobristKey());

        board.unmakeMove();

        assertEquals(originalFen, board.toFen());
        assertEquals(originalKey, board.zobristKey());
    }

    @Test
    void makesAndUnmakesPromotionCapture() {
        Board board = Board.fromFen(
                "4k2r/6P1/8/8/8/8/8/4K3 w - - 0 1");

        String originalFen = board.toFen();
        long originalKey = board.zobristKey();

        int move = Move.encode(
                Square.parse("g7"),
                Square.parse("h8"),
                Move.PROMOTION_CAPTURE,
                Piece.QUEEN);

        board.makeMove(move);

        assertEquals(Piece.WHITE_QUEEN,
                board.pieceAt(Square.H8));
        assertEquals(Zobrist.compute(board), board.zobristKey());

        board.unmakeMove();

        assertEquals(originalFen, board.toFen());
        assertEquals(originalKey, board.zobristKey());
    }

    @Test
    void makesAndUnmakesCastling() {
        Board board = Board.fromFen(
                "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");

        String originalFen = board.toFen();
        long originalKey = board.zobristKey();

        int move = Move.encode(
                Square.E1,
                Square.G1,
                Move.KING_CASTLE);

        board.makeMove(move);

        assertEquals(Piece.WHITE_KING,
                board.pieceAt(Square.G1));
        assertEquals(Piece.WHITE_ROOK,
                board.pieceAt(Square.F1));
        assertEquals(Piece.EMPTY,
                board.pieceAt(Square.H1));
        assertEquals(0,
                board.castlingRights()
                        & (CastlingRights.WHITE_KING_SIDE
                        | CastlingRights.WHITE_QUEEN_SIDE));
        assertEquals(Zobrist.compute(board), board.zobristKey());

        board.unmakeMove();

        assertEquals(originalFen, board.toFen());
        assertEquals(originalKey, board.zobristKey());
    }

    @Test
    void detectsChecks() {
        Board board = Board.fromFen(
                "4k3/8/8/8/8/8/4r3/4K3 w - - 0 1");

        assertTrue(board.inCheck(Colour.WHITE));
    }
}
