package com.caissa.engine.search;

import com.caissa.engine.board.Colour;
import com.caissa.engine.board.Move;

/**
 * Killer and history move-ordering heuristics.
 *
 * Killers are quiet moves that produced a beta cutoff at a given ply. History
 * scores reward quiet moves by colour and from-to square, scaled by depth.
 */
public final class SearchHeuristics {
    private static final int MAX_PLY = 128;
    private static final int KILLERS_PER_PLY = 2;
    private static final int HISTORY_MAX = 1 << 24;

    private final int[][] killers = new int[MAX_PLY][KILLERS_PER_PLY];
    private final int[][][] history = new int[2][64][64];

    public void clear() {
        for (int ply = 0; ply < MAX_PLY; ply++) {
            killers[ply][0] = Move.NONE;
            killers[ply][1] = Move.NONE;
        }

        for (int colour = 0; colour < 2; colour++) {
            for (int from = 0; from < 64; from++) {
                for (int to = 0; to < 64; to++) {
                    history[colour][from][to] = 0;
                }
            }
        }
    }

    public boolean isKiller(int ply, int move) {
        return killers[ply][0] == move || killers[ply][1] == move;
    }

    public void addKiller(int ply, int move) {
        if (killers[ply][0] != move) {
            killers[ply][1] = killers[ply][0];
            killers[ply][0] = move;
        }
    }

    public int historyScore(int colour, int move) {
        return history[colour][Move.from(move)][Move.to(move)];
    }

    public void addHistory(int colour, int move, int depth) {
        int from = Move.from(move);
        int to = Move.to(move);
        int value = history[colour][from][to] + depth * depth;

        if (value > HISTORY_MAX) {
            decayAll();
            value = history[colour][from][to] + depth * depth;
        }

        history[colour][from][to] = value;
    }

    private void decayAll() {
        for (int colour = 0; colour < 2; colour++) {
            for (int from = 0; from < 64; from++) {
                for (int to = 0; to < 64; to++) {
                    history[colour][from][to] >>= 1;
                }
            }
        }
    }

    public int killer(int ply, int slot) {
        return killers[ply][slot];
    }

    public static int colourIndex(int colour) {
        return colour == Colour.WHITE ? 0 : 1;
    }
}
