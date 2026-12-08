"""Persistent local GUI settings."""

from __future__ import annotations

import json
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any


DEFAULT_SETTINGS_PATH = Path(__file__).resolve().parents[1] / "data" / "settings.json"


@dataclass(frozen=True)
class GuiSettings:
    time_control_label: str = "Unlimited"
    engine_movetime_ms: int = 1000
    board_flipped: bool = False
    theme: str = "classic"
    engine_elo: int | None = None


VALID_ENGINE_MOVETIMES = {500, 1000, 2000}
VALID_THEMES = {"classic", "blue", "wood"}
VALID_ENGINE_ELOS = {600, 1000, 1400, 1800, 2200, None}


class SettingsStore:
    def __init__(self, path: Path | str = DEFAULT_SETTINGS_PATH) -> None:
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True)

    def load(self) -> GuiSettings:
        if not self.path.exists():
            return GuiSettings()

        try:
            data = json.loads(self.path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            return GuiSettings()

        if not isinstance(data, dict):
            return GuiSettings()

        return self._from_dict(data)

    def save(self, settings: GuiSettings) -> None:
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.path.write_text(
            json.dumps(asdict(settings), indent=2, sort_keys=True),
            encoding="utf-8",
        )

    def update(self, **changes: Any) -> GuiSettings:
        current = asdict(self.load())
        current.update(changes)
        updated = self._from_dict(current)
        self.save(updated)
        return updated

    @staticmethod
    def _from_dict(data: dict[str, Any]) -> GuiSettings:
        time_control_label = data.get("time_control_label", "Unlimited")
        if not isinstance(time_control_label, str) or not time_control_label:
            time_control_label = "Unlimited"

        engine_movetime_ms = data.get("engine_movetime_ms", 1000)
        if engine_movetime_ms not in VALID_ENGINE_MOVETIMES:
            engine_movetime_ms = 1000

        board_flipped = data.get("board_flipped", False)
        if not isinstance(board_flipped, bool):
            board_flipped = False

        theme = data.get("theme", "classic")
        if theme not in VALID_THEMES:
            theme = "classic"

        engine_elo = data.get("engine_elo")
        if engine_elo not in VALID_ENGINE_ELOS:
            engine_elo = None

        return GuiSettings(
            time_control_label=time_control_label,
            engine_movetime_ms=int(engine_movetime_ms),
            board_flipped=board_flipped,
            theme=str(theme),
            engine_elo=engine_elo,
        )
