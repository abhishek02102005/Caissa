package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerftTest {
    private final Perft perft = new Perft();

    @Test
    void startingPosition() {
        Board board = Board.startingPosition();

        assertEquals(1L, perft.run(board, 0));
        assertEquals(20L, perft.run(board, 1));
        assertEquals(400L, perft.run(board, 2));
        assertEquals(8_902L, perft.run(board, 3));
        assertEquals(197_281L, perft.run(board, 4));
    }

    @Test
    void kiwipete() {
        Board board = Board.fromFen(
                "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/"
                        + "2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");

        assertEquals(48L, perft.run(board, 1));
        assertEquals(2_039L, perft.run(board, 2));
        assertEquals(97_862L, perft.run(board, 3));
    }

    @Test
    void positionThree() {
        Board board = Board.fromFen(
                "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1");

        assertEquals(14L, perft.run(board, 1));
        assertEquals(191L, perft.run(board, 2));
        assertEquals(2_812L, perft.run(board, 3));
        assertEquals(43_238L, perft.run(board, 4));
    }

    @Test
    void positionFour() {
        Board board = Board.fromFen(
                "r3k2r/Pppp1ppp/1b3nbN/nP6/"
                        + "BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1");

        assertEquals(6L, perft.run(board, 1));
        assertEquals(264L, perft.run(board, 2));
        assertEquals(9_467L, perft.run(board, 3));
    }

    @Test
    void positionFive() {
        Board board = Board.fromFen(
                "rnbq1k1r/pp1Pbppp/2p5/8/"
                        + "2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8");

        assertEquals(44L, perft.run(board, 1));
        assertEquals(1_486L, perft.run(board, 2));
        assertEquals(62_379L, perft.run(board, 3));
    }

    @Test
    void positionSix() {
        Board board = Board.fromFen(
                "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/"
                        + "2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10");

        assertEquals(46L, perft.run(board, 1));
        assertEquals(2_079L, perft.run(board, 2));
        assertEquals(89_890L, perft.run(board, 3));
    }
}
