"""Helpers for converting board clicks into UCI moves."""

from __future__ import annotations


def matching_legal_moves(
    legal_moves: list[str],
    source: str,
    target: str,
) -> list[str]:
    """Return all legal UCI moves matching source and target squares."""

    prefix = source + target
    return [move for move in legal_moves if move.startswith(prefix)]


def needs_promotion_choice(
    legal_moves: list[str],
    source: str,
    target: str,
) -> bool:
    """True when source-target has multiple legal promotion choices."""

    matches = matching_legal_moves(legal_moves, source, target)
    return len(matches) > 1 and all(len(move) == 5 for move in matches)


def choose_legal_move(
    legal_moves: list[str],
    source: str,
    target: str,
    promotion: str = "q",
) -> str | None:
    """Return the legal UCI move matching source and target.

    If several moves match because of promotion, the requested promotion piece
    is used, with queen as the default.
    """

    matches = matching_legal_moves(legal_moves, source, target)

    if not matches:
        return None

    if len(matches) == 1:
        return matches[0]

    preferred = source + target + promotion.lower()

    if preferred in matches:
        return preferred

    return matches[0]
