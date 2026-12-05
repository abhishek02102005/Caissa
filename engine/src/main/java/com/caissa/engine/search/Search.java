package com.caissa.engine.search;

import com.caissa.engine.board.Board;
import com.caissa.engine.board.Move;
import com.caissa.engine.board.MoveGenerator;
import com.caissa.engine.board.MoveList;
import com.caissa.engine.board.Piece;
import com.caissa.engine.eval.Evaluator;

import java.util.Arrays;

/**
 * Iterative-deepening PVS with aspiration windows, null-move pruning, LMR,
 * futility pruning, late-move pruning, SEE capture ordering and quiescence
 * pruning, killer moves, history heuristic, counter-move heuristic, check
 * extensions and optional evaluation noise for strength limiting.
 */
public final class Search {
    private static final int MAX_PLY = 128;
    private static final int DEFAULT_MAX_DEPTH = 64;
    private static final int MATE_THRESHOLD =
            Evaluator.MATE_SCORE - MAX_PLY;

    private static final int NULL_MOVE_REDUCTION = 3;
    private static final int ASPIRATION_WINDOW = 25;
    private static final int FUTILITY_MARGIN_PER_DEPTH = 120;
    private static final int DELTA_MARGIN = 200;
    private static final int LMP_BASE = 3;

    private static final int[] PIECE_VALUE = {
            0, 100, 325, 335, 500, 975, 20_000
    };

    private final Evaluator evaluator = new Evaluator();
    private final MoveGenerator generator = new MoveGenerator();
    private final StaticExchangeEvaluator see =
            new StaticExchangeEvaluator();
    private final TranspositionTable table;
    private final SearchHeuristics heuristics = new SearchHeuristics();

    private final MoveList[] moveLists = new MoveList[MAX_PLY];
    private final int[][] moveScores =
            new int[MAX_PLY][MoveList.MAX_MOVES];

    private final int[][] principalVariation =
            new int[MAX_PLY][MAX_PLY];

    private final int[] principalVariationLength =
            new int[MAX_PLY];

    private final int[] staticEval = new int[MAX_PLY];

    // Counter-move table: [colour][from][to]
    private final int[][][] counterMove = new int[2][64][64];

    private volatile boolean stopRequested;

    private long nodes;
    private long nodeLimit;
    private long startNanos;
    private long softDeadlineNanos;
    private long hardDeadlineNanos;
    private int previousRootBestMove = Move.NONE;
    private int stableBestMoveIterations;
    private int selectiveDepth;
    private int evaluationNoiseCp;

    public Search(int hashMegabytes) {
        table = new TranspositionTable(hashMegabytes);

        for (int ply = 0; ply < MAX_PLY; ply++) {
            moveLists[ply] = new MoveList();
        }
    }

    public void setHashSize(int megabytes) {
        table.resize(megabytes);
    }

    public void clear() {
        table.clear();
        heuristics.clear();

        for (int c = 0; c < 2; c++) {
            for (int f = 0; f < 64; f++) {
                Arrays.fill(counterMove[c][f], Move.NONE);
            }
        }
    }

    public void setEvaluationNoiseCp(int centipawns) {
        evaluationNoiseCp = Math.max(0, centipawns);
    }

    public void stop() {
        stopRequested = true;
    }

