package com.caissa.engine.eval;

import com.caissa.engine.board.Attacks;
import com.caissa.engine.board.Bitboard;
import com.caissa.engine.board.Board;
import com.caissa.engine.board.Colour;
import com.caissa.engine.board.Piece;
import com.caissa.engine.board.Square;

/**
 * Allocation-free tapered classical evaluation.
 *
 * Scores are computed from White's perspective and then converted to the
 * perspective of the side to move. Positive therefore always favours the
 * player whose turn it is.
 */
public final class Evaluator {
    public static final int MATE_SCORE = 30_000;
    public static final int INFINITY = 32_000;

    private static final int[] MG_VALUE = {
            0, 100, 325, 335, 500, 975, 0
    };

    private static final int[] EG_VALUE = {
            0, 120, 310, 330, 525, 950, 0
    };

    private static final int[] PHASE_VALUE = {
            0, 0, 1, 1, 2, 4, 0
    };

    private static final int MAX_PHASE = 24;

    public int evaluate(Board board) {
        int whiteScore = evaluateWhite(board);

        return board.sideToMove() == Colour.WHITE
                ? whiteScore
                : -whiteScore;
    }

    public int evaluateWhite(Board board) {
        int middleGame = 0;
        int endGame = 0;
        int phase = 0;

        long occupancy = board.occupancy();

        for (int square = 0; square < 64; square++) {
            int piece = board.pieceAt(square);

            if (piece == Piece.EMPTY) {
                continue;
            }

            int colour = Piece.colourOf(piece);
            int type = Piece.typeOf(piece);
            int sign = colour == Colour.WHITE ? 1 : -1;
            int relativeSquare = colour == Colour.WHITE
                    ? square
                    : mirror(square);

            middleGame += sign * (
                    MG_VALUE[type]
                            + middleGameSquare(type, relativeSquare));

            endGame += sign * (
                    EG_VALUE[type]
                            + endGameSquare(type, relativeSquare));

            phase += PHASE_VALUE[type];

            if (type != Piece.PAWN && type != Piece.KING) {
                long attacks = Attacks.of(
                        type,
                        colour,
                        square,
                        occupancy);

                int mobility = Bitboard.count(
                        attacks & ~board.occupancy(colour));

                middleGame += sign * mobilityBonus(type, mobility);
                endGame += sign * mobilityBonus(type, mobility) / 2;
            }
        }

        middleGame += pawnStructure(board, Colour.WHITE);
        middleGame -= pawnStructure(board, Colour.BLACK);

        endGame += pawnStructure(board, Colour.WHITE);
        endGame -= pawnStructure(board, Colour.BLACK);

        if (Bitboard.count(board.pieces(Piece.WHITE_BISHOP)) >= 2) {
            middleGame += 30;
            endGame += 45;
        }

        if (Bitboard.count(board.pieces(Piece.BLACK_BISHOP)) >= 2) {
            middleGame -= 30;
            endGame -= 45;
        }

        phase = Math.min(phase, MAX_PHASE);

        return (middleGame * phase
                + endGame * (MAX_PHASE - phase))
                / MAX_PHASE;
    }

    private int pawnStructure(Board board, int colour) {
        int score = 0;
        int pawn = Piece.make(colour, Piece.PAWN);
        long pawns = board.pieces(pawn);

        for (int file = 0; file < 8; file++) {
            long filePawns = pawns & fileMask(file);
            int count = Bitboard.count(filePawns);

            if (count > 1) {
                score -= 14 * (count - 1);
            }

            if (count > 0) {
                long adjacentFiles = 0L;

                if (file > 0) {
                    adjacentFiles |= fileMask(file - 1);
                }

                if (file < 7) {
                    adjacentFiles |= fileMask(file + 1);
                }

                if ((pawns & adjacentFiles) == 0L) {
                    score -= 12 * count;
                }
            }
        }

        long remaining = pawns;

        while (remaining != 0L) {
            int square = Bitboard.lsb(remaining);
            remaining = Bitboard.popLsb(remaining);

            if (isPassedPawn(board, colour, square)) {
                int relativeRank = colour == Colour.WHITE
                        ? Square.rankOf(square)
                        : 7 - Square.rankOf(square);

                score += 12 + relativeRank * relativeRank * 4;
            }
        }

        return score;
    }

    private boolean isPassedPawn(
            Board board,
            int colour,
            int square) {

        int enemyPawn = Piece.make(
                Colour.opposite(colour),
                Piece.PAWN);

        long enemies = board.pieces(enemyPawn);
        int file = Square.fileOf(square);
        int rank = Square.rankOf(square);

        int firstFile = Math.max(0, file - 1);
        int lastFile = Math.min(7, file + 1);

        for (int targetFile = firstFile;
             targetFile <= lastFile;
             targetFile++) {

            if (colour == Colour.WHITE) {
                for (int targetRank = rank + 1;
                     targetRank < 8;
                     targetRank++) {

                    if (Bitboard.contains(
                            enemies,
                            Square.of(targetFile, targetRank))) {
                        return false;
                    }
                }
            } else {
                for (int targetRank = rank - 1;
                     targetRank >= 0;
                     targetRank--) {

                    if (Bitboard.contains(
                            enemies,
                            Square.of(targetFile, targetRank))) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    private int middleGameSquare(int type, int square) {
        int file = Square.fileOf(square);
        int rank = Square.rankOf(square);
        int centreDistance = centreDistance(file, rank);

        return switch (type) {
            case Piece.PAWN ->
                    rank * 7 - Math.abs(file * 2 - 7);

            case Piece.KNIGHT ->
                    34 - centreDistance * 8;

            case Piece.BISHOP ->
                    24 - centreDistance * 4;

            case Piece.ROOK ->
                    rank * 2 - centreDistance;

            case Piece.QUEEN ->
                    8 - centreDistance * 2;

            case Piece.KING ->
                    rank <= 1
                            ? 18 - centreDistance * 3
                            : -rank * 10 - centreDistance * 2;

            default -> 0;
        };
    }

    private int endGameSquare(int type, int square) {
        int file = Square.fileOf(square);
        int rank = Square.rankOf(square);
        int centreDistance = centreDistance(file, rank);

        return switch (type) {
            case Piece.PAWN ->
                    rank * 12 - Math.abs(file * 2 - 7);

            case Piece.KNIGHT ->
                    24 - centreDistance * 6;

            case Piece.BISHOP ->
                    20 - centreDistance * 3;

            case Piece.ROOK ->
                    rank * 3;

            case Piece.QUEEN ->
                    10 - centreDistance;

            case Piece.KING ->
                    36 - centreDistance * 8;

            default -> 0;
        };
    }

    private int mobilityBonus(int type, int mobility) {
        return switch (type) {
            case Piece.KNIGHT -> mobility * 4;
            case Piece.BISHOP -> mobility * 4;
            case Piece.ROOK -> mobility * 2;
            case Piece.QUEEN -> mobility;
            default -> 0;
        };
    }

    private int centreDistance(int file, int rank) {
        return Math.abs(file * 2 - 7)
                + Math.abs(rank * 2 - 7);
    }

    private long fileMask(int file) {
        return Bitboard.FILE_A << file;
    }

    private int mirror(int square) {
        return square ^ 56;
    }
}
