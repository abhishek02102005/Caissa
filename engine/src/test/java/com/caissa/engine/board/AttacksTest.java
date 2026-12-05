package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttacksTest {
    @Test
    void knightInCentreHasEightTargets() {
        long attacks = Attacks.knight(Square.parse("d4"));
        assertEquals(8, Bitboard.count(attacks));
        assertTrue(Bitboard.contains(attacks, Square.parse("e6")));
        assertTrue(Bitboard.contains(attacks, Square.parse("c2")));
    }

    @Test
    void knightInCornerHasTwoTargets() {
        long attacks = Attacks.knight(Square.A1);
        assertEquals(2, Bitboard.count(attacks));
        assertTrue(Bitboard.contains(attacks, Square.parse("b3")));
        assertTrue(Bitboard.contains(attacks, Square.parse("c2")));
    }

    @Test
    void kingInCentreHasEightTargets() {
        assertEquals(8, Bitboard.count(Attacks.king(Square.parse("e4"))));
        assertEquals(3, Bitboard.count(Attacks.king(Square.A1)));
    }

    @Test
    void whitePawnAttacksDiagonallyForward() {
        long attacks = Attacks.pawn(Colour.WHITE, Square.parse("e4"));
        assertEquals(2, Bitboard.count(attacks));
        assertTrue(Bitboard.contains(attacks, Square.parse("d5")));
        assertTrue(Bitboard.contains(attacks, Square.parse("f5")));
    }

    @Test
    void blackPawnAttacksDiagonallyDownward() {
        long attacks = Attacks.pawn(Colour.BLACK, Square.parse("e5"));
        assertTrue(Bitboard.contains(attacks, Square.parse("d4")));
        assertTrue(Bitboard.contains(attacks, Square.parse("f4")));
    }

    @Test
    void edgePawnAttacksOnlyInward() {
        assertEquals(1, Bitboard.count(Attacks.pawn(Colour.WHITE, Square.parse("a2"))));
        assertEquals(1, Bitboard.count(Attacks.pawn(Colour.WHITE, Square.parse("h2"))));
    }

    @Test
    void rookOnEmptyBoardReachesEdges() {
        long attacks = Attacks.rook(Square.parse("d4"), Bitboard.EMPTY);
        assertEquals(14, Bitboard.count(attacks));
        assertTrue(Bitboard.contains(attacks, Square.parse("d1")));
        assertTrue(Bitboard.contains(attacks, Square.parse("a4")));
    }

    @Test
    void rookStopsAtBlocker() {
        long occ = Bitboard.of(Square.parse("d6"));
        long attacks = Attacks.rook(Square.parse("d4"), occ);
        assertTrue(Bitboard.contains(attacks, Square.parse("d6")));
        assertFalse(Bitboard.contains(attacks, Square.parse("d7")));
    }

    @Test
    void bishopOnEmptyBoardFromCorner() {
        long attacks = Attacks.bishop(Square.A1, Bitboard.EMPTY);
        assertEquals(7, Bitboard.count(attacks));
        assertTrue(Bitboard.contains(attacks, Square.H8));
    }

    @Test
    void queenCombinesRookAndBishop() {
        long attacks = Attacks.queen(Square.parse("d4"), Bitboard.EMPTY);
        assertEquals(27, Bitboard.count(attacks));
    }
}
