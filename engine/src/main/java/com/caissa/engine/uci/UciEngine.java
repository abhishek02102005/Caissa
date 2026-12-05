package com.caissa.engine.uci;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Colour;
import com.caissa.engine.board.Move;
import com.caissa.engine.board.MoveGenerator;
import com.caissa.engine.board.MoveList;
import com.caissa.engine.board.Perft;
import com.caissa.engine.board.Piece;
import com.caissa.engine.board.Square;
import com.caissa.engine.eval.Evaluator;
import com.caissa.engine.search.Search;
import com.caissa.engine.search.SearchInfo;
import com.caissa.engine.search.SearchLimits;
import com.caissa.engine.search.SearchResult;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.util.Random;

/**
 * UCI protocol front end with an asynchronous search worker.
 *
 * The reader thread stays responsive during a search so that "stop" and
 * "isready" are always answered promptly.
 */
public final class UciEngine {
    public static final String NAME = "Caissa";
    public static final String VERSION = "0.3.0";
    public static final String AUTHOR = "Abhishek";

    private static final int DEFAULT_HASH_MB = 64;

    private final BufferedReader reader;
    private final PrintStream writer;
    private final MoveGenerator generator = new MoveGenerator();
    private final MoveList moves = new MoveList();
    private final TimeManager timeManager = new TimeManager();
    private final Random strengthRandom = new Random(0xCA155AL);

