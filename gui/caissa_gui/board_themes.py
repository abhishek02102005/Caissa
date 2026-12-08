"""Board colour themes."""

from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class BoardTheme:
    key: str
    label: str
    light: str
    dark: str
    selected: str
    legal_dot: str
    capture_ring: str
    last_move: str
    coordinate_light: str
    coordinate_dark: str


BOARD_THEMES = {
    "classic": BoardTheme(
        key="classic",
        label="Classic green",
        light="#EEEED2",
        dark="#769656",
        selected="#F6D365",
        legal_dot="#2F4858",
        capture_ring="#C0392B",
        last_move="#F7EC7D",
        coordinate_light="#769656",
        coordinate_dark="#EEEED2",
    ),
    "blue": BoardTheme(
        key="blue",
        label="Blue steel",
        light="#DCE6F2",
        dark="#5B7FA6",
        selected="#FFD166",
        legal_dot="#213547",
        capture_ring="#E63946",
        last_move="#BDE0FE",
        coordinate_light="#5B7FA6",
        coordinate_dark="#DCE6F2",
    ),
    "wood": BoardTheme(
        key="wood",
        label="Warm wood",
        light="#F1D9B5",
        dark="#B9824A",
        selected="#FFE08A",
        legal_dot="#4B2E18",
        capture_ring="#B00020",
        last_move="#F5C16C",
        coordinate_light="#8A572A",
        coordinate_dark="#F7E5C7",
    ),
}


def theme_by_key(key: str) -> BoardTheme:
    return BOARD_THEMES.get(key, BOARD_THEMES["classic"])
