package com.caissa.engine.board;

public final class Colour {
    public static final int WHITE = 0;
    public static final int BLACK = 1;

    private Colour() {
    }

    public static int opposite(int colour) {
        requireValid(colour);
        return colour ^ 1;
    }

    public static void requireValid(int colour) {
        if (colour != WHITE && colour != BLACK) {
            throw new IllegalArgumentException("Invalid colour: " + colour);
        }
    }
}
