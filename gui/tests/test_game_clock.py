from __future__ import annotations

import pytest

from caissa_gui.game_clock import GameClock, format_clock


def test_clock_starts_with_equal_time() -> None:
    clock = GameClock(60_000)
    snapshot = clock.snapshot(0.0)

    assert snapshot.white_ms == 60_000
    assert snapshot.black_ms == 60_000
    assert snapshot.running is False


def test_active_side_counts_down() -> None:
    clock = GameClock(60_000)
    clock.start("w", 10.0)

    snapshot = clock.snapshot(12.5)

    assert snapshot.white_ms == 57_500
    assert snapshot.black_ms == 60_000


def test_switches_side_after_move() -> None:
    clock = GameClock(60_000)
    clock.start("w", 0.0)
    clock.switch_after_move(3.0)

    snapshot = clock.snapshot(5.0)

    assert snapshot.white_ms == 57_000
    assert snapshot.black_ms == 58_000
    assert snapshot.active_side == "b"


def test_increment_is_added_after_move() -> None:
    clock = GameClock(60_000, increment_ms=2_000)
    clock.start("w", 0.0)
    clock.switch_after_move(5.0)

    snapshot = clock.snapshot(5.0)

    assert snapshot.white_ms == 57_000
    assert snapshot.black_ms == 60_000


def test_timeout_flags_active_side() -> None:
    clock = GameClock(1_000)
    clock.start("b", 0.0)

    snapshot = clock.update(1.2)

    assert snapshot.black_ms == 0
    assert snapshot.flagged_side == "b"
    assert snapshot.running is False


def test_pause_commits_elapsed_time() -> None:
    clock = GameClock(10_000)
    clock.start("w", 5.0)
    clock.pause(7.0)

    snapshot = clock.snapshot(20.0)

    assert snapshot.white_ms == 8_000
    assert snapshot.running is False


def test_reset_restores_clock() -> None:
    clock = GameClock(10_000)
    clock.start("w", 0.0)
    clock.update(4.0)
    clock.reset()

    snapshot = clock.snapshot(100.0)

    assert snapshot.white_ms == 10_000
    assert snapshot.black_ms == 10_000
    assert snapshot.flagged_side is None


def test_invalid_values_are_rejected() -> None:
    with pytest.raises(ValueError):
        GameClock(0)

    with pytest.raises(ValueError):
        GameClock(10_000, increment_ms=-1)


@pytest.mark.parametrize(
    ("milliseconds", "expected"),
    [
        (600_000, "10:00"),
        (65_000, "1:05"),
        (19_900, "0:19.9"),
        (1_200, "0:01.2"),
        (0, "0:00.0"),
    ],
)
def test_clock_format(milliseconds: int, expected: str) -> None:
    assert format_clock(milliseconds) == expected