    public SearchResult search(
            Board board,
            SearchLimits limits,
            SearchListener listener) {

        stopRequested = false;
        nodes = 0L;
        selectiveDepth = 0;
        nodeLimit = limits.nodeLimit();
        startNanos = System.nanoTime();

        softDeadlineNanos = limits.softTimeMillis() > 0L
                ? startNanos + limits.softTimeMillis() * 1_000_000L
                : Long.MAX_VALUE;

        hardDeadlineNanos = limits.hardTimeMillis() > 0L
                ? startNanos + limits.hardTimeMillis() * 1_000_000L
                : Long.MAX_VALUE;

        previousRootBestMove = Move.NONE;
        stableBestMoveIterations = 0;

        int maximumDepth = limits.depth() > 0
                ? Math.min(limits.depth(), MAX_PLY - 1)
                : DEFAULT_MAX_DEPTH;

        heuristics.clear();
        table.newSearch();

        int completedDepth = 0;
        int bestMove = Move.NONE;
        int bestScore = 0;
        int[] bestLine = new int[0];

        for (int depth = 1; depth <= maximumDepth; depth++) {
            Arrays.fill(principalVariationLength, 0);

            int score = searchRoot(board, depth, bestScore);

            if (stopRequested && depth > 1) {
                break;
            }

            completedDepth = depth;
            bestScore = score;

            int pvLength = principalVariationLength[0];
            bestLine = Arrays.copyOf(principalVariation[0], pvLength);

            if (pvLength > 0) {
                bestMove = bestLine[0];
            }

            listener.onInfo(new SearchInfo(
                    depth,
                    selectiveDepth,
                    score,
                    nodes,
                    elapsedMillis(),
                    table.hashFull(),
                    bestLine.clone()));

            if (bestMove == previousRootBestMove
                    && bestMove != Move.NONE) {
                stableBestMoveIterations++;
            } else {
                stableBestMoveIterations = 1;
                previousRootBestMove = bestMove;
            }

            if (isMateScore(score)
                    || stopRequested
                    || shouldStopAfterCompletedIteration(depth)) {
                break;
            }
        }

        if (bestMove == Move.NONE) {
            MoveList legalMoves = moveLists[0];
            generator.generateLegal(board, legalMoves);

            if (legalMoves.size() > 0) {
                bestMove = legalMoves.get(0);
                bestLine = new int[]{bestMove};
            }
        }

        return new SearchResult(
                bestMove,
                bestScore,
                completedDepth,
                selectiveDepth,
                nodes,
                elapsedMillis(),
                bestLine,
                stopRequested);
    }

    // -----------------------------------------------------------------------
    // Root search with aspiration windows
    // -----------------------------------------------------------------------

    private int searchRoot(Board board, int depth, int previousScore) {
        if (depth <= 2 || isMateScore(previousScore)) {
            return negamax(
                    board, depth, 0,
                    -Evaluator.INFINITY, Evaluator.INFINITY,
                    true, Move.NONE);
        }

        int alpha = previousScore - ASPIRATION_WINDOW;
        int beta = previousScore + ASPIRATION_WINDOW;
        int window = ASPIRATION_WINDOW;

        while (true) {
            int score = negamax(
                    board, depth, 0, alpha, beta, true, Move.NONE);

            if (stopRequested) {
                return score;
            }

            if (score <= alpha) {
                alpha = Math.max(-Evaluator.INFINITY, alpha - window);
                window *= 2;
            } else if (score >= beta) {
                beta = Math.min(Evaluator.INFINITY, beta + window);
                window *= 2;
            } else {
                return score;
            }
        }
    }

    // -----------------------------------------------------------------------
    // Main negamax PVS
    // -----------------------------------------------------------------------

