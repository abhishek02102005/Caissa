package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SquareTest {
    @Test
    void usesLittleEndianRankFileMapping() {
        assertEquals(0, Square.parse("a1"));
        assertEquals(7, Square.parse("h1"));
        assertEquals(56, Square.parse("a8"));
        assertEquals(63, Square.parse("h8"));
    }

    @Test
    void roundTripsEverySquare() {
        for (int square = 0; square < 64; square++) {
            String notation = Square.format(square);
            assertEquals(square, Square.parse(notation));
        }
    }

    @Test
    void extractsFileAndRank() {
        int e4 = Square.parse("e4");

        assertEquals(4, Square.fileOf(e4));
        assertEquals(3, Square.rankOf(e4));
    }

    @Test
    void rejectsInvalidSquares() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Square.parse("i4"));

        assertThrows(
                IllegalArgumentException.class,
                () -> Square.parse("a9"));

        assertThrows(
                IllegalArgumentException.class,
                () -> Square.parse("A1"));

        assertThrows(
                IllegalArgumentException.class,
                () -> Square.format(64));
    }
}
