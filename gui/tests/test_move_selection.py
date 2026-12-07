from __future__ import annotations

from caissa_gui.move_selection import (
    choose_legal_move,
    matching_legal_moves,
    needs_promotion_choice,
)


def test_chooses_matching_legal_move() -> None:
    assert choose_legal_move(["e2e4", "g1f3"], "e2", "e4") == "e2e4"


def test_returns_none_for_illegal_click_pair() -> None:
    assert choose_legal_move(["e2e4"], "e2", "e5") is None


def test_matching_legal_moves_returns_all_promotions() -> None:
    legal = ["a7a8n", "a7a8b", "a7a8r", "a7a8q", "h2h4"]

    assert matching_legal_moves(legal, "a7", "a8") == [
        "a7a8n",
        "a7a8b",
        "a7a8r",
        "a7a8q",
    ]


def test_detects_promotion_choice() -> None:
    legal = ["a7a8n", "a7a8b", "a7a8r", "a7a8q"]
    assert needs_promotion_choice(legal, "a7", "a8") is True


def test_non_promotion_does_not_need_choice() -> None:
    assert needs_promotion_choice(["e2e4"], "e2", "e4") is False


def test_prefers_queen_promotion() -> None:
    legal = ["a7a8n", "a7a8b", "a7a8r", "a7a8q"]
    assert choose_legal_move(legal, "a7", "a8") == "a7a8q"


def test_can_choose_non_queen_promotion() -> None:
    legal = ["a7a8n", "a7a8b", "a7a8r", "a7a8q"]
    assert choose_legal_move(legal, "a7", "a8", promotion="n") == "a7a8n"
