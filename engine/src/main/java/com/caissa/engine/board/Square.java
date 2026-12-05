package com.caissa.engine.board;

/**
 * Square indexing:
 *
 * a1 = 0, b1 = 1, ..., h1 = 7
 * a2 = 8, ..., h8 = 63
 */
public final class Square {
    public static final int NONE = -1;

    public static final int A1 = 0;
    public static final int B1 = 1;
    public static final int C1 = 2;
    public static final int D1 = 3;
    public static final int E1 = 4;
    public static final int F1 = 5;
    public static final int G1 = 6;
    public static final int H1 = 7;

    public static final int A8 = 56;
    public static final int B8 = 57;
    public static final int C8 = 58;
    public static final int D8 = 59;
    public static final int E8 = 60;
    public static final int F8 = 61;
    public static final int G8 = 62;
    public static final int H8 = 63;

    private Square() {
    }

    public static int of(int file, int rank) {
        requireValidFile(file);
        requireValidRank(rank);
        return (rank << 3) | file;
    }

    public static int fileOf(int square) {
        requireValid(square);
        return square & 7;
    }

    public static int rankOf(int square) {
        requireValid(square);
        return square >>> 3;
    }

    public static boolean isValid(int square) {
        return square >= 0 && square < 64;
    }

    public static int parse(String notation) {
        if (notation == null || notation.length() != 2) {
            throw new IllegalArgumentException(
                    "Square must contain exactly two characters");
        }

        char fileCharacter = notation.charAt(0);
        char rankCharacter = notation.charAt(1);

        if (fileCharacter < 'a' || fileCharacter > 'h'
                || rankCharacter < '1' || rankCharacter > '8') {
            throw new IllegalArgumentException(
                    "Invalid square notation: " + notation);
        }

        return of(fileCharacter - 'a', rankCharacter - '1');
    }

    public static String format(int square) {
        requireValid(square);

        char file = (char) ('a' + fileOf(square));
        char rank = (char) ('1' + rankOf(square));

        return new String(new char[]{file, rank});
    }

    public static void requireValid(int square) {
        if (!isValid(square)) {
            throw new IllegalArgumentException("Invalid square: " + square);
        }
    }

    private static void requireValidFile(int file) {
        if (file < 0 || file > 7) {
            throw new IllegalArgumentException("Invalid file: " + file);
        }
    }

    private static void requireValidRank(int rank) {
        if (rank < 0 || rank > 7) {
            throw new IllegalArgumentException("Invalid rank: " + rank);
        }
    }
}
