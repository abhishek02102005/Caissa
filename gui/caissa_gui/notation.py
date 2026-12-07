"""Lightweight notation helpers for the GUI.

This is GUI notation, not engine logic. The Java engine remains the source of
truth for legal moves and game state.
"""

from __future__ import annotations

from dataclasses import dataclass

from caissa_gui.board_model import BoardModel


PIECE_NAMES = {
    "p": "",
    "n": "N",
    "b": "B",
    "r": "R",
    "q": "Q",
    "k": "K",
}

PIECE_VALUES = {
    "p": 1,
    "n": 3,
    "b": 3,
    "r": 5,
    "q": 9,
    "k": 0,
}


@dataclass(frozen=True)
class MoveRecord:
    number: int
    side: str
    move: str
    notation: str
    captured_piece: str | None = None
    gives_check: bool = False
    gives_mate: bool = False


def captured_piece_for_move(board: BoardModel, move: str) -> str | None:
    """Return the captured piece, if any, before the move is applied."""

    source = BoardModel.square_index(move[:2])
    target = BoardModel.square_index(move[2:4])
    piece = board.piece_at(source)

    if piece is None:
        return None

    target_piece = board.piece_at(target)

    if target_piece is not None:
        return target_piece

    # En passant capture: pawn moves diagonally to an empty target square.
    if piece.lower() == "p" and source % 8 != target % 8:
        captured_square = target - 8 if piece.isupper() else target + 8
        return board.piece_at(captured_square)

    return None


def move_to_simple_san(
    board: BoardModel,
    move: str,
    gives_check: bool = False,
    gives_mate: bool = False,
) -> str:
    """Convert a legal UCI move to readable SAN-like notation.

    This intentionally avoids full disambiguation. It is enough for the GUI
    move list and basic PGN export until full SAN generation is added.
    """

    source_name = move[:2]
    target_name = move[2:4]
    promotion = move[4].lower() if len(move) == 5 else None

    source = BoardModel.square_index(source_name)
    target = BoardModel.square_index(target_name)
    piece = board.piece_at(source)

    if piece is None:
        return move

    if piece.lower() == "k" and abs((target % 8) - (source % 8)) == 2:
        text = "O-O" if target_name[0] == "g" else "O-O-O"
    else:
        captured = captured_piece_for_move(board, move)
        is_capture = captured is not None
        piece_letter = PIECE_NAMES[piece.lower()]

        if piece.lower() == "p":
            if is_capture:
                text = source_name[0] + "x" + target_name
            else:
                text = target_name
        else:
            text = piece_letter
            if is_capture:
                text += "x"
            text += target_name

        if promotion is not None:
            text += "=" + PIECE_NAMES[promotion]

    if gives_mate:
        text += "#"
    elif gives_check:
        text += "+"

    return text


def format_move_list(records: list[MoveRecord]) -> list[str]:
    rows: list[str] = []

    for index in range(0, len(records), 2):
        white = records[index]
        black = records[index + 1] if index + 1 < len(records) else None

        if black is None:
            rows.append(f"{white.number}. {white.notation}")
        else:
            rows.append(f"{white.number}. {white.notation}    {black.notation}")

    return rows


def material_summary(captured: list[str]) -> tuple[str, str, int]:
    """Return captured-by-white text, captured-by-black text and material diff.

    Positive diff means White has captured more material.
    """

    by_white: list[str] = []
    by_black: list[str] = []
    diff = 0

    for piece in captured:
        if piece.islower():
            by_white.append(piece.upper())
            diff += PIECE_VALUES[piece.lower()]
        else:
            by_black.append(piece)
            diff -= PIECE_VALUES[piece.lower()]

    return "".join(by_white), "".join(by_black), diff


def export_pgn(
    records: list[MoveRecord],
    result: str = "*",
    white: str = "Human",
    black: str = "Caissa",
) -> str:
    headers = [
        '[Event "Caissa Local Game"]',
        '[Site "Local"]',
        '[White "' + white.replace('"', "'") + '"]',
        '[Black "' + black.replace('"', "'") + '"]',
        '[Result "' + result + '"]',
    ]

    tokens: list[str] = []

    for index, record in enumerate(records):
        if record.side == "w":
            tokens.append(f"{record.number}.")
            tokens.append(record.notation)
        else:
            if index == 0:
                tokens.append(f"{record.number}...")
            tokens.append(record.notation)

    tokens.append(result)

    return "\n".join(headers) + "\n\n" + " ".join(tokens) + "\n"
