package com.caissa.engine.board;

/**
 * Mutable chess position backed by mailbox and bitboards.
 *
 * Move execution uses primitive undo arrays. No board copies or object
 * allocations are required by make/unmake.
 */
public final class Board {
    public static final String START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private static final int MAX_UNDO = 2048;

    private final int[] pieces = new int[64];
    private final long[] pieceBitboards = new long[15];
    private final long[] colourBitboards = new long[2];

    private final int[] undoMoves = new int[MAX_UNDO];
    private final int[] undoCaptured = new int[MAX_UNDO];
    private final int[] undoCastling = new int[MAX_UNDO];
    private final int[] undoEnPassant = new int[MAX_UNDO];
    private final int[] undoHalfmove = new int[MAX_UNDO];
    private final int[] undoFullmove = new int[MAX_UNDO];
    private final long[] undoKeys = new long[MAX_UNDO];

    private int sideToMove;
    private int castlingRights;
    private int enPassantSquare;
    private int halfmoveClock;
    private int fullmoveNumber;
    private final long[] repetitionKeys =
            new long[MAX_UNDO + 1];

    private int repetitionPly;

    private int undoPly;
    private long zobristKey;

    private Board() {
    }

    public static Board startingPosition() {
        return fromFen(START_FEN);
    }

    public static Board fromFen(String fen) {
        if (fen == null || fen.isBlank()) {
            throw new IllegalArgumentException("FEN must not be blank");
        }

        String[] fields = fen.trim().split("\\s+");
        if (fields.length != 6) {
            throw new IllegalArgumentException(
                    "FEN must contain six fields: " + fen);
        }

        Board board = new Board();
        board.parsePlacement(fields[0]);
        board.sideToMove = parseSide(fields[1]);
        board.castlingRights = CastlingRights.fromFen(fields[2]);
        board.enPassantSquare = parseEnPassant(fields[3], board.sideToMove);
        board.halfmoveClock = parseClock(fields[4], "halfmove");
        board.fullmoveNumber = parseFullmove(fields[5]);
        board.validate();
        board.zobristKey = Zobrist.compute(board);
        board.repetitionKeys[0] = board.zobristKey;
        board.repetitionPly = 0;
        return board;
    }

    private void parsePlacement(String placement) {
        String[] ranks = placement.split("/");
        if (ranks.length != 8) {
            throw new IllegalArgumentException(
                    "Placement must contain eight ranks: " + placement);
        }

        for (int rankIndex = 0; rankIndex < 8; rankIndex++) {
            String rankText = ranks[rankIndex];
            int rank = 7 - rankIndex;
            int file = 0;

            for (int index = 0; index < rankText.length(); index++) {
                char symbol = rankText.charAt(index);

                if (symbol >= '1' && symbol <= '8') {
                    file += symbol - '0';
                    if (file > 8) {
                        throw new IllegalArgumentException(
                                "Rank overflows: " + rankText);
                    }
                } else {
                    if (file > 7) {
                        throw new IllegalArgumentException(
                                "Rank overflows: " + rankText);
                    }

                    int piece = Piece.fromFenChar(symbol);
                    addPieceRaw(piece, Square.of(file, rank));
                    file++;
                }
            }

            if (file != 8) {
                throw new IllegalArgumentException(
                        "Rank does not fill eight files: " + rankText);
            }
        }
    }

    private static int parseSide(String field) {
        return switch (field) {
            case "w" -> Colour.WHITE;
            case "b" -> Colour.BLACK;
            default -> throw new IllegalArgumentException(
                    "Invalid side to move: " + field);
        };
    }

    private static int parseEnPassant(String field, int side) {
        if (field.equals("-")) {
            return Square.NONE;
        }

        int square = Square.parse(field);
        int rank = Square.rankOf(square);
        int expectedRank = side == Colour.WHITE ? 5 : 2;

        if (rank != expectedRank) {
            throw new IllegalArgumentException(
                    "En passant square inconsistent with side to move: "
                            + field);
        }

        return square;
    }

    private static int parseClock(String field, String name) {
        try {
            int value = Integer.parseInt(field);
            if (value < 0) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Invalid " + name + " clock: " + field);
        }
    }

