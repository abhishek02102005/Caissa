from __future__ import annotations

from caissa_gui.board_model import BoardModel
from caissa_gui.san import parse_pgn_moves, to_san


def test_pawn_and_piece_moves() -> None:
    board = BoardModel()
    assert to_san(board, "e2e4") == "e4"
    assert to_san(board, "g1f3") == "Nf3"


def test_capture_and_pawn_capture() -> None:
    board = BoardModel()
    board.apply_uci_move("e2e4")
    board.apply_uci_move("d7d5")
    assert to_san(board, "e4d5") == "exd5"


def test_castling_both_sides() -> None:
    board = BoardModel("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
    assert to_san(board, "e1g1") == "O-O"
    assert to_san(board, "e1c1") == "O-O-O"


def test_promotion() -> None:
    board = BoardModel("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
    assert to_san(board, "a7a8q") == "a8=Q"


def test_knight_file_disambiguation() -> None:
    board = BoardModel("4k3/8/8/8/8/5N1N/8/4K3 w - - 0 1")
    # Both knights on f3 and h3 can reach g1; files differ.
    assert to_san(board, "f3g1") == "Nfg1"
    assert to_san(board, "h3g1") == "Nhg1"


def test_rook_rank_disambiguation() -> None:
    board = BoardModel("4k3/8/8/8/8/8/R6R/4K3 w - - 0 1")
    assert to_san(board, "a2d2") == "Rad2"


def test_check_and_mate_suffix() -> None:
    board = BoardModel()
    assert to_san(board, "e2e4", gives_check=True) == "e4+"
    assert to_san(board, "e2e4", gives_mate=True) == "e4#"


def test_parse_pgn_moves() -> None:
    pgn = (
        '[Event "Test"]\n'
        '[Result "1-0"]\n\n'
        "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 1-0\n"
    )
    assert parse_pgn_moves(pgn) == ["e4", "e5", "Nf3", "Nc6", "Bb5", "a6"]


def test_parse_pgn_strips_comments() -> None:
    pgn = "1. e4 {good} e5 2. Nf3 {develops} Nc6 *"
    assert parse_pgn_moves(pgn) == ["e4", "e5", "Nf3", "Nc6"]
