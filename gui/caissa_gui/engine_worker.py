"""Qt workers that run blocking engine work away from the UI thread."""

from __future__ import annotations

from PySide6.QtCore import QThread, Signal

from caissa_gui.engine import UciEngine


class EngineSearchThread(QThread):
    """Searches one position and emits the best move."""

    best_move = Signal(str)
    failed = Signal(str)

    def __init__(
        self,
        engine: UciEngine,
        moves: list[str],
        movetime_ms: int | None = None,
        white_time_ms: int | None = None,
        black_time_ms: int | None = None,
        increment_ms: int = 0,
        parent=None,
    ) -> None:
        super().__init__(parent)
        self._engine = engine
        self._moves = list(moves)
        self._movetime_ms = movetime_ms
        self._white_time_ms = white_time_ms
        self._black_time_ms = black_time_ms
        self._increment_ms = increment_ms

    def run(self) -> None:
        try:
            self._engine.set_position(moves=self._moves)

            if self._white_time_ms is not None and self._black_time_ms is not None:
                best, _info = self._engine.search(
                    white_time_ms=self._white_time_ms,
                    black_time_ms=self._black_time_ms,
                    white_increment_ms=self._increment_ms,
                    black_increment_ms=self._increment_ms,
                )
            else:
                best, _info = self._engine.search(
                    movetime_ms=self._movetime_ms or 1000
                )

            self.best_move.emit(best)
        except Exception as error:  # noqa: BLE001 - shown to the user
            self.failed.emit(str(error))
