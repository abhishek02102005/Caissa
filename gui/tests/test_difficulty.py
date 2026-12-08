from __future__ import annotations

from caissa_gui.difficulty import DIFFICULTIES, difficulty_for_elo


def test_difficulties_cover_beginner_to_full_strength() -> None:
    assert DIFFICULTIES[0].elo == 600
    assert DIFFICULTIES[-1].elo is None
    assert DIFFICULTIES[-1].limited is False


def test_limited_difficulty_has_elo() -> None:
    difficulty = difficulty_for_elo(1400)

    assert difficulty.label == "Club · 1400 Elo"
    assert difficulty.limited is True


def test_unknown_elo_falls_back_to_full_strength() -> None:
    assert difficulty_for_elo(1234).elo is None
