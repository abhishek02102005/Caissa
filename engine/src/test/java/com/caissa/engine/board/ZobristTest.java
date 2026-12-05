package com.caissa.engine.board;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ZobristTest {
    @Test
    void startingPositionKeyIsStable() {
        long first = Zobrist.compute(Board.startingPosition());
        long second = Zobrist.compute(Board.startingPosition());
        assertEquals(first, second);
    }

    @Test
    void differentPositionsDifferInKey() {
        long start = Zobrist.compute(Board.startingPosition());
        long other = Zobrist.compute(Board.fromFen(
                "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"));
        assertNotEquals(start, other);
    }

    @Test
    void sideToMoveChangesKey() {
        long white = Zobrist.compute(Board.fromFen(
                "4k3/8/8/8/8/8/8/4K3 w - - 0 1"));
        long black = Zobrist.compute(Board.fromFen(
                "4k3/8/8/8/8/8/8/4K3 b - - 0 1"));
        assertNotEquals(white, black);
    }
}
