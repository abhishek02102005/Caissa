package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BitboardTest {
    @Test
    void setsAndClearsBits() {
        long board = Bitboard.EMPTY;
        int e4 = Square.parse("e4");

        board = Bitboard.set(board, e4);
        assertTrue(Bitboard.contains(board, e4));
        assertEquals(1, Bitboard.count(board));

        board = Bitboard.clear(board, e4);
        assertFalse(Bitboard.contains(board, e4));
        assertEquals(0, Bitboard.count(board));
    }

    @Test
    void findsLeastSignificantBit() {
        long board = Bitboard.EMPTY;
        board = Bitboard.set(board, Square.parse("c2"));
        board = Bitboard.set(board, Square.parse("f6"));

        assertEquals(Square.parse("c2"), Bitboard.lsb(board));

        long rest = Bitboard.popLsb(board);
        assertEquals(Square.parse("f6"), Bitboard.lsb(rest));
    }

    @Test
    void fileAndRankMasksAreCorrect() {
        assertEquals(8, Bitboard.count(Bitboard.FILE_A));
        assertEquals(8, Bitboard.count(Bitboard.RANK_1));
        assertTrue(Bitboard.contains(Bitboard.FILE_A, Square.parse("a5")));
        assertTrue(Bitboard.contains(Bitboard.RANK_8, Square.parse("d8")));
    }

    @Test
    void rejectsEmptyLsb() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Bitboard.lsb(Bitboard.EMPTY));
    }
}