    private Search search = new Search(DEFAULT_HASH_MB);
    private Board board = Board.startingPosition();
    private String currentPositionCommand = "position startpos";
    private boolean limitStrength;
    private int uciElo = StrengthProfile.MAX_ELO;
    private Thread searchThread;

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
        } finally {
            stopSearch();
        }
    }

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
                case "isready" -> {
                    waitForSearch();
                    writer.println("readyok");
                }
                case "ucinewgame" -> {
                    stopSearch();
                    search.clear();
                    board = Board.startingPosition();
                    currentPositionCommand = "position startpos";
                }
                case "position" -> {
                    stopSearch();
                    currentPositionCommand = trimmed;
                    handlePosition(tokens);
                }
                case "setoption" -> handleSetOption(tokens);
                case "go" -> handleGo(tokens);
                case "stop" -> stopSearch();
                case "ponderhit" -> { }
                case "legalmoves" -> printLegalMoves();
                case "status" -> printStatus();
                case "eval" -> writer.println(
                        "score cp " + new Evaluator().evaluate(board));
                case "fen" -> writer.println(board.toFen());
                case "d" -> printBoard();
                case "perft" -> handlePerft(tokens);
                case "quit" -> {
                    stopSearch();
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

    // -----------------------------------------------------------------------
    // Identification and options
    // -----------------------------------------------------------------------

    private void identify() {
        writer.println("id name " + NAME + " " + VERSION);
        writer.println("id author " + AUTHOR);
        writer.println(
                "option name Hash type spin default "
                        + DEFAULT_HASH_MB + " min 1 max 4096");
        writer.println(
                "option name Threads type spin default 1 min 1 max 64");
        writer.println(
                "option name UCI_LimitStrength type check default false");
        writer.println(
                "option name UCI_Elo type spin default "
                        + StrengthProfile.MAX_ELO
                        + " min " + StrengthProfile.MIN_ELO
                        + " max " + StrengthProfile.MAX_ELO);
        writer.println(
                "option name UCI_Chess960 type check default false");
        writer.println("uciok");
    }

    private void handleSetOption(String[] tokens) {
        String name = null;
        StringBuilder value = new StringBuilder();
        int index = 1;

        while (index < tokens.length) {
            if (tokens[index].equals("name") && index + 1 < tokens.length) {
                name = tokens[index + 1];
                index += 2;
            } else if (tokens[index].equals("value")) {
                index++;
                while (index < tokens.length) {
                    if (value.length() > 0) {
                        value.append(' ');
                    }
                    value.append(tokens[index]);
                    index++;
                }
            } else {
                index++;
            }
        }

        if (name == null) {
            return;
        }

        String optionValue = value.toString().trim();

        if (name.equalsIgnoreCase("Hash")) {
            try {
                search.setHashSize(Integer.parseInt(optionValue));
            } catch (NumberFormatException ignored) {
                writer.println("info string invalid Hash value");
            }
        } else if (name.equalsIgnoreCase("UCI_LimitStrength")) {
            limitStrength = optionValue.equalsIgnoreCase("true")
                    || optionValue.equals("1")
                    || optionValue.equalsIgnoreCase("yes");
        } else if (name.equalsIgnoreCase("UCI_Elo")) {
            try {
                int requested = Integer.parseInt(optionValue);
                uciElo = Math.max(
                        StrengthProfile.MIN_ELO,
                        Math.min(StrengthProfile.MAX_ELO, requested));
            } catch (NumberFormatException ignored) {
                writer.println("info string invalid UCI_Elo value");
            }
        }
    }

    // -----------------------------------------------------------------------
    // Position handling
    // -----------------------------------------------------------------------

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

    /**
     * Rebuilds the current position by replaying the stored position
     * command, so the search board carries the full repetition history.
     */
    private Board buildSearchBoard() {
        String[] tokens = currentPositionCommand.trim().split("\\s+");

        if (tokens.length == 0 || !tokens[0].equals("position")) {
            return Board.fromFen(board.toFen());
        }

        Board replayBoard;
        int index;

        if (tokens.length >= 2 && tokens[1].equals("startpos")) {
            replayBoard = Board.startingPosition();
            index = 2;
        } else if (tokens.length >= 2 && tokens[1].equals("fen")) {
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

            replayBoard = Board.fromFen(fen.toString());
        } else {
            return Board.fromFen(board.toFen());
        }

        if (index < tokens.length && tokens[index].equals("moves")) {
            index++;

            for (; index < tokens.length; index++) {
                int move = generator.parseUciMove(replayBoard, tokens[index]);

                if (move == Move.NONE) {
                    return Board.fromFen(board.toFen());
                }

                replayBoard.makeMove(move);
            }
        }

        return replayBoard;
    }

    private void printStatus() {
        generator.generateLegal(board, moves);

        String result;

        if (board.isDrawByFiftyMoveRule()) {
            result = "draw_50move";
        } else if (board.isThreefoldRepetition()) {
            result = "draw_repetition";
        } else if (moves.size() == 0) {
            result = board.inCheck(board.sideToMove())
                    ? "checkmate"
                    : "stalemate";
        } else {
            result = "ongoing";
        }

        writer.println(result + " check " + board.inCheck(board.sideToMove()));
    }

    // -----------------------------------------------------------------------
    // Search control
    // -----------------------------------------------------------------------

    private void handleGo(String[] tokens) {
        waitForSearch();

        GoParams params = parseGo(tokens);
        StrengthProfile strength = strengthProfile();
        SearchLimits limits = toLimits(params, strength);

        Board searchBoard = buildSearchBoard();

        searchThread = new Thread(() -> {
            search.setEvaluationNoiseCp(strength.evaluationNoiseCp());

            SearchResult result = search.search(
                    searchBoard,
                    limits,
                    this::printInfo);

            int selectedMove = selectStrengthLimitedMove(
                    searchBoard,
                    result,
                    strength);

            String best = selectedMove == Move.NONE
                    ? "0000"
                    : Move.toUci(selectedMove);

            writer.println("bestmove " + best);
        }, "caissa-search");

        searchThread.setDaemon(true);
        searchThread.start();
    }

    private GoParams parseGo(String[] tokens) {
        GoParams params = new GoParams();
        int index = 1;

        while (index < tokens.length) {
            String token = tokens[index];

            switch (token) {
                case "depth" -> params.depth = nextInt(tokens, ++index);
                case "movetime" ->
                        params.moveTimeMillis = nextLong(tokens, ++index);
                case "nodes" -> params.nodes = nextLong(tokens, ++index);
                case "wtime" ->
                        params.whiteTimeMillis = nextLong(tokens, ++index);
                case "btime" ->
                        params.blackTimeMillis = nextLong(tokens, ++index);
                case "winc" ->
                        params.whiteIncrementMillis =
                                nextLong(tokens, ++index);
                case "binc" ->
                        params.blackIncrementMillis =
                                nextLong(tokens, ++index);
                case "movestogo" ->
                        params.movesToGo = nextInt(tokens, ++index);
                case "infinite" -> params.infinite = true;
                default -> { }
            }

            index++;
        }

        return params;
    }

    private SearchLimits toLimits(GoParams params, StrengthProfile strength) {
        long nodes = strength.applyNodeLimit(params.nodes);

        if (params.infinite) {
            return new SearchLimits(strength.applyDepthLimit(0), 0L, 0L, nodes);
        }

        TimeBudget budget = timeManager.computeBudget(
                params,
                board.sideToMove());

        int depth = params.depth;

        if (depth == 0
                && budget.hardMillis() == 0L
                && nodes == 0L) {
            depth = 6;
        }

        depth = strength.applyDepthLimit(depth);

        return new SearchLimits(
                depth,
                budget.softMillis(),
                budget.hardMillis(),
                nodes);
    }

    private StrengthProfile strengthProfile() {
        return limitStrength
                ? StrengthProfile.forElo(uciElo)
                : StrengthProfile.unlimited();
    }

    /**
     * At limited strength, occasionally plays a plausible non-best move.
     * Candidates are legal moves whose one-ply static score is within the
     * profile's window of the best move's score.
     */
    private int selectStrengthLimitedMove(
            Board searchBoard,
            SearchResult result,
            StrengthProfile strength) {

        int bestMove = result.bestMove();

        if (!strength.limited()
                || bestMove == Move.NONE
                || strength.alternativeMoveChancePercent() <= 0
                || strengthRandom.nextInt(100)
                        >= strength.alternativeMoveChancePercent()) {
            return bestMove;
        }

        MoveGenerator localGenerator = new MoveGenerator();
        MoveList legalMoves = new MoveList();
        Evaluator localEvaluator = new Evaluator();

        localGenerator.generateLegal(searchBoard, legalMoves);

        if (legalMoves.size() <= 1) {
            return bestMove;
        }

        int[] scores = new int[MoveList.MAX_MOVES];
        int referenceScore = Integer.MIN_VALUE;

        for (int index = 0; index < legalMoves.size(); index++) {
            int move = legalMoves.get(index);

            searchBoard.makeMove(move);
            scores[index] = -localEvaluator.evaluate(searchBoard);
            searchBoard.unmakeMove();

            if (move == bestMove) {
                referenceScore = scores[index];
            }
        }

        if (referenceScore == Integer.MIN_VALUE) {
            referenceScore = result.score();
        }

        int floor = referenceScore - strength.alternativeMoveWindowCp();
        int[] candidates = new int[MoveList.MAX_MOVES];
        int candidateCount = 0;

        for (int index = 0; index < legalMoves.size(); index++) {
            int move = legalMoves.get(index);

            if (move != bestMove && scores[index] >= floor) {
                candidates[candidateCount++] = move;
            }
        }

        if (candidateCount == 0) {
            return bestMove;
        }

        return candidates[strengthRandom.nextInt(candidateCount)];
    }

    private int nextInt(String[] tokens, int index) {
        if (index >= tokens.length) {
            return 0;
        }

        try {
            return Integer.parseInt(tokens[index]);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private long nextLong(String[] tokens, int index) {
        if (index >= tokens.length) {
            return 0L;
        }

        try {
            return Long.parseLong(tokens[index]);
        } catch (NumberFormatException exception) {
            return 0L;
        }
    }

    private void printInfo(SearchInfo info) {
        StringBuilder builder = new StringBuilder();
        builder.append("info");
        builder.append(" depth ").append(info.depth());
        builder.append(" seldepth ").append(info.selectiveDepth());
        builder.append(" score ").append(formatScore(info.score()));
        builder.append(" nodes ").append(info.nodes());

        long nps = info.nodes() * 1000L / Math.max(1L, info.timeMillis());

        builder.append(" nps ").append(nps);
        builder.append(" time ").append(info.timeMillis());
        builder.append(" hashfull ").append(info.hashFull());

        int[] pv = info.principalVariation();

        if (pv.length > 0) {
            builder.append(" pv");
            for (int move : pv) {
                builder.append(' ').append(Move.toUci(move));
            }
        }

        writer.println(builder);
    }

    private String formatScore(int score) {
        int mateThreshold = Evaluator.MATE_SCORE - 1000;

        if (score >= mateThreshold) {
            int plies = Evaluator.MATE_SCORE - score;
            return "mate " + (plies + 1) / 2;
        }

        if (score <= -mateThreshold) {
            int plies = Evaluator.MATE_SCORE + score;
            return "mate " + -((plies + 1) / 2);
        }

        return "cp " + score;
    }

    private void stopSearch() {
        search.stop();
        waitForSearch();
    }

    private void waitForSearch() {
        Thread thread = searchThread;

        if (thread != null && thread.isAlive()) {
            try {
                thread.join();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }

        searchThread = null;
    }

    // -----------------------------------------------------------------------
    // Query commands
    // -----------------------------------------------------------------------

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
