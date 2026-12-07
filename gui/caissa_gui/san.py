"""Full SAN generation and PGN parsing for the GUI.

The Java engine remains authoritative for legality during play. These helpers
only format and parse notation for the move list, PGN export and PGN import.
"""

from __future__ import annotations

import re

from caissa_gui.board_model import BoardModel


KNIGHT_DELTAS = ((1, 2), (2, 1), (2, -1), (1, -2), (-1, -2), (-2, -1), (-2, 1), (-1, 2))
KING_DELTAS = ((1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1))
BISHOP_DIRS = ((1, 1), (1, -1), (-1, 1), (-1, -1))
ROOK_DIRS = ((1, 0), (-1, 0), (0, 1), (0, -1))

PIECE_LETTERS = {"n": "N", "b": "B", "r": "R", "q": "Q", "k": "K"}


def _file_of(square: int) -> int:
    return square % 8


def _rank_of(square: int) -> int:
    return square // 8


def _on_board(file_index: int, rank_index: int) -> bool:
    return 0 <= file_index < 8 and 0 <= rank_index < 8


def _square(file_index: int, rank_index: int) -> int:
    return rank_index * 8 + file_index


def _sliders(board: BoardModel, target: int, directions) -> list[int]:
    found: list[int] = []
    tf, tr = _file_of(target), _rank_of(target)

    for df, dr in directions:
        file_index, rank_index = tf + df, tr + dr
        while _on_board(file_index, rank_index):
            square = _square(file_index, rank_index)
            piece = board.piece_at(square)
            if piece is not None:
                found.append(square)
                break
            file_index += df
            rank_index += dr

    return found


def _candidates_for(board: BoardModel, piece_type: str, target: int) -> list[int]:
    """All same-colour pieces of this type that attack the target square."""

    side = board.side_to_move
    result: list[int] = []

    def own(square: int) -> str | None:
        piece = board.piece_at(square)
        if piece is None:
            return None
        if side == "w" and piece.isupper() and piece.lower() == piece_type:
            return piece
        if side == "b" and piece.islower() and piece.lower() == piece_type:
            return piece
        return None

    tf, tr = _file_of(target), _rank_of(target)

    if piece_type == "n":
        for df, dr in KNIGHT_DELTAS:
            file_index, rank_index = tf + df, tr + dr
            if _on_board(file_index, rank_index):
                square = _square(file_index, rank_index)
                if own(square):
                    result.append(square)
    elif piece_type == "k":
        for df, dr in KING_DELTAS:
            file_index, rank_index = tf + df, tr + dr
            if _on_board(file_index, rank_index):
                square = _square(file_index, rank_index)
                if own(square):
                    result.append(square)
    elif piece_type == "b":
        result = [sq for sq in _sliders(board, target, BISHOP_DIRS) if own(sq)]
    elif piece_type == "r":
        result = [sq for sq in _sliders(board, target, ROOK_DIRS) if own(sq)]
    elif piece_type == "q":
        combined = _sliders(board, target, BISHOP_DIRS) + _sliders(board, target, ROOK_DIRS)
        result = [sq for sq in combined if own(sq)]

    return result


def _disambiguation(board: BoardModel, piece_type: str, source: int, target: int) -> str:
    candidates = _candidates_for(board, piece_type, target)
    others = [sq for sq in candidates if sq != source]

    if not others:
        return ""

    same_file = any(_file_of(sq) == _file_of(source) for sq in others)
    same_rank = any(_rank_of(sq) == _rank_of(source) for sq in others)
    source_name = BoardModel.square_name(source)

    if not same_file:
        return source_name[0]
    if not same_rank:
        return source_name[1]
    return source_name


def to_san(
    board: BoardModel,
    move: str,
    gives_check: bool = False,
    gives_mate: bool = False,
) -> str:
    """Full SAN including disambiguation, computed before the move is applied."""

    source = BoardModel.square_index(move[:2])
    target = BoardModel.square_index(move[2:4])
    target_name = move[2:4]
    promotion = move[4].lower() if len(move) == 5 else None
    piece = board.piece_at(source)

    if piece is None:
        return move

    piece_type = piece.lower()

    if piece_type == "k" and abs(_file_of(target) - _file_of(source)) == 2:
        text = "O-O" if _file_of(target) == 6 else "O-O-O"
    else:
        is_capture = board.piece_at(target) is not None
        if piece_type == "p" and _file_of(source) != _file_of(target) and not is_capture:
            is_capture = True  # en passant

        if piece_type == "p":
            if is_capture:
                text = BoardModel.square_name(source)[0] + "x" + target_name
            else:
                text = target_name
            if promotion is not None:
                text += "=" + PIECE_LETTERS[promotion]
        else:
            text = PIECE_LETTERS[piece_type]
            text += _disambiguation(board, piece_type, source, target)
            if is_capture:
                text += "x"
            text += target_name

    if gives_mate:
        text += "#"
    elif gives_check:
        text += "+"

    return text


_TAG = re.compile(r'\[(\w+)\s+"(.*)"\]')
_TOKEN = re.compile(r"[a-hKQRBNO][\w+#=\-]*")


def parse_pgn_moves(pgn_text: str) -> list[str]:
    """Return SAN move tokens from PGN text, ignoring headers and results."""

    lines = [
        line
        for line in pgn_text.splitlines()
        if not line.strip().startswith("[")
    ]
    body = " ".join(lines)
    body = re.sub(r"\{[^}]*\}", " ", body)
    body = re.sub(r"\d+\.(\.\.)?", " ", body)

    tokens: list[str] = []
    for token in body.split():
        if token in {"1-0", "0-1", "1/2-1/2", "*"}:
            continue
        if _TOKEN.fullmatch(token):
            tokens.append(token)

    return tokens
