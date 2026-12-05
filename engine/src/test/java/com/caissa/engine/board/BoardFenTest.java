package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BoardFenTest {
    @Test
    void parsesStartingPosition() {
        Board board = Board.startingPosition();

        assertEquals(Colour.WHITE, board.sideToMove());
        assertEquals(CastlingRights.ALL, board.castlingRights());
        assertEquals(Square.NONE, board.enPassantSquare());
        assertEquals(0, board.halfmoveClock());
        assertEquals(1, board.fullmoveNumber());

        assertEquals(Piece.WHITE_ROOK, board.pieceAt(Square.A1));
        assertEquals(Piece.BLACK_KING, board.pieceAt(Square.E8));
        assertEquals(Piece.EMPTY, board.pieceAt(Square.parse("e4")));
    }

    @Test
    void roundTripsSeveralPositions() {
        String[] fens = {
            Board.START_FEN,
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
            "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq c6 0 2",
            "rnbqkbn1/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBN1 w Qq - 0 1"
        };

        for (String fen : fens) {
            assertEquals(fen, Board.fromFen(fen).toFen());
        }
    }

    @Test
    void computesOccupancy() {
        Board board = Board.startingPosition();

        assertEquals(16, Bitboard.count(board.occupancy(Colour.WHITE)));
        assertEquals(16, Bitboard.count(board.occupancy(Colour.BLACK)));
        assertEquals(32, Bitboard.count(board.occupancy()));
        assertEquals(Square.E1, board.kingSquare(Colour.WHITE));
        assertEquals(Square.E8, board.kingSquare(Colour.BLACK));
    }

    @Test
    void rejectsMalformedFen() {
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen("not a fen"));

        // Missing clock fields
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen(
                        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -"));

        // First rank has only seven files
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen(
                        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBN w KQkq - 0 1"));

        // First rank has nine files
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen(
                        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR1 w KQkq - 0 1"));

        // No kings
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen("8/8/8/8/8/8/8/8 w - - 0 1"));

        // Pawn on the back rank
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen("4k2P/8/8/8/8/8/8/4K3 w - - 0 1"));

        // En passant square on the wrong rank for the side to move
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen(
                        "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e3 0 1"));
    }

    @Test
    void rejectsCastlingRightsWithoutPieces() {
        // White kingside right but no rook on h1
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen(
                        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBN1 w KQkq - 0 1"));

        // Black queenside right but king has left e8
        assertThrows(IllegalArgumentException.class,
                () -> Board.fromFen(
                        "r2qkbnr/8/8/8/8/8/8/R3K2R w KQq - 0 1".replace("r2qkbnr", "r2q1bnr").replace("/8/8/8/8/8/8/", "/4k3/8/8/8/8/8/")));
    }
}
