package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PieceTest {
    @Test
    void createsWhiteAndBlackPieces() {
        assertEquals(1, Piece.WHITE_PAWN);
        assertEquals(6, Piece.WHITE_KING);
        assertEquals(9, Piece.BLACK_PAWN);
        assertEquals(14, Piece.BLACK_KING);
    }

    @Test
    void extractsPieceTypeAndColour() {
        assertEquals(Piece.QUEEN, Piece.typeOf(Piece.WHITE_QUEEN));
        assertEquals(Piece.KNIGHT, Piece.typeOf(Piece.BLACK_KNIGHT));

        assertEquals(Colour.WHITE, Piece.colourOf(Piece.WHITE_ROOK));
        assertEquals(Colour.BLACK, Piece.colourOf(Piece.BLACK_BISHOP));
    }

    @Test
    void convertsFenCharacters() {
        assertEquals(Piece.WHITE_KING, Piece.fromFenChar('K'));
        assertEquals(Piece.BLACK_QUEEN, Piece.fromFenChar('q'));
        assertEquals('N', Piece.toFenChar(Piece.WHITE_KNIGHT));
        assertEquals('p', Piece.toFenChar(Piece.BLACK_PAWN));
    }

    @Test
    void checksPieceColour() {
        assertTrue(Piece.isColour(Piece.WHITE_BISHOP, Colour.WHITE));
        assertTrue(Piece.isColour(Piece.BLACK_ROOK, Colour.BLACK));
    }

    @Test
    void rejectsInvalidValues() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Piece.make(2, Piece.PAWN));

        assertThrows(
                IllegalArgumentException.class,
                () -> Piece.make(Colour.WHITE, 7));

        assertThrows(
                IllegalArgumentException.class,
                () -> Piece.fromFenChar('x'));

        assertThrows(
                IllegalArgumentException.class,
                () -> Piece.colourOf(Piece.EMPTY));
    }
}
