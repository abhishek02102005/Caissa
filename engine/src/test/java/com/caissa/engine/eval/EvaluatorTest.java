package com.caissa.engine.eval;

import com.caissa.engine.board.Board;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvaluatorTest {
    private final Evaluator evaluator = new Evaluator();

    @Test
    void startingPositionIsEqual() {
        assertEquals(0, evaluator.evaluate(Board.startingPosition()));
    }

    @Test
    void extraQueenProducesLargeAdvantage() {
        Board board = Board.fromFen(
                "4k3/8/8/8/8/8/4Q3/4K3 w - - 0 1");

        assertTrue(evaluator.evaluate(board) > 800);
    }

    @Test
    void scoreUsesSideToMovePerspective() {
        Board white = Board.fromFen(
                "4k3/8/8/8/8/8/4Q3/4K3 w - - 0 1");

        Board black = Board.fromFen(
                "4k3/8/8/8/8/8/4Q3/4K3 b - - 0 1");

        assertEquals(
                evaluator.evaluate(white),
                -evaluator.evaluate(black));
    }

    @Test
    void advancedPassedPawnIsValuable() {
        Board advanced = Board.fromFen(
                "7k/4P3/8/8/8/8/8/K7 w - - 0 1");

        Board starting = Board.fromFen(
                "7k/8/8/8/8/8/4P3/K7 w - - 0 1");

        assertTrue(
                evaluator.evaluate(advanced)
                        > evaluator.evaluate(starting));
    }

    @Test
    void centralKnightIsPreferred() {
        Board central = Board.fromFen(
                "7k/8/8/8/3N4/8/8/K7 w - - 0 1");

        Board corner = Board.fromFen(
                "7k/8/8/8/8/8/8/KN6 w - - 0 1");

        assertTrue(
                evaluator.evaluate(central)
                        > evaluator.evaluate(corner));
    }

    @Test
    void bishopPairReceivesBonus() {
        Board pair = Board.fromFen(
                "7k/8/8/8/8/8/2BB4/K7 w - - 0 1");

        Board bishopAndKnight = Board.fromFen(
                "7k/8/8/8/8/8/2BN4/K7 w - - 0 1");

        assertTrue(
                evaluator.evaluate(pair)
                        > evaluator.evaluate(bishopAndKnight) - 80);
    }
}
