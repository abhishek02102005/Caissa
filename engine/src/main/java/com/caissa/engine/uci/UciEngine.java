package com.caissa.engine.uci;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Colour;
import com.caissa.engine.board.Move;
import com.caissa.engine.board.MoveGenerator;
import com.caissa.engine.board.MoveList;
import com.caissa.engine.board.Perft;
import com.caissa.engine.board.Piece;
import com.caissa.engine.board.Square;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;

/**
 * UCI protocol front end.
 *
 * Stage 2A implements the protocol shell and the custom query commands.
 * Search is not connected yet, so "go" replies with the first legal move
 * and an explicit info string.
 */
public final class UciEngine {
    public static final String NAME = "Caissa";
    public static final String VERSION = "0.1.0";
    public static final String AUTHOR = "Abhishek";

    private final BufferedReader reader;
    private final PrintStream writer;
    private final MoveGenerator generator = new MoveGenerator();
    private final MoveList moves = new MoveList();

    private Board board = Board.startingPosition();

    public UciEngine(BufferedReader reader, PrintStream writer) {
        this.reader = reader;
        this.writer = writer;
    }

    public void run() {
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!handle(line)) {
                    return;
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Handles one command line. Returns false when the engine must exit.
     */
    public boolean handle(String line) {
        if (line == null) {
            return false;
        }

        String trimmed = line.trim();
        if (trimmed.isEmpty()) {
            return true;
        }

        String[] tokens = trimmed.split("\\s+");

        try {
            switch (tokens[0]) {
                case "uci" -> identify();
                case "isready" -> writer.println("readyok");
                case "ucinewgame" -> board = Board.startingPosition();
                case "position" -> handlePosition(tokens);
                case "go" -> handleGo();
                case "stop" -> { }
                case "ponderhit" -> { }
                case "setoption" -> { }
                case "legalmoves" -> printLegalMoves();
                case "fen" -> writer.println(board.toFen());
                case "d" -> printBoard();
                case "perft" -> handlePerft(tokens);
                case "quit" -> {
                    return false;
                }
                default -> writer.println(
                        "info string unknown command: " + tokens[0]);
            }
        } catch (RuntimeException exception) {
            writer.println("info string error: " + exception.getMessage());
        }

        return true;
    }

    private void identify() {
        writer.println("id name " + NAME + " " + VERSION);
        writer.println("id author " + AUTHOR);
        writer.println(
                "option name Hash type spin default 64 min 1 max 4096");
        writer.println(
                "option name Threads type spin default 1 min 1 max 64");
        writer.println(
                "option name UCI_Chess960 type check default false");
        writer.println("uciok");
    }

    private void handlePosition(String[] tokens) {
        if (tokens.length < 2) {
            writer.println("info string position requires an argument");
            return;
        }

        Board newBoard;
        int index;

        if (tokens[1].equals("startpos")) {
            newBoard = Board.startingPosition();
            index = 2;
        } else if (tokens[1].equals("fen")) {
            StringBuilder fen = new StringBuilder();
            index = 2;

            while (index < tokens.length
                    && !tokens[index].equals("moves")) {
                if (fen.length() > 0) {
                    fen.append(' ');
                }
                fen.append(tokens[index]);
                index++;
            }

            newBoard = Board.fromFen(fen.toString());
        } else {
            writer.println(
                    "info string unknown position type: " + tokens[1]);
            return;
        }

        if (index < tokens.length && tokens[index].equals("moves")) {
            index++;

            for (; index < tokens.length; index++) {
                int move = generator.parseUciMove(newBoard, tokens[index]);

                if (move == Move.NONE) {
                    writer.println(
                            "info string illegal move: " + tokens[index]);
                    return;
                }

                newBoard.makeMove(move);
            }
        }

        board = newBoard;
    }

    private void handleGo() {
        generator.generateLegal(board, moves);

        if (moves.size() == 0) {
            writer.println("bestmove 0000");
            return;
        }

        writer.println("info string search not implemented yet");
        writer.println("info depth 1 score cp 0 nodes " + moves.size()
                + " pv " + Move.toUci(moves.get(0)));
        writer.println("bestmove " + Move.toUci(moves.get(0)));
    }

    private void printLegalMoves() {
        generator.generateLegal(board, moves);

        StringBuilder builder = new StringBuilder();

        for (int index = 0; index < moves.size(); index++) {
            if (index > 0) {
                builder.append(' ');
            }
            builder.append(Move.toUci(moves.get(index)));
        }

        writer.println(builder);
    }

    private void printBoard() {
        for (int rank = 7; rank >= 0; rank--) {
            StringBuilder row = new StringBuilder();
            row.append(rank + 1).append("  ");

            for (int file = 0; file < 8; file++) {
                int piece = board.pieceAt(Square.of(file, rank));
                row.append(piece == Piece.EMPTY
                        ? '.'
                        : Piece.toFenChar(piece));
                row.append(' ');
            }

            writer.println(row.toString().stripTrailing());
        }

        writer.println();
        writer.println("   a b c d e f g h");
        writer.println("Fen: " + board.toFen());
        writer.println("Key: " + Long.toHexString(board.zobristKey()));
        writer.println("Side: " + (board.sideToMove() == Colour.WHITE
                ? "white"
                : "black"));
    }

    private void handlePerft(String[] tokens) {
        if (tokens.length < 2) {
            writer.println("info string perft requires a depth");
            return;
        }

        int depth;

        try {
            depth = Integer.parseInt(tokens[1]);
        } catch (NumberFormatException exception) {
            writer.println("info string invalid depth: " + tokens[1]);
            return;
        }

        long start = System.nanoTime();
        long nodes = new Perft().run(board, depth);
        long millis = Math.max(1L, (System.nanoTime() - start) / 1_000_000L);

        writer.println("Nodes: " + nodes);
        writer.println("Time: " + millis + " ms");
        writer.println("NPS: " + (nodes * 1000L / millis));
    }
}
