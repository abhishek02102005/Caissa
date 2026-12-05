from __future__ import annotations

from caissa_gui.move_selection import choose_legal_move


def test_chooses_matching_legal_move() -> None:
    assert choose_legal_move(["e2e4", "g1f3"], "e2", "e4") == "e2e4"


def test_returns_none_for_illegal_click_pair() -> None:
    assert choose_legal_move(["e2e4"], "e2", "e5") is None


def test_prefers_queen_promotion() -> None:
    legal = ["a7a8n", "a7a8b", "a7a8r", "a7a8q"]
    assert choose_legal_move(legal, "a7", "a8") == "a7a8q"


def test_can_choose_non_queen_promotion() -> None:
    legal = ["a7a8n", "a7a8b", "a7a8r", "a7a8q"]
    assert choose_legal_move(legal, "a7", "a8", promotion="n") == "a7a8n"
