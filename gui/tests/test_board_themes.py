from __future__ import annotations

from caissa_gui.board_themes import BOARD_THEMES, theme_by_key


def test_known_themes_exist() -> None:
    assert {"classic", "blue", "wood"}.issubset(BOARD_THEMES)


def test_unknown_theme_falls_back_to_classic() -> None:
    assert theme_by_key("missing").key == "classic"


def test_theme_labels_are_human_readable() -> None:
    assert theme_by_key("blue").label == "Blue steel"
