"""GUI-side display model for a chess position.

The Java engine remains authoritative for legality. This model only stores
piece placement and applies engine-approved UCI moves for rendering.
"""

from __future__ import annotations

from dataclasses import dataclass


START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

VALID_PIECES = frozenset("PNBRQKpnbrqk")


@dataclass(frozen=True)
class AppliedMove:
    """Information required by the board widget to highlight a move."""

    source: int
    target: int
    promotion: str | None = None


class BoardModel:
    """Piece-placement model indexed from a1=0 through h8=63."""

    START_FEN = START_FEN

    def __init__(self, fen: str = START_FEN) -> None:
        self._squares: list[str | None] = [None] * 64
        self.side_to_move = "w"
        self.castling = "KQkq"
        self.en_passant = "-"
        self.halfmove_clock = 0
        self.fullmove_number = 1
        self.last_move: AppliedMove | None = None
        self.set_fen(fen)

    @property
    def squares(self) -> tuple[str | None, ...]:
        return tuple(self._squares)

    def piece_at(self, square: int | str) -> str | None:
        index = self.square_index(square) if isinstance(square, str) else square

        if not 0 <= index < 64:
            raise ValueError(f"Square index out of range: {index}")

        return self._squares[index]

    def set_fen(self, fen: str) -> None:
        fields = fen.strip().split()

        if len(fields) != 6:
            raise ValueError("FEN must contain exactly six fields")

        placement, side, castling, en_passant, halfmove, fullmove = fields

        if side not in ("w", "b"):
            raise ValueError("Invalid side to move")

        ranks = placement.split("/")

        if len(ranks) != 8:
            raise ValueError("FEN placement must contain eight ranks")

        squares: list[str | None] = [None] * 64

        for fen_rank, text in enumerate(ranks):
            board_rank = 7 - fen_rank
            file_index = 0

            for symbol in text:
                if symbol.isdigit():
                    empty_count = int(symbol)

                    if not 1 <= empty_count <= 8:
                        raise ValueError("Invalid empty-square count")

                    file_index += empty_count
                elif symbol in VALID_PIECES:
                    if file_index >= 8:
                        raise ValueError("Too many squares in FEN rank")

                    squares[board_rank * 8 + file_index] = symbol
                    file_index += 1
                else:
                    raise ValueError(f"Invalid FEN piece: {symbol}")

            if file_index != 8:
                raise ValueError("Each FEN rank must contain eight squares")

        try:
            parsed_halfmove = int(halfmove)
            parsed_fullmove = int(fullmove)
        except ValueError as error:
            raise ValueError("Invalid FEN move counters") from error

        if parsed_halfmove < 0 or parsed_fullmove < 1:
            raise ValueError("Invalid FEN move counters")

        self._squares = squares
        self.side_to_move = side
        self.castling = castling
        self.en_passant = en_passant
        self.halfmove_clock = parsed_halfmove
        self.fullmove_number = parsed_fullmove
        self.last_move = None

    def apply_uci_move(self, move: str) -> AppliedMove:
        """Apply an engine-approved UCI move to the display model."""

        if len(move) not in (4, 5):
            raise ValueError(f"Invalid UCI move: {move}")

        source = self.square_index(move[:2])
        target = self.square_index(move[2:4])
        promotion = move[4].lower() if len(move) == 5 else None

        if promotion is not None and promotion not in "qrbn":
            raise ValueError(f"Invalid promotion piece: {promotion}")

        piece = self._squares[source]

        if piece is None:
            raise ValueError(f"No piece on source square: {move[:2]}")

        moving_side = "w" if piece.isupper() else "b"

        if moving_side != self.side_to_move:
            raise ValueError("Moving piece does not match side to move")

        # En passant: a pawn moves diagonally onto the empty EP square.
        if (
            piece.lower() == "p"
            and source % 8 != target % 8
            and self._squares[target] is None
        ):
            captured = target - 8 if piece.isupper() else target + 8
            self._squares[captured] = None

        # Castling: move the rook with the king.
        if piece.lower() == "k" and abs((target % 8) - (source % 8)) == 2:
            rank = source // 8

            if target % 8 == 6:
                rook_source = rank * 8 + 7
                rook_target = rank * 8 + 5
            else:
                rook_source = rank * 8
                rook_target = rank * 8 + 3

            self._squares[rook_target] = self._squares[rook_source]
            self._squares[rook_source] = None

        is_capture = self._squares[target] is not None
        is_pawn_move = piece.lower() == "p"

        self._squares[source] = None

        if promotion is not None:
            piece = promotion.upper() if piece.isupper() else promotion

        self._squares[target] = piece

        if is_pawn_move or is_capture:
            self.halfmove_clock = 0
        else:
            self.halfmove_clock += 1

        if self.side_to_move == "b":
            self.fullmove_number += 1

        self.side_to_move = "b" if self.side_to_move == "w" else "w"
        self.en_passant = "-"

        applied = AppliedMove(source, target, promotion)
        self.last_move = applied
        return applied

    @staticmethod
    def square_index(name: str) -> int:
        if len(name) != 2:
            raise ValueError(f"Invalid square: {name}")

        file_char, rank_char = name

        if file_char not in "abcdefgh" or rank_char not in "12345678":
            raise ValueError(f"Invalid square: {name}")

        return (int(rank_char) - 1) * 8 + (ord(file_char) - ord("a"))

    @staticmethod
    def square_index_to_file(square: int) -> int:
        return square % 8

    @staticmethod
    def square_index_to_rank(square: int) -> int:
        return square // 8

    @staticmethod
    def square_name(index: int) -> str:
        if not 0 <= index < 64:
            raise ValueError(f"Square index out of range: {index}")

        return chr(ord("a") + index % 8) + str(index // 8 + 1)
