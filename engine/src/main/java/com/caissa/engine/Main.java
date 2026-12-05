package com.caissa.engine;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Perft;
import com.caissa.engine.uci.UciEngine;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            runUci();
            return;
        }

        try {
            switch (args[0]) {
                case "uci" -> runUci();

                case "perft" -> runPerft(
                        Board.startingPosition(),
                        parseDepth(args, 1),
                        false);

                case "divide" -> runPerft(
                        Board.startingPosition(),
                        parseDepth(args, 1),
                        true);

                case "perft-fen" -> {
                    int depth = parseDepth(args, 1);

                    if (args.length < 3) {
                        throw new IllegalArgumentException(
                                "perft-fen requires a FEN");
                    }

                    StringBuilder fen = new StringBuilder();

                    for (int index = 2; index < args.length; index++) {
                        if (index > 2) {
                            fen.append(' ');
                        }
                        fen.append(args[index]);
                    }

                    runPerft(
                            Board.fromFen(fen.toString()),
                            depth,
                            false);
                }

                default -> throw new IllegalArgumentException(
                        "Unknown command: " + args[0]);
            }
        } catch (IllegalArgumentException exception) {
            System.err.println("Error: " + exception.getMessage());
            System.exit(1);
        }
    }

    private static void runUci() {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));

        PrintStream writer = new PrintStream(
                System.out, true, StandardCharsets.UTF_8);

        new UciEngine(reader, writer).run();
    }

    private static int parseDepth(String[] args, int index) {
        if (args.length <= index) {
            throw new IllegalArgumentException("Missing depth");
        }

        try {
            int depth = Integer.parseInt(args[index]);

            if (depth < 0) {
                throw new NumberFormatException();
            }

            return depth;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Invalid depth: " + args[index]);
        }
    }

    private static void runPerft(
            Board board,
            int depth,
            boolean divide) {

        Perft perft = new Perft();
        long start = System.nanoTime();

        if (divide) {
            perft.divide(board, depth);
            return;
        }

        long nodes = perft.run(board, depth);
        long elapsedMillis = Math.max(
                1L,
                (System.nanoTime() - start) / 1_000_000L);

        System.out.println("Depth: " + depth);
        System.out.println("Nodes: " + nodes);
        System.out.println("Time: " + elapsedMillis + " ms");
        System.out.println("NPS: " + (nodes * 1000L / elapsedMillis));
    }
}
