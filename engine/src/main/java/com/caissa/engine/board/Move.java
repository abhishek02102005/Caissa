package com.caissa.engine.board;

/**
 * Compact move representation stored in one int.
 *
 * Bits  0-5:  source square
 * Bits  6-11: destination square
 * Bits 12-14: promotion piece type, or zero
 * Bits 15-17: move flag
 *
 * Captured and moving pieces are obtained from the board. They do not need
 * to be duplicated inside the move.
 */
public final class Move {
    public static final int NONE = 0;

    public static final int QUIET = 0;
    public static final int DOUBLE_PAWN_PUSH = 1;
    public static final int KING_CASTLE = 2;
    public static final int QUEEN_CASTLE = 3;
    public static final int CAPTURE = 4;
    public static final int EN_PASSANT = 5;
    public static final int PROMOTION = 6;
    public static final int PROMOTION_CAPTURE = 7;

    private static final int SQUARE_MASK = 0x3F;
    private static final int PROMOTION_MASK = 0x7;
    private static final int FLAG_MASK = 0x7;

    private Move() {
    }

    public static int encode(int from, int to, int flag) {
        return encode(from, to, flag, 0);
    }

    public static int encode(int from, int to, int flag, int promotionType) {
        Square.requireValid(from);
        Square.requireValid(to);
        requireValidFlag(flag);

        boolean promotionFlag =
                flag == PROMOTION || flag == PROMOTION_CAPTURE;

        if (promotionFlag) {
            if (promotionType != Piece.KNIGHT
                    && promotionType != Piece.BISHOP
                    && promotionType != Piece.ROOK
                    && promotionType != Piece.QUEEN) {
                throw new IllegalArgumentException(
                        "Invalid promotion type: " + promotionType);
            }
        } else if (promotionType != 0) {
            throw new IllegalArgumentException(
                    "Non-promotion move cannot contain a promotion piece");
        }

        return from
                | (to << 6)
                | (promotionType << 12)
                | (flag << 15);
    }

    public static int from(int move) {
        requirePresent(move);
        return move & SQUARE_MASK;
    }

    public static int to(int move) {
        requirePresent(move);
        return (move >>> 6) & SQUARE_MASK;
    }

    public static int promotionType(int move) {
        requirePresent(move);
        return (move >>> 12) & PROMOTION_MASK;
    }

    public static int flag(int move) {
        requirePresent(move);
        return (move >>> 15) & FLAG_MASK;
    }

    public static boolean isCapture(int move) {
        int moveFlag = flag(move);
        return moveFlag == CAPTURE
                || moveFlag == EN_PASSANT
                || moveFlag == PROMOTION_CAPTURE;
    }

    public static boolean isPromotion(int move) {
        int moveFlag = flag(move);
        return moveFlag == PROMOTION
                || moveFlag == PROMOTION_CAPTURE;
    }

    public static boolean isCastle(int move) {
        int moveFlag = flag(move);
        return moveFlag == KING_CASTLE
                || moveFlag == QUEEN_CASTLE;
    }

    public static String toUci(int move) {
        if (move == NONE) {
            return "0000";
        }

        String notation = Square.format(from(move)) + Square.format(to(move));

        if (!isPromotion(move)) {
            return notation;
        }

        char promotionCharacter = switch (promotionType(move)) {
            case Piece.KNIGHT -> 'n';
            case Piece.BISHOP -> 'b';
            case Piece.ROOK -> 'r';
            case Piece.QUEEN -> 'q';
            default -> throw new IllegalStateException(
                    "Invalid encoded promotion");
        };

        return notation + promotionCharacter;
    }

    private static void requirePresent(int move) {
        if (move == NONE) {
            throw new IllegalArgumentException("No move is present");
        }
    }

    private static void requireValidFlag(int flag) {
        if (flag < QUIET || flag > PROMOTION_CAPTURE) {
            throw new IllegalArgumentException("Invalid move flag: " + flag);
        }
    }
}
