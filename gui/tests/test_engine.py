"""Integration tests that drive the real Caissa engine JAR."""

from __future__ import annotations

import shutil

import pytest

from caissa_gui.engine import EngineError, UciEngine
from caissa_gui.engine_locator import find_engine_jar


pytestmark = pytest.mark.skipif(
    shutil.which("java") is None,
    reason="Java runtime not available",
)


@pytest.fixture(scope="module")
def jar_path() -> str:
    try:
        return str(find_engine_jar())
    except FileNotFoundError as error:
        pytest.skip(str(error))


@pytest.fixture()
def engine(jar_path: str):
    client = UciEngine(jar_path)
    client.start()
    try:
        yield client
    finally:
        client.close()


def test_handshake_and_ready(engine: UciEngine) -> None:
    engine.is_ready()


def test_startpos_has_twenty_legal_moves(engine: UciEngine) -> None:
    engine.new_game()
    engine.set_position()
    moves = engine.legal_moves()
    assert len(moves) == 20
    assert "e2e4" in moves


def test_status_reports_ongoing_from_start(engine: UciEngine) -> None:
    engine.new_game()
    engine.set_position()
    state, in_check = engine.status()
    assert state == "ongoing"
    assert in_check is False


def test_scholars_mate_is_checkmate(engine: UciEngine) -> None:
    engine.new_game()
    engine.set_position(
        moves=["e2e4", "e7e5", "f1c4", "b8c6", "d1h5", "g8f6", "h5f7"]
    )
    state, in_check = engine.status()
    assert state == "checkmate"
    assert in_check is True


def test_search_returns_legal_best_move(engine: UciEngine) -> None:
    engine.new_game()
    engine.set_position()
    best, info = engine.search(movetime_ms=500)
    assert len(best) in (4, 5)
    assert info is not None
    assert info.depth >= 1


def test_limited_strength_still_returns_move(engine: UciEngine) -> None:
    engine.new_game()
    engine.set_option("UCI_LimitStrength", "true")
    engine.set_option("UCI_Elo", 800)
    engine.set_position()
    best, _info = engine.search(movetime_ms=500)
    assert len(best) in (4, 5)


def test_missing_jar_raises() -> None:
    with pytest.raises(EngineError):
        UciEngine("does-not-exist.jar")


def test_search_accepts_clock_limits(engine: UciEngine) -> None:
    engine.new_game()
    engine.set_position()
    best, info = engine.search(
        white_time_ms=10_000,
        black_time_ms=10_000,
        white_increment_ms=1_000,
        black_increment_ms=1_000,
        moves_to_go=20,
    )

    assert len(best) in (4, 5)
    assert info is not None
    assert info.depth >= 1
