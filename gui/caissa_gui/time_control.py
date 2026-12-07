"""Named chess time controls used by the GUI."""

from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class TimeControl:
    label: str
    initial_ms: int | None
    increment_ms: int

    @property
    def unlimited(self) -> bool:
        return self.initial_ms is None


TIME_CONTROLS = (
    TimeControl("Unlimited", None, 0),
    TimeControl("1+0 bullet", 60_000, 0),
    TimeControl("3+2 blitz", 180_000, 2_000),
    TimeControl("5+0 blitz", 300_000, 0),
    TimeControl("10+0 rapid", 600_000, 0),
    TimeControl("15+10 rapid", 900_000, 10_000),
)