    private static int parseFullmove(String field) {
        try {
            int value = Integer.parseInt(field);
            if (value < 1) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Invalid fullmove number: " + field);
        }
    }

    private void validate() {
        if (Bitboard.count(pieceBitboards[Piece.WHITE_KING]) != 1) {
            throw new IllegalArgumentException(
                    "White must have exactly one king");
        }

        if (Bitboard.count(pieceBitboards[Piece.BLACK_KING]) != 1) {
            throw new IllegalArgumentException(
                    "Black must have exactly one king");
        }

        long pawns = pieceBitboards[Piece.WHITE_PAWN]
                | pieceBitboards[Piece.BLACK_PAWN];

        if ((pawns & (Bitboard.RANK_1 | Bitboard.RANK_8)) != 0L) {
            throw new IllegalArgumentException(
                    "Pawns may not occupy the first or last rank");
        }

        validateCastlingRights();
    }

    private void validateCastlingRights() {
        requireCastlingPieces(
                CastlingRights.WHITE_KING_SIDE,
                Piece.WHITE_KING,
                Square.E1,
                Piece.WHITE_ROOK,
                Square.H1,
                'K');

        requireCastlingPieces(
                CastlingRights.WHITE_QUEEN_SIDE,
                Piece.WHITE_KING,
                Square.E1,
                Piece.WHITE_ROOK,
                Square.A1,
                'Q');

        requireCastlingPieces(
                CastlingRights.BLACK_KING_SIDE,
                Piece.BLACK_KING,
                Square.E8,
                Piece.BLACK_ROOK,
                Square.H8,
                'k');

        requireCastlingPieces(
                CastlingRights.BLACK_QUEEN_SIDE,
                Piece.BLACK_KING,
                Square.E8,
                Piece.BLACK_ROOK,
                Square.A8,
                'q');
    }

    private void requireCastlingPieces(
            int flag,
            int king,
            int kingSquare,
            int rook,
            int rookSquare,
            char symbol) {

        if (CastlingRights.has(castlingRights, flag)
                && (pieces[kingSquare] != king
                || pieces[rookSquare] != rook)) {
            throw new IllegalArgumentException(
                    "Castling right '" + symbol + "' requires king on "
                            + Square.format(kingSquare) + " and rook on "
                            + Square.format(rookSquare));
        }
    }

    public int repetitionCount() {
        int count = 0;
        long key = zobristKey;

        for (int index = repetitionPly; index >= 0; index -= 2) {
            if (repetitionKeys[index] == key) {
                count++;
            }
        }

        return count;
    }

    public boolean isThreefoldRepetition() {
        return repetitionCount() >= 3;
    }

    public boolean isDrawByFiftyMoveRule() {
        return halfmoveClock >= 100;
    }

