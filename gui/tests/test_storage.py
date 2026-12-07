from __future__ import annotations

from pathlib import Path

from caissa_gui.storage import GameStore, NewGameRecord


def sample_game(result: str = "1-0") -> NewGameRecord:
    return NewGameRecord(
        white="Human",
        black="Caissa",
        result=result,
        moves="e2e4 e7e5 g1f3",
        pgn='[Event "Caissa Local Game"]\n\n1. e4 e5 2. Nf3 1-0\n',
        time_control="3+2 blitz",
    )


def test_store_creates_database(tmp_path: Path) -> None:
    db_path = tmp_path / "caissa.db"
    GameStore(db_path)

    assert db_path.exists()


def test_save_and_load_game(tmp_path: Path) -> None:
    store = GameStore(tmp_path / "caissa.db")
    game_id = store.save_game(sample_game())

    loaded = store.get_game(game_id)

    assert loaded is not None
    assert loaded.id == game_id
    assert loaded.white == "Human"
    assert loaded.black == "Caissa"
    assert loaded.result == "1-0"
    assert loaded.moves == "e2e4 e7e5 g1f3"
    assert "1. e4 e5" in loaded.pgn
    assert loaded.time_control == "3+2 blitz"


def test_recent_games_newest_first(tmp_path: Path) -> None:
    store = GameStore(tmp_path / "caissa.db")
    first = store.save_game(sample_game("1-0"))
    second = store.save_game(sample_game("0-1"))

    recent = store.recent_games(limit=2)

    assert [game.id for game in recent] == [second, first]
    assert recent[0].result == "0-1"


def test_recent_games_limit_must_be_positive(tmp_path: Path) -> None:
    store = GameStore(tmp_path / "caissa.db")

    try:
        store.recent_games(limit=0)
    except ValueError as error:
        assert "limit" in str(error)
    else:
        raise AssertionError("Expected ValueError")


def test_delete_game(tmp_path: Path) -> None:
    store = GameStore(tmp_path / "caissa.db")
    game_id = store.save_game(sample_game())

    assert store.delete_game(game_id) is True
    assert store.get_game(game_id) is None
    assert store.delete_game(game_id) is False


def test_clear_games(tmp_path: Path) -> None:
    store = GameStore(tmp_path / "caissa.db")
    store.save_game(sample_game())
    store.save_game(sample_game())

    store.clear()

    assert store.recent_games() == []
