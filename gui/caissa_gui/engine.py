"""Blocking UCI engine client.

Launches the Caissa engine JAR as a subprocess and talks to it over the UCI
protocol on stdin/stdout. This module is deliberately synchronous: the Qt
layer will drive it from a background thread so the UI never blocks.
"""

from __future__ import annotations

import subprocess
import threading
import time
from dataclasses import dataclass, field
from pathlib import Path


@dataclass
class SearchInfo:
    """One parsed 'info' line from the engine."""

    depth: int = 0
    seldepth: int = 0
    score_cp: int | None = None
    score_mate: int | None = None
    nodes: int = 0
    nps: int = 0
    time_ms: int = 0
    hashfull: int = 0
    pv: list[str] = field(default_factory=list)


class EngineError(RuntimeError):
    """Raised when the engine misbehaves or fails to start."""


class UciEngine:
    """Synchronous UCI client around the Caissa engine JAR."""

    def __init__(
        self,
        jar_path: str | Path,
        java_executable: str = "java",
        start_timeout: float = 20.0,
    ) -> None:
        self._jar_path = Path(jar_path)
        self._java = java_executable
        self._start_timeout = start_timeout
        self._process: subprocess.Popen[str] | None = None
        self._lock = threading.Lock()

        if not self._jar_path.exists():
            raise EngineError(f"Engine JAR not found: {self._jar_path}")

    # -- lifecycle --------------------------------------------------------

    def start(self) -> None:
        if self._process is not None:
            return

        self._process = subprocess.Popen(
            [self._java, "-jar", str(self._jar_path)],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,
            text=True,
            bufsize=1,
            encoding="utf-8",
        )

        self._send("uci")
        self._expect("uciok", timeout=self._start_timeout)
        self.is_ready()

    def close(self) -> None:
        if self._process is None:
            return

        try:
            self._send("quit")
            self._process.wait(timeout=5.0)
        except (EngineError, subprocess.TimeoutExpired):
            self._process.kill()
        finally:
            self._process = None

    def __enter__(self) -> "UciEngine":
        self.start()
        return self

    def __exit__(self, *_exc: object) -> None:
        self.close()

    # -- commands ---------------------------------------------------------

    def is_ready(self, timeout: float = 20.0) -> None:
        self._send("isready")
        self._expect("readyok", timeout=timeout)

    def new_game(self) -> None:
        self._send("ucinewgame")
        self.is_ready()

    def set_option(self, name: str, value: object) -> None:
        self._send(f"setoption name {name} value {value}")

    def set_position(
        self,
        moves: list[str] | None = None,
        fen: str | None = None,
    ) -> None:
        if fen:
            command = f"position fen {fen}"
        else:
            command = "position startpos"

        if moves:
            command += " moves " + " ".join(moves)

        self._send(command)

    def legal_moves(self) -> list[str]:
        with self._lock:
            self._send("legalmoves")
            line = self._read_nonempty(timeout=10.0)
            return line.split()

    def status(self) -> tuple[str, bool]:
        with self._lock:
            self._send("status")
            line = self._read_nonempty(timeout=10.0)
            parts = line.split()
            state = parts[0] if parts else "unknown"
            in_check = len(parts) >= 3 and parts[2] == "true"
            return state, in_check

    def search(
        self,
        movetime_ms: int | None = None,
        depth: int | None = None,
        white_time_ms: int | None = None,
        black_time_ms: int | None = None,
        white_increment_ms: int = 0,
        black_increment_ms: int = 0,
        moves_to_go: int | None = None,
        on_info=None,
    ) -> tuple[str, SearchInfo | None]:
        """Run a blocking search and return (best_move, last_info)."""

        if movetime_ms is not None:
            go = f"go movetime {movetime_ms}"
        elif white_time_ms is not None and black_time_ms is not None:
            parts = [
                "go",
                "wtime",
                str(max(1, white_time_ms)),
                "btime",
                str(max(1, black_time_ms)),
            ]

            if white_increment_ms > 0:
                parts.extend(["winc", str(white_increment_ms)])

            if black_increment_ms > 0:
                parts.extend(["binc", str(black_increment_ms)])

            if moves_to_go is not None and moves_to_go > 0:
                parts.extend(["movestogo", str(moves_to_go)])

            go = " ".join(parts)
        elif depth is not None:
            go = f"go depth {depth}"
        else:
            go = "go depth 8"

        with self._lock:
            self._send(go)
            last_info: SearchInfo | None = None
            deadline = time.monotonic() + 120.0

            while True:
                if time.monotonic() > deadline:
                    raise EngineError("Search timed out")

                line = self._read_line(timeout=120.0)

                if line is None:
                    raise EngineError("Engine closed during search")

                line = line.strip()

                if line.startswith("info "):
                    info = self._parse_info(line)
                    if info is not None:
                        last_info = info
                        if on_info is not None:
                            on_info(info)
                elif line.startswith("bestmove"):
                    parts = line.split()
                    best = parts[1] if len(parts) >= 2 else "0000"
                    return best, last_info

    # -- parsing ----------------------------------------------------------

    @staticmethod
    def _parse_info(line: str) -> SearchInfo | None:
        tokens = line.split()
        info = SearchInfo()
        index = 1
        saw_field = False

        while index < len(tokens):
            token = tokens[index]

            if token == "depth":
                info.depth = int(tokens[index + 1]); index += 2; saw_field = True
            elif token == "seldepth":
                info.seldepth = int(tokens[index + 1]); index += 2
            elif token == "nodes":
                info.nodes = int(tokens[index + 1]); index += 2
            elif token == "nps":
                info.nps = int(tokens[index + 1]); index += 2
            elif token == "time":
                info.time_ms = int(tokens[index + 1]); index += 2
            elif token == "hashfull":
                info.hashfull = int(tokens[index + 1]); index += 2
            elif token == "score":
                kind = tokens[index + 1]
                value = int(tokens[index + 2])
                if kind == "cp":
                    info.score_cp = value
                elif kind == "mate":
                    info.score_mate = value
                index += 3
                saw_field = True
            elif token == "pv":
                info.pv = tokens[index + 1:]
                break
            else:
                index += 1

        return info if saw_field else None

    # -- io ---------------------------------------------------------------

    def _send(self, command: str) -> None:
        process = self._require_process()

        try:
            assert process.stdin is not None
            process.stdin.write(command + "\n")
            process.stdin.flush()
        except (BrokenPipeError, ValueError) as error:
            raise EngineError(f"Failed to send '{command}'") from error

    def _read_line(self, timeout: float) -> str | None:
        process = self._require_process()
        assert process.stdout is not None
        return process.stdout.readline() or None

    def _read_nonempty(self, timeout: float) -> str:
        deadline = time.monotonic() + timeout

        while time.monotonic() < deadline:
            line = self._read_line(timeout=timeout)
            if line is None:
                raise EngineError("Engine closed unexpectedly")
            stripped = line.strip()
            if stripped:
                return stripped

        raise EngineError("Timed out waiting for a response")

    def _expect(self, token: str, timeout: float) -> None:
        deadline = time.monotonic() + timeout

        while time.monotonic() < deadline:
            line = self._read_line(timeout=timeout)
            if line is None:
                raise EngineError("Engine closed before '" + token + "'")
            if line.strip() == token:
                return

        raise EngineError(f"Timed out waiting for '{token}'")

    def _require_process(self) -> subprocess.Popen[str]:
        if self._process is None:
            raise EngineError("Engine is not running")
        return self._process
