from __future__ import annotations

import pytest

from caissa_gui.board_model import BoardModel


def test_starting_position_piece_placement() -> None:
    board = BoardModel()

    assert board.piece_at("a1") == "R"
    assert board.piece_at("e1") == "K"
    assert board.piece_at("e2") == "P"
    assert board.piece_at("e4") is None
    assert board.piece_at("e7") == "p"
    assert board.piece_at("e8") == "k"


def test_square_name_and_index_round_trip() -> None:
    for index in range(64):
        assert BoardModel.square_index(BoardModel.square_name(index)) == index


def test_applies_normal_move() -> None:
    board = BoardModel()

    move = board.apply_uci_move("e2e4")

    assert BoardModel.square_name(move.source) == "e2"
    assert BoardModel.square_name(move.target) == "e4"
    assert board.piece_at("e2") is None
    assert board.piece_at("e4") == "P"
    assert board.side_to_move == "b"


def test_applies_capture() -> None:
    board = BoardModel()
    board.apply_uci_move("e2e4")
    board.apply_uci_move("d7d5")
    board.apply_uci_move("e4d5")

    assert board.piece_at("e4") is None
    assert board.piece_at("d5") == "P"


def test_applies_castling() -> None:
    board = BoardModel("4k3/8/8/8/8/8/8/4K2R w K - 0 1")
    board.apply_uci_move("e1g1")

    assert board.piece_at("g1") == "K"
    assert board.piece_at("f1") == "R"
    assert board.piece_at("e1") is None
    assert board.piece_at("h1") is None


def test_applies_en_passant() -> None:
    board = BoardModel("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2")
    board.apply_uci_move("e5d6")

    assert board.piece_at("d6") == "P"
    assert board.piece_at("d5") is None


def test_applies_promotion() -> None:
    board = BoardModel("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
    board.apply_uci_move("a7a8q")

    assert board.piece_at("a8") == "Q"


@pytest.mark.parametrize(
    "fen",
    [
        "",
        "8/8/8/8/8/8/8 w - - 0 1",
        "8/8/8/8/8/8/8/9 w - - 0 1",
        "8/8/8/8/8/8/8/8 x - - 0 1",
    ],
)
def test_rejects_invalid_fen(fen: str) -> None:
    with pytest.raises(ValueError):
        BoardModel(fen)


def test_rejects_move_from_empty_square() -> None:
    board = BoardModel()

    with pytest.raises(ValueError):
        board.apply_uci_move("e3e4")


def test_start_fen_is_exposed_on_class() -> None:
    assert BoardModel.START_FEN.startswith("rnbqkbnr/pppppppp/")
    assert BoardModel(BoardModel.START_FEN).piece_at("d1") == "Q"


def test_halfmove_clock_resets_on_capture_and_pawn_move() -> None:
    board = BoardModel("4k3/8/8/8/8/8/8/R3K2r w - - 5 1")
    board.apply_uci_move("a1a2")
    assert board.halfmove_clock == 6
    board.apply_uci_move("h1h2")
    assert board.halfmove_clock == 7
    board.apply_uci_move("a2h2")
    assert board.halfmove_clock == 0
