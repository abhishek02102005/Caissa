package com.caissa.engine.board;

/**
 * Castling rights stored in four bits.
 */
public final class CastlingRights {
    public static final int NONE = 0;
    public static final int WHITE_KING_SIDE = 1;
    public static final int WHITE_QUEEN_SIDE = 2;
    public static final int BLACK_KING_SIDE = 4;
    public static final int BLACK_QUEEN_SIDE = 8;

    public static final int ALL =
            WHITE_KING_SIDE | WHITE_QUEEN_SIDE
            | BLACK_KING_SIDE | BLACK_QUEEN_SIDE;

    private CastlingRights() {
    }

    public static boolean has(int rights, int flag) {
        return (rights & flag) != 0;
    }

    public static int add(int rights, int flag) {
        return rights | flag;
    }

    public static int remove(int rights, int flag) {
        return rights & ~flag;
    }

    public static String toFen(int rights) {
        if (rights == NONE) {
            return "-";
        }

        StringBuilder builder = new StringBuilder();
        if (has(rights, WHITE_KING_SIDE)) builder.append('K');
        if (has(rights, WHITE_QUEEN_SIDE)) builder.append('Q');
        if (has(rights, BLACK_KING_SIDE)) builder.append('k');
        if (has(rights, BLACK_QUEEN_SIDE)) builder.append('q');
        return builder.toString();
    }

    public static int fromFen(String field) {
        if (field.equals("-")) {
            return NONE;
        }

        int rights = NONE;
        for (int i = 0; i < field.length(); i++) {
            rights = switch (field.charAt(i)) {
                case 'K' -> add(rights, WHITE_KING_SIDE);
                case 'Q' -> add(rights, WHITE_QUEEN_SIDE);
                case 'k' -> add(rights, BLACK_KING_SIDE);
                case 'q' -> add(rights, BLACK_QUEEN_SIDE);
                default -> throw new IllegalArgumentException(
                        "Invalid castling field: " + field);
            };
        }
        return rights;
    }
}