    private int negamax(
            Board board,
            int depth,
            int ply,
            int alpha,
            int beta,
            boolean canNull,
            int previousMove) {

        if (ply >= MAX_PLY - 1) {
            return evaluate(board, ply);
        }

        if (shouldStop()) {
            return 0;
        }

        principalVariationLength[ply] = 0;

        boolean isRoot = ply == 0;
        boolean isPvNode = beta - alpha > 1;

        if (!isRoot
                && (board.isDrawByFiftyMoveRule()
                || board.isThreefoldRepetition())) {
            return 0;
        }

        if (depth <= 0) {
            return quiescence(board, ply, alpha, beta);
        }

        nodes++;
        selectiveDepth = Math.max(selectiveDepth, ply);

        long key = board.zobristKey();
        int tableIndex = table.find(key);
        int tableMove = Move.NONE;

        if (tableIndex >= 0) {
            tableMove = table.move(tableIndex);

            if (!isPvNode && table.depth(tableIndex) >= depth) {
                int tableScore = scoreFromTable(
                        table.score(tableIndex), ply);
                int flag = table.flag(tableIndex);

                if (flag == TranspositionTable.EXACT) {
                    return tableScore;
                }
                if (flag == TranspositionTable.LOWER_BOUND
                        && tableScore >= beta) {
                    return tableScore;
                }
                if (flag == TranspositionTable.UPPER_BOUND
                        && tableScore <= alpha) {
                    return tableScore;
                }
            }
        }

        int sideToMove = board.sideToMove();
        int colourIndex = SearchHeuristics.colourIndex(sideToMove);
        boolean inCheck = board.inCheck(sideToMove);

        staticEval[ply] = inCheck
                ? Evaluator.INFINITY
                : evaluate(board, ply);

        // Reverse futility pruning
        if (!isPvNode
                && !inCheck
                && depth <= 7
                && staticEval[ply] - FUTILITY_MARGIN_PER_DEPTH * depth >= beta
                && Math.abs(beta) < MATE_THRESHOLD) {
            return staticEval[ply];
        }

        // Null-move pruning
        if (canNull
                && !isPvNode
                && !inCheck
                && depth >= 3
                && staticEval[ply] >= beta
                && hasNonPawnMaterial(board, sideToMove)) {

            int reduction = NULL_MOVE_REDUCTION + (depth >= 6 ? 1 : 0);

            board.makeNullMove();
            int nullScore = -negamax(
                    board, depth - 1 - reduction, ply + 1,
                    -beta, -beta + 1, false, Move.NONE);
            board.unmakeNullMove();

            if (stopRequested) return 0;

            if (nullScore >= beta) {
                return nullScore >= MATE_THRESHOLD ? beta : nullScore;
            }
        }

        MoveList moves = moveLists[ply];
        generator.generateLegal(board, moves);

        if (moves.size() == 0) {
            return inCheck ? -Evaluator.MATE_SCORE + ply : 0;
        }

        int counterMoveHint = previousMove != Move.NONE
                ? counterMove[colourIndex]
                        [Move.from(previousMove)]
                        [Move.to(previousMove)]
                : Move.NONE;

        scoreMoves(board, moves, ply, tableMove, sideToMove, counterMoveHint);

        int originalAlpha = alpha;
        int bestMove = Move.NONE;
        int bestScore = -Evaluator.INFINITY;
        int searchedMoves = 0;
        int quietSearched = 0;

        for (int index = 0; index < moves.size(); index++) {
            selectBestMove(moves, ply, index);

            int move = moves.get(index);
            boolean quiet = isQuiet(move);

            // Futility pruning
            if (!isPvNode
                    && !inCheck
                    && depth <= 6
                    && searchedMoves > 0
                    && quiet
                    && Math.abs(alpha) < MATE_THRESHOLD) {

                int futilityMargin = FUTILITY_MARGIN_PER_DEPTH * depth;

                if (staticEval[ply] + futilityMargin <= alpha) {
                    continue;
                }
            }

            // Late-move pruning
            if (!isPvNode
                    && !inCheck
                    && depth <= 4
                    && quiet
                    && quietSearched >= LMP_BASE + depth * depth) {
                continue;
            }

            board.makeMove(move);

            boolean givesCheck = board.inCheck(board.sideToMove());
            int extension = givesCheck ? 1 : 0;
            int newDepth = depth - 1 + extension;

            int score;

            if (searchedMoves == 0) {
                score = -negamax(
                        board, newDepth, ply + 1,
                        -beta, -alpha, true, move);
            } else {
                int reduction = 0;

                if (depth >= 3
                        && quiet
                        && !inCheck
                        && !givesCheck
                        && searchedMoves >= 3) {

                    reduction = 1
                            + (searchedMoves >= 6 ? 1 : 0)
                            + (searchedMoves >= 12 ? 1 : 0);

                    if (isPvNode && reduction > 0) {
                        reduction--;
                    }
                }

                score = -negamax(
                        board, newDepth - reduction, ply + 1,
                        -alpha - 1, -alpha, true, move);

                if (!stopRequested && reduction > 0 && score > alpha) {
                    score = -negamax(
                            board, newDepth, ply + 1,
                            -alpha - 1, -alpha, true, move);
                }

                if (!stopRequested && score > alpha && score < beta) {
                    score = -negamax(
                            board, newDepth, ply + 1,
                            -beta, -alpha, true, move);
                }
            }

            board.unmakeMove();

            if (stopRequested) return 0;

            searchedMoves++;
            if (quiet) quietSearched++;

            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }

            if (score > alpha) {
                alpha = score;
                updatePrincipalVariation(ply, move);
            }

            if (alpha >= beta) {
                if (quiet) {
                    heuristics.addKiller(ply, move);
                    heuristics.addHistory(colourIndex, move, depth);

                    if (previousMove != Move.NONE) {
                        counterMove[colourIndex]
                                [Move.from(previousMove)]
                                [Move.to(previousMove)] = move;
                    }
                }
                break;
            }
        }

