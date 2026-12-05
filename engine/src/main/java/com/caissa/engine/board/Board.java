package com.caissa.engine.board;

/**
 * Full board state with piece placement, side to move, castling rights,
 * en passant target, and move clocks. Stage 1B holds state plus FEN only;
 * make/unmake and move generation arrive in later checkpoints.
 */
public final class Board {
    public static final String START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private final int[] pieces = new int[64];
    private final long[] pieceBitboards = new long[15];
    private final long[] colourBitboards = new long[2];

    private int sideToMove;
    private int castlingRights;
    private int enPassantSquare;
    private int halfmoveClock;
    private int fullmoveNumber;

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
        return board;
    }

    private void parsePlacement(String placement) {
        String[] ranks = placement.split("/");
        if (ranks.length != 8) {
            throw new IllegalArgumentException(
                    "Placement must contain eight ranks: " + placement);
        }

        for (int i = 0; i < 64; i++) {
            pieces[i] = Piece.EMPTY;
        }

        for (int rankIndex = 0; rankIndex < 8; rankIndex++) {
            String rankText = ranks[rankIndex];
            int rank = 7 - rankIndex;
            int file = 0;

            for (int c = 0; c < rankText.length(); c++) {
                char symbol = rankText.charAt(c);

                if (symbol >= '1' && symbol <= '8') {
                    file += symbol - '0';
                } else {
                    if (file > 7) {
                        throw new IllegalArgumentException(
                                "Rank overflows: " + rankText);
                    }
                    int piece = Piece.fromFenChar(symbol);
                    placePiece(piece, Square.of(file, rank));
                    file++;
                }
            }

            if (file != 8) {
                throw new IllegalArgumentException(
                        "Rank does not fill eight files: " + rankText);
            }
        }
    }

    private void placePiece(int piece, int square) {
        pieces[square] = piece;
        pieceBitboards[piece] = Bitboard.set(pieceBitboards[piece], square);
        int colour = Piece.colourOf(piece);
        colourBitboards[colour] = Bitboard.set(colourBitboards[colour], square);
    }

    private static int parseSide(String field) {
        return switch (field) {
            case "w" -> Colour.WHITE;
            case "b" -> Colour.BLACK;
            default -> throw new IllegalArgumentException(
                    "Invalid side to move: " + field);
        };
    }

    private static int parseEnPassant(String field, int sideToMove) {
        if (field.equals("-")) {
            return Square.NONE;
        }

        int square = Square.parse(field);
        int rank = Square.rankOf(square);
        int expectedRank = sideToMove == Colour.WHITE ? 5 : 2;

        if (rank != expectedRank) {
            throw new IllegalArgumentException(
                    "En passant square inconsistent with side to move: " + field);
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
            throw new IllegalArgumentException("White must have exactly one king");
        }
        if (Bitboard.count(pieceBitboards[Piece.BLACK_KING]) != 1) {
            throw new IllegalArgumentException("Black must have exactly one king");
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
        requireCastlingPieces(CastlingRights.WHITE_KING_SIDE,
                Piece.WHITE_KING, Square.E1, Piece.WHITE_ROOK, Square.H1, 'K');
        requireCastlingPieces(CastlingRights.WHITE_QUEEN_SIDE,
                Piece.WHITE_KING, Square.E1, Piece.WHITE_ROOK, Square.A1, 'Q');
        requireCastlingPieces(CastlingRights.BLACK_KING_SIDE,
                Piece.BLACK_KING, Square.E8, Piece.BLACK_ROOK, Square.H8, 'k');
        requireCastlingPieces(CastlingRights.BLACK_QUEEN_SIDE,
                Piece.BLACK_KING, Square.E8, Piece.BLACK_ROOK, Square.A8, 'q');
    }

    private void requireCastlingPieces(int flag, int king, int kingSquare,
                                       int rook, int rookSquare, char symbol) {
        if (CastlingRights.has(castlingRights, flag)
                && (pieces[kingSquare] != king || pieces[rookSquare] != rook)) {
            throw new IllegalArgumentException(
                    "Castling right '" + symbol + "' requires king on "
                    + Square.format(kingSquare) + " and rook on "
                    + Square.format(rookSquare));
        }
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
        return colourBitboards[Colour.WHITE] | colourBitboards[Colour.BLACK];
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