    public void makeMove(int move) {
        if (move == Move.NONE) {
            throw new IllegalArgumentException("Cannot make a null move");
        }

        if (undoPly >= MAX_UNDO) {
            throw new IllegalStateException("Undo stack overflow");
        }

        int from = Move.from(move);
        int to = Move.to(move);
        int flag = Move.flag(move);
        int movingPiece = pieces[from];

        if (movingPiece == Piece.EMPTY) {
            throw new IllegalArgumentException(
                    "No piece on source square " + Square.format(from));
        }

        if (Piece.colourOf(movingPiece) != sideToMove) {
            throw new IllegalArgumentException(
                    "Source piece is not owned by side to move");
        }

        int capturedSquare = flag == Move.EN_PASSANT
                ? to + (sideToMove == Colour.WHITE ? -8 : 8)
                : to;

        int capturedPiece = pieces[capturedSquare];

        saveUndo(move, capturedPiece);

        if (enPassantSquare != Square.NONE) {
            zobristKey ^= Zobrist.enPassantFile(
                    Square.fileOf(enPassantSquare));
        }

        zobristKey ^= Zobrist.castling(castlingRights);
        enPassantSquare = Square.NONE;

        removePiece(movingPiece, from);

        if (capturedPiece != Piece.EMPTY) {
            removePiece(capturedPiece, capturedSquare);
        }

        if (Move.isPromotion(move)) {
            int promotedPiece = Piece.make(
                    sideToMove,
                    Move.promotionType(move));
            addPiece(promotedPiece, to);
        } else {
            addPiece(movingPiece, to);
        }

        if (flag == Move.KING_CASTLE) {
            int rookFrom = sideToMove == Colour.WHITE
                    ? Square.H1
                    : Square.H8;
            int rookTo = sideToMove == Colour.WHITE
                    ? Square.F1
                    : Square.F8;
            moveRookForCastle(rookFrom, rookTo);
        } else if (flag == Move.QUEEN_CASTLE) {
            int rookFrom = sideToMove == Colour.WHITE
                    ? Square.A1
                    : Square.A8;
            int rookTo = sideToMove == Colour.WHITE
                    ? Square.D1
                    : Square.D8;
            moveRookForCastle(rookFrom, rookTo);
        }

        updateCastlingRights(
                movingPiece,
                from,
                capturedPiece,
                capturedSquare);

        zobristKey ^= Zobrist.castling(castlingRights);

        if (flag == Move.DOUBLE_PAWN_PUSH) {
            enPassantSquare = sideToMove == Colour.WHITE
                    ? from + 8
                    : from - 8;

            zobristKey ^= Zobrist.enPassantFile(
                    Square.fileOf(enPassantSquare));
        }

        if (Piece.typeOf(movingPiece) == Piece.PAWN
                || capturedPiece != Piece.EMPTY) {
            halfmoveClock = 0;
        } else {
            halfmoveClock++;
        }

        if (sideToMove == Colour.BLACK) {
            fullmoveNumber++;
        }

        sideToMove = Colour.opposite(sideToMove);
        zobristKey ^= Zobrist.sideToMove();

        repetitionPly++;
        repetitionKeys[repetitionPly] = zobristKey;
    }

    public void unmakeMove() {
        if (undoPly == 0) {
            throw new IllegalStateException("Undo stack is empty");
        }

        if (undoMoves[undoPly - 1] == Move.NONE) {
            throw new IllegalStateException(
                    "Top of undo stack is a null move; use unmakeNullMove");
        }

        int index = --undoPly;
        int move = undoMoves[index];
        int capturedPiece = undoCaptured[index];
        int from = Move.from(move);
        int to = Move.to(move);
        int flag = Move.flag(move);

        sideToMove = Colour.opposite(sideToMove);

        int destinationPiece = pieces[to];
        removePiece(destinationPiece, to);

        if (flag == Move.KING_CASTLE) {
            int rookFrom = sideToMove == Colour.WHITE
                    ? Square.F1
                    : Square.F8;
            int rookTo = sideToMove == Colour.WHITE
                    ? Square.H1
                    : Square.H8;
            moveRookForCastle(rookFrom, rookTo);
        } else if (flag == Move.QUEEN_CASTLE) {
            int rookFrom = sideToMove == Colour.WHITE
                    ? Square.D1
                    : Square.D8;
            int rookTo = sideToMove == Colour.WHITE
                    ? Square.A1
                    : Square.A8;
            moveRookForCastle(rookFrom, rookTo);
        }

        int originalPiece = Move.isPromotion(move)
                ? Piece.make(sideToMove, Piece.PAWN)
                : destinationPiece;

        addPiece(originalPiece, from);

        if (capturedPiece != Piece.EMPTY) {
            int capturedSquare = flag == Move.EN_PASSANT
                    ? to + (sideToMove == Colour.WHITE ? -8 : 8)
                    : to;
            addPiece(capturedPiece, capturedSquare);
        }

        castlingRights = undoCastling[index];
        enPassantSquare = undoEnPassant[index];
        halfmoveClock = undoHalfmove[index];
        fullmoveNumber = undoFullmove[index];

        // Restore this last because piece operations above alter the key.
        zobristKey = undoKeys[index];
        repetitionPly--;
    }

