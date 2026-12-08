from __future__ import annotations

from pathlib import Path

from caissa_gui.settings_store import GuiSettings, SettingsStore


def test_missing_settings_returns_defaults(tmp_path: Path) -> None:
    store = SettingsStore(tmp_path / "settings.json")

    settings = store.load()

    assert settings == GuiSettings()


def test_save_and_load_settings(tmp_path: Path) -> None:
    store = SettingsStore(tmp_path / "settings.json")
    original = GuiSettings(
        time_control_label="3+2 blitz",
        engine_movetime_ms=2000,
        board_flipped=True,
        theme="blue",
    )

    store.save(original)
    loaded = store.load()

    assert loaded == original


def test_update_merges_changes(tmp_path: Path) -> None:
    store = SettingsStore(tmp_path / "settings.json")
    store.save(GuiSettings())

    updated = store.update(board_flipped=True, engine_movetime_ms=500)

    assert updated.board_flipped is True
    assert updated.engine_movetime_ms == 500
    assert updated.time_control_label == "Unlimited"


def test_invalid_json_returns_defaults(tmp_path: Path) -> None:
    path = tmp_path / "settings.json"
    path.write_text("{bad json", encoding="utf-8")

    assert SettingsStore(path).load() == GuiSettings()


def test_invalid_values_are_sanitised(tmp_path: Path) -> None:
    path = tmp_path / "settings.json"
    path.write_text(
        """
        {
          "time_control_label": "",
          "engine_movetime_ms": 123,
          "board_flipped": "yes",
          "theme": "neon"
        }
        """,
        encoding="utf-8",
    )

    settings = SettingsStore(path).load()

    assert settings == GuiSettings()


def test_engine_elo_is_persisted(tmp_path: Path) -> None:
    store = SettingsStore(tmp_path / "settings.json")
    settings = GuiSettings(engine_elo=1400)

    store.save(settings)

    assert store.load().engine_elo == 1400


def test_invalid_engine_elo_uses_full_strength(tmp_path: Path) -> None:
    path = tmp_path / "settings.json"
    path.write_text('{"engine_elo": 1234}', encoding="utf-8")

    assert SettingsStore(path).load().engine_elo is None
