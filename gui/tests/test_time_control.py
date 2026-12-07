from __future__ import annotations

from caissa_gui.time_control import TIME_CONTROLS


def test_time_controls_include_unlimited_and_common_presets() -> None:
    labels = [control.label for control in TIME_CONTROLS]

    assert "Unlimited" in labels
    assert "3+2 blitz" in labels
    assert "10+0 rapid" in labels


def test_unlimited_has_no_initial_time() -> None:
    unlimited = TIME_CONTROLS[0]

    assert unlimited.unlimited is True
    assert unlimited.initial_ms is None
