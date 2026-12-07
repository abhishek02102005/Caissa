"""SQLite storage for local Caissa game history."""

from __future__ import annotations

import sqlite3
from dataclasses import dataclass
from datetime import UTC, datetime
from pathlib import Path


DEFAULT_DB_PATH = Path(__file__).resolve().parents[1] / "data" / "caissa.db"


@dataclass(frozen=True)
class GameRecord:
    id: int
    created_at: str
    white: str
    black: str
    result: str
    moves: str
    pgn: str
    time_control: str


@dataclass(frozen=True)
class NewGameRecord:
    white: str
    black: str
    result: str
    moves: str
    pgn: str
    time_control: str


class GameStore:
    """Small SQLite wrapper for saved games."""

    def __init__(self, db_path: Path | str = DEFAULT_DB_PATH) -> None:
        self.db_path = Path(db_path)
        self.db_path.parent.mkdir(parents=True, exist_ok=True)
        self._initialise()

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self.db_path)
        connection.row_factory = sqlite3.Row
        return connection

    def _initialise(self) -> None:
        with self._connect() as connection:
            connection.execute(
                """
                CREATE TABLE IF NOT EXISTS games (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    created_at TEXT NOT NULL,
                    white TEXT NOT NULL,
                    black TEXT NOT NULL,
                    result TEXT NOT NULL,
                    moves TEXT NOT NULL,
                    pgn TEXT NOT NULL,
                    time_control TEXT NOT NULL
                )
                """
            )
            connection.execute(
                """
                CREATE INDEX IF NOT EXISTS idx_games_created_at
                ON games(created_at DESC)
                """
            )

    def save_game(self, record: NewGameRecord) -> int:
        created_at = datetime.now(UTC).isoformat(timespec="seconds")

        with self._connect() as connection:
            cursor = connection.execute(
                """
                INSERT INTO games (
                    created_at, white, black, result, moves, pgn, time_control
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    created_at,
                    record.white,
                    record.black,
                    record.result,
                    record.moves,
                    record.pgn,
                    record.time_control,
                ),
            )
            return int(cursor.lastrowid)

    def recent_games(self, limit: int = 20) -> list[GameRecord]:
        if limit <= 0:
            raise ValueError("limit must be positive")

        with self._connect() as connection:
            rows = connection.execute(
                """
                SELECT id, created_at, white, black, result, moves, pgn, time_control
                FROM games
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """,
                (limit,),
            ).fetchall()

        return [self._row_to_record(row) for row in rows]

    def get_game(self, game_id: int) -> GameRecord | None:
        with self._connect() as connection:
            row = connection.execute(
                """
                SELECT id, created_at, white, black, result, moves, pgn, time_control
                FROM games
                WHERE id = ?
                """,
                (game_id,),
            ).fetchone()

        if row is None:
            return None

        return self._row_to_record(row)

    def delete_game(self, game_id: int) -> bool:
        with self._connect() as connection:
            cursor = connection.execute("DELETE FROM games WHERE id = ?", (game_id,))
            return cursor.rowcount > 0

    def clear(self) -> None:
        with self._connect() as connection:
            connection.execute("DELETE FROM games")

    @staticmethod
    def _row_to_record(row: sqlite3.Row) -> GameRecord:
        return GameRecord(
            id=int(row["id"]),
            created_at=str(row["created_at"]),
            white=str(row["white"]),
            black=str(row["black"]),
            result=str(row["result"]),
            moves=str(row["moves"]),
            pgn=str(row["pgn"]),
            time_control=str(row["time_control"]),
        )