    /**
     * Passes the turn without moving a piece. Used only by null-move
     * pruning. Must never be called while the side to move is in check.
     */
    public void makeNullMove() {
        if (undoPly >= MAX_UNDO) {
            throw new IllegalStateException("Undo stack overflow");
        }

        saveUndo(Move.NONE, Piece.EMPTY);

        if (enPassantSquare != Square.NONE) {
            zobristKey ^= Zobrist.enPassantFile(
                    Square.fileOf(enPassantSquare));
            enPassantSquare = Square.NONE;
        }

        halfmoveClock++;

        if (sideToMove == Colour.BLACK) {
            fullmoveNumber++;
        }

        sideToMove = Colour.opposite(sideToMove);
        zobristKey ^= Zobrist.sideToMove();

        repetitionPly++;
        repetitionKeys[repetitionPly] = zobristKey;
    }

    public void unmakeNullMove() {
        if (undoPly == 0 || undoMoves[undoPly - 1] != Move.NONE) {
            throw new IllegalStateException(
                    "Top of undo stack is not a null move");
        }

        int index = --undoPly;

        sideToMove = Colour.opposite(sideToMove);
        castlingRights = undoCastling[index];
        enPassantSquare = undoEnPassant[index];
        halfmoveClock = undoHalfmove[index];
        fullmoveNumber = undoFullmove[index];
        zobristKey = undoKeys[index];
        repetitionPly--;
    }

    private void saveUndo(int move, int capturedPiece) {
        undoMoves[undoPly] = move;
        undoCaptured[undoPly] = capturedPiece;
        undoCastling[undoPly] = castlingRights;
        undoEnPassant[undoPly] = enPassantSquare;
        undoHalfmove[undoPly] = halfmoveClock;
        undoFullmove[undoPly] = fullmoveNumber;
        undoKeys[undoPly] = zobristKey;
        undoPly++;
    }

    private void moveRookForCastle(int from, int to) {
        int rook = pieces[from];

        if (rook == Piece.EMPTY
                || Piece.typeOf(rook) != Piece.ROOK
                || Piece.colourOf(rook) != sideToMove) {
            throw new IllegalStateException(
                    "Invalid rook placement for castling");
        }

        removePiece(rook, from);
        addPiece(rook, to);
    }

    private void updateCastlingRights(
            int movingPiece,
            int from,
            int capturedPiece,
            int capturedSquare) {

        if (movingPiece == Piece.WHITE_KING) {
            castlingRights &= ~(CastlingRights.WHITE_KING_SIDE
                    | CastlingRights.WHITE_QUEEN_SIDE);
        } else if (movingPiece == Piece.BLACK_KING) {
            castlingRights &= ~(CastlingRights.BLACK_KING_SIDE
                    | CastlingRights.BLACK_QUEEN_SIDE);
        } else if (movingPiece == Piece.WHITE_ROOK) {
            if (from == Square.H1) {
                castlingRights &= ~CastlingRights.WHITE_KING_SIDE;
            } else if (from == Square.A1) {
                castlingRights &= ~CastlingRights.WHITE_QUEEN_SIDE;
            }
        } else if (movingPiece == Piece.BLACK_ROOK) {
            if (from == Square.H8) {
                castlingRights &= ~CastlingRights.BLACK_KING_SIDE;
            } else if (from == Square.A8) {
                castlingRights &= ~CastlingRights.BLACK_QUEEN_SIDE;
            }
        }

        if (capturedPiece == Piece.WHITE_ROOK) {
            if (capturedSquare == Square.H1) {
                castlingRights &= ~CastlingRights.WHITE_KING_SIDE;
            } else if (capturedSquare == Square.A1) {
                castlingRights &= ~CastlingRights.WHITE_QUEEN_SIDE;
            }
        } else if (capturedPiece == Piece.BLACK_ROOK) {
            if (capturedSquare == Square.H8) {
                castlingRights &= ~CastlingRights.BLACK_KING_SIDE;
            } else if (capturedSquare == Square.A8) {
                castlingRights &= ~CastlingRights.BLACK_QUEEN_SIDE;
            }
        }
    }

    private void addPieceRaw(int piece, int square) {
        if (pieces[square] != Piece.EMPTY) {
            throw new IllegalStateException(
                    "Square is already occupied: " + Square.format(square));
        }

        pieces[square] = piece;
        pieceBitboards[piece] |= 1L << square;
        colourBitboards[Piece.colourOf(piece)] |= 1L << square;
    }

