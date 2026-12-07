from __future__ import annotations

from caissa_gui.board_model import BoardModel
from caissa_gui.notation import (
    MoveRecord,
    captured_piece_for_move,
    export_pgn,
    format_move_list,
    material_summary,
    move_to_simple_san,
)


def test_pawn_push_notation() -> None:
    board = BoardModel()
    assert move_to_simple_san(board, "e2e4") == "e4"


def test_piece_move_notation() -> None:
    board = BoardModel()
    assert move_to_simple_san(board, "g1f3") == "Nf3"


def test_capture_notation() -> None:
    board = BoardModel()
    board.apply_uci_move("e2e4")
    board.apply_uci_move("d7d5")

    assert captured_piece_for_move(board, "e4d5") == "p"
    assert move_to_simple_san(board, "e4d5") == "exd5"


def test_castling_notation() -> None:
    board = BoardModel("4k3/8/8/8/8/8/8/4K2R w K - 0 1")
    assert move_to_simple_san(board, "e1g1") == "O-O"


def test_promotion_notation() -> None:
    board = BoardModel("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
    assert move_to_simple_san(board, "a7a8q") == "a8=Q"


def test_check_and_mate_suffix() -> None:
    board = BoardModel()
    assert move_to_simple_san(board, "e2e4", gives_check=True) == "e4+"
    assert move_to_simple_san(board, "e2e4", gives_mate=True) == "e4#"


def test_format_move_list_pairs_white_and_black() -> None:
    records = [
        MoveRecord(1, "w", "e2e4", "e4"),
        MoveRecord(1, "b", "e7e5", "e5"),
        MoveRecord(2, "w", "g1f3", "Nf3"),
    ]

    assert format_move_list(records) == ["1. e4    e5", "2. Nf3"]


def test_material_summary() -> None:
    by_white, by_black, diff = material_summary(["p", "N", "q"])

    assert by_white == "PQ"
    assert by_black == "N"
    assert diff == 7


def test_export_pgn_contains_headers_and_moves() -> None:
    records = [
        MoveRecord(1, "w", "e2e4", "e4"),
        MoveRecord(1, "b", "e7e5", "e5"),
    ]

    pgn = export_pgn(records, result="*", white="Abhishek", black="Caissa")

    assert '[White "Abhishek"]' in pgn
    assert '[Black "Caissa"]' in pgn
    assert "1. e4 e5 *" in pgn
