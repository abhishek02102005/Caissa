"""Finds the built Caissa engine JAR relative to the repository."""

from __future__ import annotations

from pathlib import Path


def find_engine_jar() -> Path:
    here = Path(__file__).resolve()
    repo_root = here.parents[2]

    libs = repo_root / "engine" / "build" / "libs"
    candidates = sorted(libs.glob("caissa-engine-*.jar"))

    if not candidates:
        raise FileNotFoundError(
            "Engine JAR not found. Build it first with:\n"
            "  cd engine && ./gradlew fatJar"
        )

    return candidates[-1]