    private void addPiece(int piece, int square) {
        addPieceRaw(piece, square);
        zobristKey ^= Zobrist.pieceSquare(piece, square);
    }

    private void removePiece(int piece, int square) {
        if (piece == Piece.EMPTY || pieces[square] != piece) {
            throw new IllegalStateException(
                    "Piece mismatch on " + Square.format(square));
        }

        pieces[square] = Piece.EMPTY;
        pieceBitboards[piece] &= ~(1L << square);
        colourBitboards[Piece.colourOf(piece)] &= ~(1L << square);
        zobristKey ^= Zobrist.pieceSquare(piece, square);
    }

    public boolean isSquareAttacked(int square, int byColour) {
        Square.requireValid(square);
        Colour.requireValid(byColour);

        int oppositePawnColour = Colour.opposite(byColour);

        if ((Attacks.pawn(oppositePawnColour, square)
                & pieces(Piece.make(byColour, Piece.PAWN))) != 0L) {
            return true;
        }

        if ((Attacks.knight(square)
                & pieces(Piece.make(byColour, Piece.KNIGHT))) != 0L) {
            return true;
        }

        if ((Attacks.king(square)
                & pieces(Piece.make(byColour, Piece.KING))) != 0L) {
            return true;
        }

        long diagonalAttackers =
                pieces(Piece.make(byColour, Piece.BISHOP))
                        | pieces(Piece.make(byColour, Piece.QUEEN));

        if ((Attacks.bishop(square, occupancy())
                & diagonalAttackers) != 0L) {
            return true;
        }

        long straightAttackers =
                pieces(Piece.make(byColour, Piece.ROOK))
                        | pieces(Piece.make(byColour, Piece.QUEEN));

        return (Attacks.rook(square, occupancy())
                & straightAttackers) != 0L;
    }

    public boolean inCheck(int colour) {
        return isSquareAttacked(
                kingSquare(colour),
                Colour.opposite(colour));
    }

    public int pieceAt(int square) {
        Square.requireValid(square);
        return pieces[square];
    }

    public long pieces(int piece) {
        Piece.requireValidPiece(piece);
        return pieceBitboards[piece];
    }

    public long occupancy(int colour) {
        Colour.requireValid(colour);
        return colourBitboards[colour];
    }

    public long occupancy() {
        return colourBitboards[Colour.WHITE]
                | colourBitboards[Colour.BLACK];
    }

    public int kingSquare(int colour) {
        Colour.requireValid(colour);
        int king = Piece.make(colour, Piece.KING);
        return Bitboard.lsb(pieceBitboards[king]);
    }

    public int sideToMove() {
        return sideToMove;
    }

    public int castlingRights() {
        return castlingRights;
    }

    public int enPassantSquare() {
        return enPassantSquare;
    }

    public int halfmoveClock() {
        return halfmoveClock;
    }

    public int fullmoveNumber() {
        return fullmoveNumber;
    }

    public int undoPly() {
        return undoPly;
    }

    public long zobristKey() {
        return zobristKey;
    }

    public String toFen() {
        StringBuilder builder = new StringBuilder();

        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;

            for (int file = 0; file < 8; file++) {
                int piece = pieces[Square.of(file, rank)];

                if (piece == Piece.EMPTY) {
                    empty++;
                } else {
                    if (empty > 0) {
                        builder.append(empty);
                        empty = 0;
                    }
                    builder.append(Piece.toFenChar(piece));
                }
            }

            if (empty > 0) {
                builder.append(empty);
            }

            if (rank > 0) {
                builder.append('/');
            }
        }

        builder.append(' ');
        builder.append(sideToMove == Colour.WHITE ? 'w' : 'b');
        builder.append(' ');
        builder.append(CastlingRights.toFen(castlingRights));
        builder.append(' ');
        builder.append(enPassantSquare == Square.NONE
                ? "-"
                : Square.format(enPassantSquare));
        builder.append(' ');
        builder.append(halfmoveClock);
        builder.append(' ');
        builder.append(fullmoveNumber);

        return builder.toString();
    }
}
