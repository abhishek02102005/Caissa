package com.caissa.engine.board;

/**
 * Piece encoding:
 *
 * EMPTY = 0
 * White pieces = 1 through 6
 * Black pieces = 9 through 14
 *
 * Bits 0-2 contain the piece type.
 * Bit 3 contains the colour.
 */
public final class Piece {
    public static final int EMPTY = 0;

    public static final int PAWN = 1;
    public static final int KNIGHT = 2;
    public static final int BISHOP = 3;
    public static final int ROOK = 4;
    public static final int QUEEN = 5;
    public static final int KING = 6;

    public static final int WHITE_PAWN = make(Colour.WHITE, PAWN);
    public static final int WHITE_KNIGHT = make(Colour.WHITE, KNIGHT);
    public static final int WHITE_BISHOP = make(Colour.WHITE, BISHOP);
    public static final int WHITE_ROOK = make(Colour.WHITE, ROOK);
    public static final int WHITE_QUEEN = make(Colour.WHITE, QUEEN);
    public static final int WHITE_KING = make(Colour.WHITE, KING);

    public static final int BLACK_PAWN = make(Colour.BLACK, PAWN);
    public static final int BLACK_KNIGHT = make(Colour.BLACK, KNIGHT);
    public static final int BLACK_BISHOP = make(Colour.BLACK, BISHOP);
    public static final int BLACK_ROOK = make(Colour.BLACK, ROOK);
    public static final int BLACK_QUEEN = make(Colour.BLACK, QUEEN);
    public static final int BLACK_KING = make(Colour.BLACK, KING);

    private Piece() {
    }

    public static int make(int colour, int type) {
        Colour.requireValid(colour);
        requireValidType(type);
        return (colour << 3) | type;
    }

    public static int typeOf(int piece) {
        requireValidPiece(piece);
        return piece & 7;
    }

    public static int colourOf(int piece) {
        if (piece == EMPTY) {
            throw new IllegalArgumentException("Empty square has no colour");
        }

        requireValidPiece(piece);
        return (piece >>> 3) & 1;
    }

    public static boolean isColour(int piece, int colour) {
        Colour.requireValid(colour);
        return piece != EMPTY && colourOf(piece) == colour;
    }

    public static char toFenChar(int piece) {
        requireValidPiece(piece);

        if (piece == EMPTY) {
            throw new IllegalArgumentException("Empty square has no FEN piece character");
        }

        char value = switch (typeOf(piece)) {
            case PAWN -> 'p';
            case KNIGHT -> 'n';
            case BISHOP -> 'b';
            case ROOK -> 'r';
            case QUEEN -> 'q';
            case KING -> 'k';
            default -> throw new IllegalStateException("Unexpected piece type");
        };

        return colourOf(piece) == Colour.WHITE
                ? Character.toUpperCase(value)
                : value;
    }

    public static int fromFenChar(char value) {
        int colour = Character.isUpperCase(value)
                ? Colour.WHITE
                : Colour.BLACK;

        int type = switch (Character.toLowerCase(value)) {
            case 'p' -> PAWN;
            case 'n' -> KNIGHT;
            case 'b' -> BISHOP;
            case 'r' -> ROOK;
            case 'q' -> QUEEN;
            case 'k' -> KING;
            default -> throw new IllegalArgumentException(
                    "Invalid FEN piece character: " + value);
        };

        return make(colour, type);
    }

    public static void requireValidType(int type) {
        if (type < PAWN || type > KING) {
            throw new IllegalArgumentException("Invalid piece type: " + type);
        }
    }

    public static void requireValidPiece(int piece) {
        if (piece == EMPTY) {
            return;
        }

        int type = piece & 7;
        int unusedBits = piece & ~15;

        if (unusedBits != 0 || type < PAWN || type > KING) {
            throw new IllegalArgumentException("Invalid piece: " + piece);
        }
    }
}
