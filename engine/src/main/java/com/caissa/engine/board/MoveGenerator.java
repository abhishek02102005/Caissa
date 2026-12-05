package com.caissa.engine.board;

/**
 * Generates pseudo-legal moves, then filters them through make/unmake.
 *
 * Castling transit squares are tested separately because the king may not
 * move through check. En passant legality is naturally handled by making the
 * move and checking whether the moving side's king remains safe.
 */
public final class MoveGenerator {
    private static final int[] PROMOTION_TYPES = {
            Piece.QUEEN,
            Piece.ROOK,
            Piece.BISHOP,
            Piece.KNIGHT
    };

    private final MoveList pseudoMoves = new MoveList();

    public void generateLegal(Board board, MoveList legalMoves) {
        legalMoves.clear();
        pseudoMoves.clear();
        generatePseudoLegal(board, pseudoMoves);

        int movingColour = board.sideToMove();

        for (int index = 0; index < pseudoMoves.size(); index++) {
            int move = pseudoMoves.get(index);

            board.makeMove(move);
            boolean legal = !board.inCheck(movingColour);
            board.unmakeMove();

            if (legal) {
                legalMoves.add(move);
            }
        }
    }

    public void generatePseudoLegal(Board board, MoveList moves) {
        moves.clear();

        int colour = board.sideToMove();
        long friendly = board.occupancy(colour);
        long enemy = board.occupancy(Colour.opposite(colour));
        long occupancy = friendly | enemy;

        generatePawnMoves(board, moves, colour, enemy);
        generatePieceMoves(
                board,
                moves,
                colour,
                Piece.KNIGHT,
                friendly,
                occupancy);
        generatePieceMoves(
                board,
                moves,
                colour,
                Piece.BISHOP,
                friendly,
                occupancy);
        generatePieceMoves(
                board,
                moves,
                colour,
                Piece.ROOK,
                friendly,
                occupancy);
        generatePieceMoves(
                board,
                moves,
                colour,
                Piece.QUEEN,
                friendly,
                occupancy);
        generateKingMoves(board, moves, colour, friendly);
        generateCastling(board, moves, colour);
    }

    private void generatePawnMoves(
            Board board,
            MoveList moves,
            int colour,
            long enemy) {

        int pawnPiece = Piece.make(colour, Piece.PAWN);
        long pawns = board.pieces(pawnPiece);
        int direction = colour == Colour.WHITE ? 8 : -8;
        int startRank = colour == Colour.WHITE ? 1 : 6;
        int promotionFromRank = colour == Colour.WHITE ? 6 : 1;

        while (pawns != 0L) {
            int from = Bitboard.lsb(pawns);
            pawns = Bitboard.popLsb(pawns);

            int rank = Square.rankOf(from);
            int oneForward = from + direction;

            if (Square.isValid(oneForward)
                    && board.pieceAt(oneForward) == Piece.EMPTY) {

                if (rank == promotionFromRank) {
                    addPromotions(
                            moves,
                            from,
                            oneForward,
                            Move.PROMOTION);
                } else {
                    moves.add(Move.encode(
                            from,
                            oneForward,
                            Move.QUIET));

                    if (rank == startRank) {
                        int twoForward = from + 2 * direction;

                        if (board.pieceAt(twoForward) == Piece.EMPTY) {
                            moves.add(Move.encode(
                                    from,
                                    twoForward,
                                    Move.DOUBLE_PAWN_PUSH));
                        }
                    }
                }
            }

            long captures = Attacks.pawn(colour, from) & enemy;

            while (captures != 0L) {
                int to = Bitboard.lsb(captures);
                captures = Bitboard.popLsb(captures);

                int capturedPiece = board.pieceAt(to);

                // Kings are never captured. Checkmate ends the game instead.
                if (capturedPiece != Piece.EMPTY
                        && Piece.typeOf(capturedPiece) != Piece.KING) {

                    if (rank == promotionFromRank) {
                        addPromotions(
                                moves,
                                from,
                                to,
                                Move.PROMOTION_CAPTURE);
                    } else {
                        moves.add(Move.encode(
                                from,
                                to,
                                Move.CAPTURE));
                    }
                }
            }

            int enPassant = board.enPassantSquare();

            if (enPassant != Square.NONE
                    && Bitboard.contains(
                    Attacks.pawn(colour, from),
                    enPassant)) {

                int capturedSquare = enPassant
                        + (colour == Colour.WHITE ? -8 : 8);

                int expectedPawn = Piece.make(
                        Colour.opposite(colour),
                        Piece.PAWN);

                if (board.pieceAt(enPassant) == Piece.EMPTY
                        && board.pieceAt(capturedSquare) == expectedPawn) {
                    moves.add(Move.encode(
                            from,
                            enPassant,
                            Move.EN_PASSANT));
                }
            }
        }
    }

    private void addPromotions(
            MoveList moves,
            int from,
            int to,
            int flag) {

        for (int promotionType : PROMOTION_TYPES) {
            moves.add(Move.encode(
                    from,
                    to,
                    flag,
                    promotionType));
        }
    }

