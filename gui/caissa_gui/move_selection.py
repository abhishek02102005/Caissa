"""Helpers for converting board clicks into UCI moves."""

from __future__ import annotations


def choose_legal_move(
    legal_moves: list[str],
    source: str,
    target: str,
    promotion: str = "q",
) -> str | None:
    """Return the legal UCI move matching source and target.

    If several moves match because of promotion, queen promotion is preferred.
    """

    prefix = source + target
    matches = [move for move in legal_moves if move.startswith(prefix)]

    if not matches:
        return None

    if len(matches) == 1:
        return matches[0]

    preferred = prefix + promotion.lower()

    if preferred in matches:
        return preferred

    return matches[0]
