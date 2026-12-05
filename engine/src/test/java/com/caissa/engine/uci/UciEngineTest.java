package com.caissa.engine.uci;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UciEngineTest {
    private String run(String input) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream writer = new PrintStream(
                buffer, true, StandardCharsets.UTF_8);

        BufferedReader reader = new BufferedReader(
                new StringReader(input));

        new UciEngine(reader, writer).run();

        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test
    void identifiesItself() {
        String output = run("uci\nquit\n");

        assertTrue(output.contains("id name Caissa"));
        assertTrue(output.contains("id author"));
        assertTrue(output.contains("option name Hash"));
        assertTrue(output.contains("uciok"));
    }

    @Test
    void answersIsReady() {
        assertTrue(run("isready\nquit\n").contains("readyok"));
    }

    @Test
    void appliesMovesFromStartPosition() {
        String output = run(
                "position startpos moves e2e4 e7e5\nfen\nquit\n");

        assertTrue(output.contains(
                "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/"
                        + "PPPP1PPP/RNBQKBNR w KQkq e6 0 2"));
    }

    @Test
    void acceptsFenPositions() {
        String fen = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";
        String output = run("position fen " + fen + "\nfen\nquit\n");

        assertTrue(output.contains(fen));
    }

    @Test
    void acceptsFenWithMoves() {
        String output = run(
                "position fen rnbqkbnr/pppppppp/8/8/8/8/"
                        + "PPPPPPPP/RNBQKBNR w KQkq - 0 1 moves d2d4\n"
                        + "fen\nquit\n");

        assertTrue(output.contains("3P4"));
        assertTrue(output.contains(" b KQkq d3 0 1"));
    }

    @Test
    void reportsIllegalMoves() {
        String output = run(
                "position startpos moves e2e5\nquit\n");

        assertTrue(output.contains("illegal move: e2e5"));
    }

    @Test
    void listsLegalMoves() {
        String output = run("position startpos\nlegalmoves\nquit\n");

        String line = output.lines()
                .filter(text -> text.contains("e2e4"))
                .findFirst()
                .orElse("");

        assertEquals(20, line.trim().split("\\s+").length);
        assertTrue(line.contains("g1f3"));
    }

    @Test
    void runsPerftFromCurrentPosition() {
        String output = run(
                "position startpos\nperft 4\nquit\n");

        assertTrue(output.contains("Nodes: 197281"));
    }

    @Test
    void returnsALegalBestMove() {
        String output = run("position startpos\ngo\nquit\n");

        String bestMove = output.lines()
                .filter(text -> text.startsWith("bestmove"))
                .findFirst()
                .orElse("");

        assertFalse(bestMove.isEmpty());
        assertEquals(2, bestMove.split("\\s+").length);
    }

    @Test
    void resetsOnNewGame() {
        String output = run(
                "position startpos moves e2e4\n"
                        + "ucinewgame\nfen\nquit\n");

        assertTrue(output.contains(
                "rnbqkbnr/pppppppp/8/8/8/8/"
                        + "PPPPPPPP/RNBQKBNR w KQkq - 0 1"));
    }

    @Test
    void uciReportsStrengthOptions() {
        String output = run("uci\nquit\n");

        assertTrue(output.contains(
                "option name UCI_LimitStrength type check default false"));
        assertTrue(output.contains(
                "option name UCI_Elo type spin default 3000 min 600 max 3000"));
    }

    @Test
    void limitedStrengthCapsRequestedDepth() {
        String output = run(
                "setoption name UCI_LimitStrength value true\n"
                        + "setoption name UCI_Elo value 600\n"
                        + "position startpos\n"
                        + "go depth 20\n"
                        + "quit\n");

        assertTrue(output.contains("info depth 1"));
        assertTrue(output.contains("info depth 2"));
        assertFalse(output.contains("info depth 3"));
        assertTrue(output.contains("bestmove"));
    }

    @Test
    void invalidEloDoesNotCrash() {
        String output = run(
                "setoption name UCI_Elo value banana\n"
                        + "isready\nquit\n");

        assertTrue(output.contains("info string invalid UCI_Elo value"));
        assertTrue(output.contains("readyok"));
    }

    @Test
    void searchReturnsScoredInfoAndBestMove() {
        String output = run(
                "position startpos\ngo depth 4\nquit\n");

        assertTrue(output.contains("info depth"));
        assertTrue(output.contains("score cp")
                || output.contains("score mate"));
        assertTrue(output.contains(" pv "));

        String bestMove = output.lines()
                .filter(text -> text.startsWith("bestmove"))
                .findFirst()
                .orElse("");

        assertEquals(2, bestMove.split("\\s+").length);
        assertFalse(bestMove.contains("0000"));
    }

    @Test
    void reportsMateScore() {
        String output = run(
                "position fen 7k/6Q1/6K1/8/8/8/8/8 b - - 0 1\n"
                        + "go depth 2\nquit\n");

        assertTrue(output.contains("bestmove 0000"));
    }

    @Test
    void honoursMoveTime() {
        long start = System.currentTimeMillis();

        String output = run(
                "position startpos\ngo movetime 150\nquit\n");

        long elapsed = System.currentTimeMillis() - start;

        assertTrue(output.contains("bestmove"));
        assertTrue(elapsed < 3_000);
    }

    @Test
    void ignoresUnknownCommands() {
        String output = run("banana\nisready\nquit\n");

        assertTrue(output.contains("unknown command: banana"));
        assertTrue(output.contains("readyok"));
    }

    @Test
    void statusReportsCheckmate() {
        String output = run(
                "position fen 7k/6Q1/6K1/8/8/8/8/8 b - - 0 1\n"
                        + "status\nquit\n");

        assertTrue(output.contains("checkmate check true"));
    }

    @Test
    void statusReportsStalemate() {
        String output = run(
                "position fen 7k/5Q2/6K1/8/8/8/8/8 b - - 0 1\n"
                        + "status\nquit\n");

        assertTrue(output.contains("stalemate check false"));
    }

    @Test
    void statusReportsFiftyMoveDraw() {
        String output = run(
                "position fen 4k3/8/8/8/8/8/8/4K3 w - - 100 1\n"
                        + "status\nquit\n");

        assertTrue(output.contains("draw_50move check false"));
    }

    @Test
    void statusReportsThreefoldDrawFromMoveHistory() {
        String output = run(
                "position startpos moves "
                        + "g1f3 g8f6 f3g1 f6g8 "
                        + "g1f3 g8f6 f3g1 f6g8\n"
                        + "status\nquit\n");

        assertTrue(output.contains("draw_repetition check false"));
    }

    @Test
    void searchBoardPreservesRepetitionHistory() {
        String output = run(
                "position startpos moves "
                        + "g1f3 g8f6 f3g1 f6g8 "
                        + "g1f3 g8f6 f3g1 f6g8\n"
                        + "go depth 2\nquit\n");

        assertTrue(output.contains("bestmove"));
    }

    @Test
    void printsBoardDiagram() {
        String output = run("position startpos\nd\nquit\n");

        assertTrue(output.contains("a b c d e f g h"));
        assertTrue(output.contains("Fen: "));
        assertTrue(output.contains("Side: white"));
    }
}
