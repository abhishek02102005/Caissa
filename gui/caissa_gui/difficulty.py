"""Engine playing-strength presets."""

from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class Difficulty:
    label: str
    elo: int | None

    @property
    def limited(self) -> bool:
        return self.elo is not None


DIFFICULTIES = (
    Difficulty("Beginner · 600 Elo", 600),
    Difficulty("Casual · 1000 Elo", 1000),
    Difficulty("Club · 1400 Elo", 1400),
    Difficulty("Strong · 1800 Elo", 1800),
    Difficulty("Expert · 2200 Elo", 2200),
    Difficulty("Full strength", None),
)


def difficulty_for_elo(elo: int | None) -> Difficulty:
    for difficulty in DIFFICULTIES:
        if difficulty.elo == elo:
            return difficulty

    return DIFFICULTIES[-1]
