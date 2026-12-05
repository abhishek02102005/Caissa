package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoveGeneratorTest {
    private final MoveGenerator generator = new MoveGenerator();

    @Test
    void startingPositionHasTwentyLegalMoves() {
        Board board = Board.startingPosition();
        MoveList moves = new MoveList();

        generator.generateLegal(board, moves);

        assertEquals(20, moves.size());
        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "e2e4"));
        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "g1f3"));
    }

    @Test
    void cannotMovePinnedPieceOffPinLine() {
        Board board = Board.fromFen(
                "4r1k1/8/8/8/8/8/4R3/4K3 w - - 0 1");

        assertEquals(
                Move.NONE,
                generator.parseUciMove(board, "e2f2"));

        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "e2e8"));
    }

    @Test
    void kingCannotMoveIntoCheck() {
        Board board = Board.fromFen(
                "4k3/8/8/8/8/8/3r4/4K3 w - - 0 1");

        assertEquals(
                Move.NONE,
                generator.parseUciMove(board, "e1e2"));
    }

    @Test
    void generatesFourPromotionChoices() {
        Board board = Board.fromFen(
                "4k3/P7/8/8/8/8/8/4K3 w - - 0 1");

        MoveList moves = new MoveList();
        generator.generateLegal(board, moves);

        int promotions = 0;

        for (int index = 0; index < moves.size(); index++) {
            if (Move.isPromotion(moves.get(index))) {
                promotions++;
            }
        }

        assertEquals(4, promotions);
        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "a7a8q"));
    }

    @Test
    void generatesLegalEnPassant() {
        Board board = Board.fromFen(
                "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");

        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "e5d6"));
    }

    @Test
    void rejectsEnPassantThatExposesKing() {
        Board board = Board.fromFen(
                "4k3/8/8/r4pPK/8/8/8/8 w - f6 0 1");

        assertEquals(
                Move.NONE,
                generator.parseUciMove(board, "g5f6"));
    }

    @Test
    void generatesCastlingWhenSafe() {
        Board board = Board.fromFen(
                "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");

        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "e1g1"));

        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "e1c1"));
    }

    @Test
    void rejectsCastlingThroughCheck() {
        Board board = Board.fromFen(
                "r3k2r/8/8/8/2b5/8/8/R3K2R w KQkq - 0 1");

        assertEquals(
                Move.NONE,
                generator.parseUciMove(board, "e1g1"));

        assertNotEquals(
                Move.NONE,
                generator.parseUciMove(board, "e1c1"));
    }

    @Test
    void generationDoesNotChangeBoard() {
        Board board = Board.fromFen(
                "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/"
                        + "2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");

        String fen = board.toFen();
        long key = board.zobristKey();

        MoveList moves = new MoveList();
        generator.generateLegal(board, moves);

        assertFalse(moves.size() == 0);
        assertEquals(fen, board.toFen());
        assertEquals(key, board.zobristKey());
        assertEquals(0, board.undoPly());
        assertTrue(key == Zobrist.compute(board));
    }
}
