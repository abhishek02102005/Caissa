package com.caissa.engine.board;

import java.util.Random;

/**
 * Zobrist hashing keys. Deterministic from a fixed seed so that keys are
 * stable across runs, which matters for the transposition table and for
 * reproducible tests.
 */
public final class Zobrist {
    // Index by [piece][square]. Piece values run 1..6 and 9..14, so 15 slots.
    private static final long[][] PIECE_SQUARE = new long[15][64];
    private static final long[] CASTLING = new long[16];
    private static final long[] EN_PASSANT_FILE = new long[8];
    private static final long SIDE_TO_MOVE;

    static {
        Random random = new Random(0x9E3779B97F4A7C15L);

        for (int piece = 0; piece < 15; piece++) {
            for (int square = 0; square < 64; square++) {
                PIECE_SQUARE[piece][square] = random.nextLong();
            }
        }
        for (int i = 0; i < 16; i++) {
            CASTLING[i] = random.nextLong();
        }
        for (int file = 0; file < 8; file++) {
            EN_PASSANT_FILE[file] = random.nextLong();
        }
        SIDE_TO_MOVE = random.nextLong();
    }

    private Zobrist() {
    }

    public static long pieceSquare(int piece, int square) {
        return PIECE_SQUARE[piece][square];
    }

    public static long castling(int rights) {
        return CASTLING[rights];
    }

    public static long enPassantFile(int file) {
        return EN_PASSANT_FILE[file];
    }

    public static long sideToMove() {
        return SIDE_TO_MOVE;
    }

    /**
     * Computes the full Zobrist key of a board from scratch. Incremental
     * updates in make/unmake must match this value.
     */
    public static long compute(Board board) {
        long key = 0L;

        for (int square = 0; square < 64; square++) {
            int piece = board.pieceAt(square);
            if (piece != Piece.EMPTY) {
                key ^= pieceSquare(piece, square);
            }
        }

        key ^= castling(board.castlingRights());

        int ep = board.enPassantSquare();
        if (ep != Square.NONE) {
            key ^= enPassantFile(Square.fileOf(ep));
        }

        if (board.sideToMove() == Colour.BLACK) {
            key ^= sideToMove();
        }

        return key;
    }
}
