package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoveTest {
    @Test
    void encodesAndDecodesQuietMove() {
        int move = Move.encode(
                Square.parse("e2"),
                Square.parse("e4"),
                Move.DOUBLE_PAWN_PUSH);

        assertEquals(Square.parse("e2"), Move.from(move));
        assertEquals(Square.parse("e4"), Move.to(move));
        assertEquals(Move.DOUBLE_PAWN_PUSH, Move.flag(move));
        assertEquals("e2e4", Move.toUci(move));
        assertFalse(Move.isCapture(move));
    }

    @Test
    void encodesPromotionCapture() {
        int move = Move.encode(
                Square.parse("e7"),
                Square.parse("f8"),
                Move.PROMOTION_CAPTURE,
                Piece.QUEEN);

        assertTrue(Move.isPromotion(move));
        assertTrue(Move.isCapture(move));
        assertEquals(Piece.QUEEN, Move.promotionType(move));
        assertEquals("e7f8q", Move.toUci(move));
    }

    @Test
    void identifiesCastling() {
        int move = Move.encode(
                Square.E1,
                Square.G1,
                Move.KING_CASTLE);

        assertTrue(Move.isCastle(move));
        assertEquals("e1g1", Move.toUci(move));
    }

    @Test
    void formatsNullMoveForUci() {
        assertEquals("0000", Move.toUci(Move.NONE));
    }

    @Test
    void rejectsInvalidPromotionPiece() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Move.encode(
                        Square.parse("a7"),
                        Square.parse("a8"),
                        Move.PROMOTION,
                        Piece.KING));
    }

    @Test
    void rejectsPromotionTypeOnNormalMove() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Move.encode(
                        Square.parse("a2"),
                        Square.parse("a3"),
                        Move.QUIET,
                        Piece.QUEEN));
    }
}
