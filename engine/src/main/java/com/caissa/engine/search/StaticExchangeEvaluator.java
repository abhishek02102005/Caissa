package com.caissa.engine.search;

import com.caissa.engine.board.Attacks;
import com.caissa.engine.board.Board;
import com.caissa.engine.board.Colour;
import com.caissa.engine.board.Move;
import com.caissa.engine.board.Piece;
import com.caissa.engine.board.Square;

/**
 * Static exchange evaluation for captures.
 *
 * Simulates the sequence of least-valuable attackers on the destination
 * square without making moves or allocating objects. Positive scores favour
 * the side making the original capture.
 */
public final class StaticExchangeEvaluator {
    private static final int[] VALUE = {
            0, 100, 325, 335, 500, 975, 20_000
    };

    private static final int MAX_EXCHANGES = 32;

    private final int[] gains = new int[MAX_EXCHANGES];

    public int evaluate(Board board, int move) {
        if (!Move.isCapture(move) && !Move.isPromotion(move)) {
            return 0;
        }

        int from = Move.from(move);
        int target = Move.to(move);
        int movingPiece = board.pieceAt(from);
        int movingType = Piece.typeOf(movingPiece);
        int side = Piece.colourOf(movingPiece);

        int capturedSquare = Move.flag(move) == Move.EN_PASSANT
                ? target + (side == Colour.WHITE ? -8 : 8)
                : target;

        int capturedPiece = board.pieceAt(capturedSquare);
        int capturedValue = capturedPiece == Piece.EMPTY
                ? 0
                : VALUE[Piece.typeOf(capturedPiece)];

        int pieceOnTargetType = movingType;
        int promotionGain = 0;

        if (Move.isPromotion(move)) {
            pieceOnTargetType = Move.promotionType(move);
            promotionGain = VALUE[pieceOnTargetType] - VALUE[Piece.PAWN];
        }

        gains[0] = capturedValue + promotionGain;

        long occupancy = board.occupancy();
        occupancy &= ~(1L << from);

        if (Move.flag(move) == Move.EN_PASSANT) {
            occupancy &= ~(1L << capturedSquare);
        }

        occupancy |= 1L << target;

        int depth = 0;
        int attackingSide = Colour.opposite(side);

        while (depth + 1 < MAX_EXCHANGES) {
            long attackers = attackersTo(
                    board,
                    target,
                    occupancy,
                    attackingSide);

            if (attackers == 0L) {
                break;
            }

            int attackerSquare = leastValuableAttacker(
                    board,
                    attackers,
                    attackingSide);

            if (attackerSquare == Square.NONE) {
                break;
            }

            int attackerPiece = board.pieceAt(attackerSquare);
            int attackerType = Piece.typeOf(attackerPiece);

            depth++;
            gains[depth] = VALUE[pieceOnTargetType] - gains[depth - 1];

            pieceOnTargetType = attackerType;
            occupancy &= ~(1L << attackerSquare);
            attackingSide = Colour.opposite(attackingSide);
        }

        while (depth > 0) {
            gains[depth - 1] = Math.min(
                    gains[depth - 1],
                    -gains[depth]);
            depth--;
        }

        return gains[0];
    }

    private long attackersTo(
            Board board,
            int target,
            long occupancy,
            int colour) {

        long attackers = 0L;

        int pawn = Piece.make(colour, Piece.PAWN);
        int knight = Piece.make(colour, Piece.KNIGHT);
        int bishop = Piece.make(colour, Piece.BISHOP);
        int rook = Piece.make(colour, Piece.ROOK);
        int queen = Piece.make(colour, Piece.QUEEN);
        int king = Piece.make(colour, Piece.KING);

        int reversePawnColour = Colour.opposite(colour);

        attackers |= Attacks.pawn(reversePawnColour, target)
                & board.pieces(pawn);
        attackers |= Attacks.knight(target)
                & board.pieces(knight);
        attackers |= Attacks.bishop(target, occupancy)
                & (board.pieces(bishop) | board.pieces(queen));
        attackers |= Attacks.rook(target, occupancy)
                & (board.pieces(rook) | board.pieces(queen));
        attackers |= Attacks.king(target)
                & board.pieces(king);

        return attackers & occupancy;
    }

    private int leastValuableAttacker(
            Board board,
            long attackers,
            int colour) {

        for (int type = Piece.PAWN; type <= Piece.KING; type++) {
            int piece = Piece.make(colour, type);
            long candidates = attackers & board.pieces(piece);

            if (candidates != 0L) {
                return Long.numberOfTrailingZeros(candidates);
            }
        }

        return Square.NONE;
    }
}
