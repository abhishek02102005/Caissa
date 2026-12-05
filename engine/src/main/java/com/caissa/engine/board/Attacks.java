package com.caissa.engine.board;

/**
 * Precomputed attack tables and sliding attacks.
 *
 * Knight and king attacks are table lookups. Pawn attacks are table lookups
 * per colour. Rook, bishop and queen attacks are computed by ray walking that
 * stops at the first blocker. All tables are built once in a static block.
 */
public final class Attacks {
    private static final long[] KNIGHT = new long[64];
    private static final long[] KING = new long[64];
    private static final long[][] PAWN = new long[2][64];

    private static final int[][] KNIGHT_DELTAS = {
            {1, 2}, {2, 1}, {2, -1}, {1, -2},
            {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}
    };

    private static final int[][] KING_DELTAS = {
            {1, 0}, {1, 1}, {0, 1}, {-1, 1},
            {-1, 0}, {-1, -1}, {0, -1}, {1, -1}
    };

    private static final int[][] ROOK_DIRS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}
    };

    private static final int[][] BISHOP_DIRS = {
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    static {
        for (int square = 0; square < 64; square++) {
            int file = Square.fileOf(square);
            int rank = Square.rankOf(square);

            KNIGHT[square] = buildSteps(file, rank, KNIGHT_DELTAS);
            KING[square] = buildSteps(file, rank, KING_DELTAS);

            PAWN[Colour.WHITE][square] = buildPawn(file, rank, 1);
            PAWN[Colour.BLACK][square] = buildPawn(file, rank, -1);
        }
    }

    private Attacks() {
    }

    private static long buildSteps(int file, int rank, int[][] deltas) {
        long board = 0L;
        for (int[] delta : deltas) {
            int targetFile = file + delta[0];
            int targetRank = rank + delta[1];
            if (inBounds(targetFile, targetRank)) {
                board |= Bitboard.of(Square.of(targetFile, targetRank));
            }
        }
        return board;
    }

    private static long buildPawn(int file, int rank, int forward) {
        long board = 0L;
        int targetRank = rank + forward;
        if (targetRank >= 0 && targetRank <= 7) {
            if (file - 1 >= 0) {
                board |= Bitboard.of(Square.of(file - 1, targetRank));
            }
            if (file + 1 <= 7) {
                board |= Bitboard.of(Square.of(file + 1, targetRank));
            }
        }
        return board;
    }

    private static boolean inBounds(int file, int rank) {
        return file >= 0 && file <= 7 && rank >= 0 && rank <= 7;
    }

    public static long knight(int square) {
        Square.requireValid(square);
        return KNIGHT[square];
    }

    public static long king(int square) {
        Square.requireValid(square);
        return KING[square];
    }

    public static long pawn(int colour, int square) {
        Colour.requireValid(colour);
        Square.requireValid(square);
        return PAWN[colour][square];
    }

    public static long rook(int square, long occupancy) {
        return slide(square, occupancy, ROOK_DIRS);
    }

    public static long bishop(int square, long occupancy) {
        return slide(square, occupancy, BISHOP_DIRS);
    }

    public static long queen(int square, long occupancy) {
        return rook(square, occupancy) | bishop(square, occupancy);
    }

    private static long slide(int square, long occupancy, int[][] dirs) {
        Square.requireValid(square);

        int file = Square.fileOf(square);
        int rank = Square.rankOf(square);
        long board = 0L;

        for (int[] dir : dirs) {
            int f = file + dir[0];
            int r = rank + dir[1];
            while (inBounds(f, r)) {
                int target = Square.of(f, r);
                board |= Bitboard.of(target);
                if (Bitboard.contains(occupancy, target)) {
                    break;
                }
                f += dir[0];
                r += dir[1];
            }
        }
        return board;
    }

    /**
     * Returns the attacks of a specific piece type from a square, given the
     * full occupancy. Pawn attacks require the attacking colour.
     */
    public static long of(int pieceType, int colour, int square, long occupancy) {
        return switch (pieceType) {
            case Piece.PAWN -> pawn(colour, square);
            case Piece.KNIGHT -> knight(square);
            case Piece.BISHOP -> bishop(square, occupancy);
            case Piece.ROOK -> rook(square, occupancy);
            case Piece.QUEEN -> queen(square, occupancy);
            case Piece.KING -> king(square);
            default -> throw new IllegalArgumentException(
                    "Invalid piece type: " + pieceType);
        };
    }
}
