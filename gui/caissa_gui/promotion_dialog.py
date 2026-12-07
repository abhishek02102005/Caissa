"""Promotion-piece chooser."""

from __future__ import annotations

from PySide6.QtWidgets import QInputDialog, QWidget


PROMOTION_CHOICES = {
    "Queen": "q",
    "Rook": "r",
    "Bishop": "b",
    "Knight": "n",
}


def choose_promotion_piece(parent: QWidget | None = None) -> str | None:
    """Return q/r/b/n, or None if the user cancels."""

    label, accepted = QInputDialog.getItem(
        parent,
        "Choose promotion",
        "Promote pawn to:",
        list(PROMOTION_CHOICES.keys()),
        0,
        False,
    )

    if not accepted:
        return None

    return PROMOTION_CHOICES[label]
