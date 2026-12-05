package com.caissa.engine;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Perft;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Caissa Engine");
            System.out.println("Commands:");
            System.out.println("  perft <depth>");
            System.out.println("  divide <depth>");
            System.out.println("  perft-fen <depth> <fen>");
            return;
        }

        try {
            switch (args[0]) {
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
        long elapsedNanos = System.nanoTime() - start;
        long elapsedMillis = Math.max(1L, elapsedNanos / 1_000_000L);
        long nodesPerSecond = nodes * 1_000L / elapsedMillis;

        System.out.println("Depth: " + depth);
        System.out.println("Nodes: " + nodes);
        System.out.println("Time: " + elapsedMillis + " ms");
        System.out.println("NPS: " + nodesPerSecond);
    }
}
