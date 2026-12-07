"""Deterministic two-player chess clock.

The GUI supplies monotonic timestamps. Keeping timing separate from Qt makes
the clock easy to test and prevents wall-clock changes from affecting games.
"""

from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class ClockSnapshot:
    white_ms: int
    black_ms: int
    active_side: str | None
    flagged_side: str | None
    running: bool


class GameClock:
    """Two-player countdown clock with Fischer increment."""

    def __init__(
        self,
        initial_ms: int,
        increment_ms: int = 0,
    ) -> None:
        if initial_ms <= 0:
            raise ValueError("Initial time must be positive")

        if increment_ms < 0:
            raise ValueError("Increment cannot be negative")

        self.initial_ms = initial_ms
        self.increment_ms = increment_ms

        self._white_ms = initial_ms
        self._black_ms = initial_ms
        self._active_side: str | None = None
        self._started_at: float | None = None
        self._flagged_side: str | None = None

    @property
    def running(self) -> bool:
        return self._active_side is not None and self._started_at is not None

    @property
    def active_side(self) -> str | None:
        return self._active_side

    @property
    def flagged_side(self) -> str | None:
        return self._flagged_side

    def reset(self) -> None:
        self._white_ms = self.initial_ms
        self._black_ms = self.initial_ms
        self._active_side = None
        self._started_at = None
        self._flagged_side = None

    def start(self, side: str, now: float) -> None:
        self._validate_side(side)

        if self._flagged_side is not None:
            return

        if self.running:
            raise RuntimeError("Clock is already running")

        self._active_side = side
        self._started_at = now

    def snapshot(self, now: float) -> ClockSnapshot:
        white = self._white_ms
        black = self._black_ms
        flagged = self._flagged_side

        if self.running:
            elapsed = self._elapsed_ms(now)

            if self._active_side == "w":
                white = max(0, white - elapsed)

                if white == 0:
                    flagged = "w"
            else:
                black = max(0, black - elapsed)

                if black == 0:
                    flagged = "b"

        return ClockSnapshot(
            white_ms=white,
            black_ms=black,
            active_side=self._active_side,
            flagged_side=flagged,
            running=self.running,
        )

    def update(self, now: float) -> ClockSnapshot:
        """Commit elapsed time and detect timeout."""

        if not self.running:
            return self.snapshot(now)

        elapsed = self._elapsed_ms(now)

        if self._active_side == "w":
            self._white_ms = max(0, self._white_ms - elapsed)

            if self._white_ms == 0:
                self._flagged_side = "w"
        else:
            self._black_ms = max(0, self._black_ms - elapsed)

            if self._black_ms == 0:
                self._flagged_side = "b"

        if self._flagged_side is not None:
            self._active_side = None
            self._started_at = None
        else:
            self._started_at = now

        return self.snapshot(now)

    def switch_after_move(self, now: float) -> None:
        """Charge the active side, add increment and start the opponent."""

        if not self.running:
            raise RuntimeError("Clock is not running")

        moving_side = self._active_side
        self.update(now)

        if self._flagged_side is not None:
            return

        assert moving_side is not None

        if moving_side == "w":
            self._white_ms += self.increment_ms
            self._active_side = "b"
        else:
            self._black_ms += self.increment_ms
            self._active_side = "w"

        self._started_at = now

    def pause(self, now: float) -> None:
        if not self.running:
            return

        self.update(now)

        if self._flagged_side is None:
            self._active_side = None
            self._started_at = None

    def remaining_ms(self, side: str, now: float) -> int:
        self._validate_side(side)
        snapshot = self.snapshot(now)
        return snapshot.white_ms if side == "w" else snapshot.black_ms

    def _elapsed_ms(self, now: float) -> int:
        assert self._started_at is not None

        if now < self._started_at:
            raise ValueError("Monotonic time moved backwards")

        return int((now - self._started_at) * 1000)

    @staticmethod
    def _validate_side(side: str) -> None:
        if side not in ("w", "b"):
            raise ValueError("Side must be 'w' or 'b'")


def format_clock(milliseconds: int) -> str:
    """Format milliseconds as M:SS or M:SS.t below 20 seconds."""

    milliseconds = max(0, milliseconds)
    total_seconds = milliseconds // 1000
    minutes, seconds = divmod(total_seconds, 60)

    if milliseconds < 20_000:
        tenths = (milliseconds % 1000) // 100
        return f"{minutes}:{seconds:02d}.{tenths}"

    return f"{minutes}:{seconds:02d}"
