package com.caissa.engine.search;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Move;
import com.caissa.engine.board.MoveGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaticExchangeEvaluatorTest {
    private final MoveGenerator generator = new MoveGenerator();
    private final StaticExchangeEvaluator see =
            new StaticExchangeEvaluator();

    @Test
    void valuesWinningQueenCapture() {
        Board board = Board.fromFen(
                "4k3/8/8/8/8/8/4q3/4R1K1 w - - 0 1");

        int move = move(board, "e1e2");

        assertEquals(975, see.evaluate(board, move));
    }

    @Test
    void identifiesPoisonedPawnCapture() {
        Board board = Board.fromFen(
                "4k3/8/2p5/3p4/8/8/8/3Q2K1 w - - 0 1");

        int move = move(board, "d1d5");

        assertTrue(see.evaluate(board, move) < 0);
        assertEquals(-875, see.evaluate(board, move));
    }

    @Test
    void valuesEqualRookExchangeAsEqual() {
        Board board = Board.fromFen(
                "3qk3/8/8/3r4/8/8/8/3R2K1 w - - 0 1");

        int move = move(board, "d1d5");

        assertEquals(0, see.evaluate(board, move));
    }

    @Test
    void handlesEnPassantCapture() {
        Board board = Board.fromFen(
                "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");

        int move = move(board, "e5d6");

        assertEquals(100, see.evaluate(board, move));
    }

    @Test
    void includesPromotionMaterialGain() {
        Board board = Board.fromFen(
                "4k2r/6P1/8/8/8/8/8/K7 w - - 0 1");

        int move = move(board, "g7h8q");

        assertEquals(1_375, see.evaluate(board, move));
    }

    @Test
    void quietMoveHasZeroExchangeScore() {
        Board board = Board.startingPosition();
        int move = move(board, "e2e4");

        assertEquals(0, see.evaluate(board, move));
    }

    private int move(Board board, String notation) {
        int move = generator.parseUciMove(board, notation);

        if (move == Move.NONE) {
            throw new AssertionError(
                    "Test move is illegal: " + notation);
        }

        return move;
    }
}
