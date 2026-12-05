package com.caissa.engine.board;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Deep perft verification against published reference counts.
 *
 * Excluded from the default test task because it takes far longer than a
 * normal unit test. Run with: ./gradlew perftSuite
 */
@Tag("slow")
class PerftSuiteTest {
    private final Perft perft = new Perft();

    private void verify(String name, String fen, int depth, long expected) {
        Board board = Board.fromFen(fen);

        long start = System.nanoTime();
        long nodes = perft.run(board, depth);
        long millis = Math.max(1L, (System.nanoTime() - start) / 1_000_000L);

        System.out.printf(
                "%-12s depth %d  nodes %,d  %,d ms  %,d nps%n",
                name, depth, nodes, millis, nodes * 1000L / millis);

        assertEquals(expected, nodes, name + " depth " + depth);
        assertEquals(fen, board.toFen(), name + " board mutated");
        assertEquals(0, board.undoPly(), name + " undo stack not empty");
    }

    @Test
    void startingPositionDeep() {
        verify("startpos",
                Board.START_FEN,
                5, 4_865_609L);

        verify("startpos",
                Board.START_FEN,
                6, 119_060_324L);
    }

    @Test
    void kiwipeteDeep() {
        String fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/"
                + "2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";

        verify("kiwipete", fen, 4, 4_085_603L);
        verify("kiwipete", fen, 5, 193_690_690L);
    }

    @Test
    void positionThreeDeep() {
        String fen = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";

        verify("position3", fen, 5, 674_624L);
        verify("position3", fen, 6, 11_030_083L);
    }

    @Test
    void positionFourDeep() {
        String fen = "r3k2r/Pppp1ppp/1b3nbN/nP6/"
                + "BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1";

        verify("position4", fen, 4, 422_333L);
        verify("position4", fen, 5, 15_833_292L);
    }

    @Test
    void positionFiveDeep() {
        String fen = "rnbq1k1r/pp1Pbppp/2p5/8/"
                + "2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8";

        verify("position5", fen, 4, 2_103_487L);
        verify("position5", fen, 5, 89_941_194L);
    }

    @Test
    void positionSixDeep() {
        String fen = "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/"
                + "2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10";

        verify("position6", fen, 4, 3_894_594L);
    }
}
