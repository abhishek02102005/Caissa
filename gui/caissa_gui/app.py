"""Caissa GUI entry point."""

from __future__ import annotations

import sys

from PySide6.QtWidgets import QApplication

from caissa_gui.main_window import MainWindow


def main() -> int:
    app = QApplication(sys.argv)
    app.setApplicationName("Caissa")
    app.setOrganizationName("Caissa")

    window = MainWindow()
    window.show()

    return app.exec()


if __name__ == "__main__":
    raise SystemExit(main())