        int flag;
        if (bestScore <= originalAlpha) {
            flag = TranspositionTable.UPPER_BOUND;
        } else if (bestScore >= beta) {
            flag = TranspositionTable.LOWER_BOUND;
        } else {
            flag = TranspositionTable.EXACT;
        }

        table.store(key, depth, scoreToTable(bestScore, ply), flag, bestMove);

        return bestScore;
    }

    // -----------------------------------------------------------------------
    // Quiescence search with SEE pruning
    // -----------------------------------------------------------------------

    private int quiescence(Board board, int ply, int alpha, int beta) {
        if (ply >= MAX_PLY - 1 || shouldStop()) {
            return evaluate(board, ply);
        }

        nodes++;
        selectiveDepth = Math.max(selectiveDepth, ply);
        principalVariationLength[ply] = 0;

        boolean inCheck = board.inCheck(board.sideToMove());
        int standPat = 0;

        if (!inCheck) {
            standPat = evaluate(board, ply);

            if (standPat >= beta) return standPat;
            if (standPat > alpha) alpha = standPat;
        }

        MoveList moves = moveLists[ply];
        generator.generateLegal(board, moves);

        if (moves.size() == 0) {
            return inCheck ? -Evaluator.MATE_SCORE + ply : standPat;
        }

        scoreMoves(board, moves, ply, Move.NONE,
                board.sideToMove(), Move.NONE);

        for (int index = 0; index < moves.size(); index++) {
            selectBestMove(moves, ply, index);

            int move = moves.get(index);

            if (!inCheck
                    && !Move.isCapture(move)
                    && !Move.isPromotion(move)) {
                continue;
            }

            // Delta pruning
            if (!inCheck
                    && Move.isCapture(move)
                    && !Move.isPromotion(move)) {

                int capturedType = Piece.typeOf(
                        board.pieceAt(Move.to(move)));
                int capturedValue = capturedType >= Piece.PAWN
                        ? PIECE_VALUE[capturedType]
                        : 0;

                if (standPat + capturedValue + DELTA_MARGIN <= alpha) {
                    continue;
                }
            }

            // SEE pruning: skip losing captures
            if (!inCheck
                    && Move.isCapture(move)
                    && see.evaluate(board, move) < 0) {
                continue;
            }

            board.makeMove(move);
            int score = -quiescence(board, ply + 1, -beta, -alpha);
            board.unmakeMove();

            if (stopRequested) return 0;

            if (score >= beta) return score;

            if (score > alpha) {
                alpha = score;
                updatePrincipalVariation(ply, move);
            }
        }

        return alpha;
    }

    // -----------------------------------------------------------------------
    // Move ordering
    // -----------------------------------------------------------------------

    private void scoreMoves(
            Board board,
            MoveList moves,
            int ply,
            int tableMove,
            int sideToMove,
            int counterMoveHint) {

        int[] scores = moveScores[ply];
        int colourIndex = SearchHeuristics.colourIndex(sideToMove);

        for (int index = 0; index < moves.size(); index++) {
            int move = moves.get(index);
            int score;

            if (move == tableMove) {
                score = 3_000_000;
            } else if (Move.isCapture(move)) {
                int seeScore = see.evaluate(board, move);

                score = seeScore >= 0
                        ? 2_000_000 + seeScore
                        : 1_000_000 + seeScore;
            } else if (Move.isPromotion(move)) {
                score = 1_900_000 + PIECE_VALUE[Move.promotionType(move)];
            } else if (heuristics.isKiller(ply, move)) {
                score = heuristics.killer(ply, 0) == move
                        ? 1_200_000
                        : 1_100_000;
            } else if (move == counterMoveHint) {
                score = 1_050_000;
            } else {
                score = heuristics.historyScore(colourIndex, move);
            }

            scores[index] = score;
        }
    }

    private void selectBestMove(MoveList moves, int ply, int startIndex) {
        int[] scores = moveScores[ply];
        int bestIndex = startIndex;

        for (int i = startIndex + 1; i < moves.size(); i++) {
            if (scores[i] > scores[bestIndex]) {
                bestIndex = i;
            }
        }

        if (bestIndex != startIndex) {
            moves.swap(startIndex, bestIndex);
            int tmp = scores[startIndex];
            scores[startIndex] = scores[bestIndex];
            scores[bestIndex] = tmp;
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    /**
     * Static evaluation with optional deterministic noise. The noise is a
     * hash of the position key and ply, so the same position always gets the
     * same perturbation inside one search and the result stays reproducible.
     */
    private int evaluate(Board board, int ply) {
        int score = evaluator.evaluate(board);

        if (evaluationNoiseCp == 0) {
            return score;
        }

        long value = board.zobristKey()
                ^ (0x9E3779B97F4A7C15L * (ply + 1L));
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdL;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53L;
        value ^= value >>> 33;

        int span = evaluationNoiseCp * 2 + 1;
        int noise = (int) Math.floorMod(value, (long) span)
                - evaluationNoiseCp;

        return score + noise;
    }

    private boolean isQuiet(int move) {
        return !Move.isCapture(move) && !Move.isPromotion(move);
    }

    private boolean hasNonPawnMaterial(Board board, int colour) {
        return board.pieces(Piece.make(colour, Piece.KNIGHT)) != 0L
                || board.pieces(Piece.make(colour, Piece.BISHOP)) != 0L
                || board.pieces(Piece.make(colour, Piece.ROOK)) != 0L
                || board.pieces(Piece.make(colour, Piece.QUEEN)) != 0L;
    }

    private void updatePrincipalVariation(int ply, int move) {
        principalVariation[ply][0] = move;
        int childLength = principalVariationLength[ply + 1];

        if (childLength > 0) {
            System.arraycopy(
                    principalVariation[ply + 1], 0,
                    principalVariation[ply], 1,
                    childLength);
        }

        principalVariationLength[ply] = childLength + 1;
    }

    private boolean shouldStopAfterCompletedIteration(int depth) {
        if (softDeadlineNanos == Long.MAX_VALUE) {
            return false;
        }

        if (depth < 4) {
            return false;
        }

        if (stableBestMoveIterations < 2) {
            return false;
        }

        return System.nanoTime() >= softDeadlineNanos;
    }

    private boolean shouldStop() {
        if (stopRequested) return true;

        if (nodeLimit > 0L && nodes >= nodeLimit) {
            stopRequested = true;
            return true;
        }

        if ((nodes & 2_047L) == 0L
                && System.nanoTime() >= hardDeadlineNanos) {
            stopRequested = true;
            return true;
        }

        return false;
    }

    private long elapsedMillis() {
        return Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
    }

    private boolean isMateScore(int score) {
        return Math.abs(score) >= MATE_THRESHOLD;
    }

    private int scoreToTable(int score, int ply) {
        if (score >= MATE_THRESHOLD)  return score + ply;
        if (score <= -MATE_THRESHOLD) return score - ply;
        return score;
    }

    private int scoreFromTable(int score, int ply) {
        if (score >= MATE_THRESHOLD)  return score - ply;
        if (score <= -MATE_THRESHOLD) return score + ply;
        return score;
    }
}