    private void generatePieceMoves(
            Board board,
            MoveList moves,
            int colour,
            int pieceType,
            long friendly,
            long occupancy) {

        int piece = Piece.make(colour, pieceType);
        long pieces = board.pieces(piece);

        while (pieces != 0L) {
            int from = Bitboard.lsb(pieces);
            pieces = Bitboard.popLsb(pieces);

            long targets = Attacks.of(
                    pieceType,
                    colour,
                    from,
                    occupancy) & ~friendly;

            while (targets != 0L) {
                int to = Bitboard.lsb(targets);
                targets = Bitboard.popLsb(targets);

                addNormalOrCapture(board, moves, from, to);
            }
        }
    }

    private void generateKingMoves(
            Board board,
            MoveList moves,
            int colour,
            long friendly) {

        int from = board.kingSquare(colour);
        long targets = Attacks.king(from) & ~friendly;

        while (targets != 0L) {
            int to = Bitboard.lsb(targets);
            targets = Bitboard.popLsb(targets);

            addNormalOrCapture(board, moves, from, to);
        }
    }

    private void addNormalOrCapture(
            Board board,
            MoveList moves,
            int from,
            int to) {

        int targetPiece = board.pieceAt(to);

        if (targetPiece == Piece.EMPTY) {
            moves.add(Move.encode(from, to, Move.QUIET));
        } else if (Piece.typeOf(targetPiece) != Piece.KING) {
            moves.add(Move.encode(from, to, Move.CAPTURE));
        }
    }

    private void generateCastling(
            Board board,
            MoveList moves,
            int colour) {

        int enemy = Colour.opposite(colour);

        if (board.inCheck(colour)) {
            return;
        }

        if (colour == Colour.WHITE) {
            if (CastlingRights.has(
                    board.castlingRights(),
                    CastlingRights.WHITE_KING_SIDE)
                    && board.pieceAt(Square.F1) == Piece.EMPTY
                    && board.pieceAt(Square.G1) == Piece.EMPTY
                    && canCrossSquare(
                    board,
                    Square.E1,
                    Square.F1,
                    colour)
                    && !board.isSquareAttacked(Square.G1, enemy)) {

                moves.add(Move.encode(
                        Square.E1,
                        Square.G1,
                        Move.KING_CASTLE));
            }

            if (CastlingRights.has(
                    board.castlingRights(),
                    CastlingRights.WHITE_QUEEN_SIDE)
                    && board.pieceAt(Square.D1) == Piece.EMPTY
                    && board.pieceAt(Square.C1) == Piece.EMPTY
                    && board.pieceAt(Square.B1) == Piece.EMPTY
                    && canCrossSquare(
                    board,
                    Square.E1,
                    Square.D1,
                    colour)
                    && !board.isSquareAttacked(Square.C1, enemy)) {

                moves.add(Move.encode(
                        Square.E1,
                        Square.C1,
                        Move.QUEEN_CASTLE));
            }
        } else {
            if (CastlingRights.has(
                    board.castlingRights(),
                    CastlingRights.BLACK_KING_SIDE)
                    && board.pieceAt(Square.F8) == Piece.EMPTY
                    && board.pieceAt(Square.G8) == Piece.EMPTY
                    && canCrossSquare(
                    board,
                    Square.E8,
                    Square.F8,
                    colour)
                    && !board.isSquareAttacked(Square.G8, enemy)) {

                moves.add(Move.encode(
                        Square.E8,
                        Square.G8,
                        Move.KING_CASTLE));
            }

            if (CastlingRights.has(
                    board.castlingRights(),
                    CastlingRights.BLACK_QUEEN_SIDE)
                    && board.pieceAt(Square.D8) == Piece.EMPTY
                    && board.pieceAt(Square.C8) == Piece.EMPTY
                    && board.pieceAt(Square.B8) == Piece.EMPTY
                    && canCrossSquare(
                    board,
                    Square.E8,
                    Square.D8,
                    colour)
                    && !board.isSquareAttacked(Square.C8, enemy)) {

                moves.add(Move.encode(
                        Square.E8,
                        Square.C8,
                        Move.QUEEN_CASTLE));
            }
        }
    }

    private boolean canCrossSquare(
            Board board,
            int from,
            int through,
            int colour) {

        int transitMove = Move.encode(from, through, Move.QUIET);

        board.makeMove(transitMove);
        boolean safe = !board.inCheck(colour);
        board.unmakeMove();

        return safe;
    }

    public int parseUciMove(Board board, String notation) {
        if (notation == null
                || (notation.length() != 4 && notation.length() != 5)) {
            return Move.NONE;
        }

        MoveList legalMoves = new MoveList();
        generateLegal(board, legalMoves);

        for (int index = 0; index < legalMoves.size(); index++) {
            int move = legalMoves.get(index);

            if (Move.toUci(move).equals(notation)) {
                return move;
            }
        }

        return Move.NONE;
    }
}
