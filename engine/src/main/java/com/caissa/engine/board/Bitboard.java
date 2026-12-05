package com.caissa.engine.board;

/**
 * Static helpers for 64-bit bitboards.
 * Bit index = square index (a1 = 0, h8 = 63). No allocation.
 */
public final class Bitboard {
    public static final long EMPTY = 0L;
    public static final long ALL = -1L;

    public static final long FILE_A = 0x0101010101010101L;
    public static final long FILE_B = FILE_A << 1;
    public static final long FILE_C = FILE_A << 2;
    public static final long FILE_D = FILE_A << 3;
    public static final long FILE_E = FILE_A << 4;
    public static final long FILE_F = FILE_A << 5;
    public static final long FILE_G = FILE_A << 6;
    public static final long FILE_H = FILE_A << 7;

    public static final long RANK_1 = 0xFFL;
    public static final long RANK_2 = RANK_1 << 8;
    public static final long RANK_3 = RANK_1 << 16;
    public static final long RANK_4 = RANK_1 << 24;
    public static final long RANK_5 = RANK_1 << 32;
    public static final long RANK_6 = RANK_1 << 40;
    public static final long RANK_7 = RANK_1 << 48;
    public static final long RANK_8 = RANK_1 << 56;

    private Bitboard() {
    }

    public static long of(int square) {
        Square.requireValid(square);
        return 1L << square;
    }

    public static boolean contains(long board, int square) {
        return (board & of(square)) != 0L;
    }

    public static long set(long board, int square) {
        return board | of(square);
    }

    public static long clear(long board, int square) {
        return board & ~of(square);
    }

    public static int count(long board) {
        return Long.bitCount(board);
    }

    public static int lsb(long board) {
        if (board == 0L) {
            throw new IllegalArgumentException("No bits set");
        }
        return Long.numberOfTrailingZeros(board);
    }

    public static long popLsb(long board) {
        return board & (board - 1);
    }

    public static String toString(long board) {
        StringBuilder builder = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            for (int file = 0; file < 8; file++) {
                int square = Square.of(file, rank);
                builder.append(contains(board, square) ? '1' : '.');
                builder.append(file == 7 ? '\n' : ' ');
            }
        }
        return builder.toString();
    }
}
