"""Main Caissa application window."""

from __future__ import annotations

import time

from PySide6.QtCore import QTimer
from PySide6.QtGui import QAction, QKeySequence
from PySide6.QtWidgets import (
    QComboBox,
    QHBoxLayout,
    QLabel,
    QMainWindow,
    QMessageBox,
    QPushButton,
    QVBoxLayout,
    QWidget,
)

from caissa_gui.board_model import BoardModel
from caissa_gui.board_widget import BoardWidget
from caissa_gui.engine import EngineError, UciEngine
from caissa_gui.engine_locator import find_engine_jar
from caissa_gui.engine_worker import EngineSearchThread
from caissa_gui.game_clock import GameClock, format_clock
from caissa_gui.move_selection import choose_legal_move
from caissa_gui.time_control import TIME_CONTROLS, TimeControl


RESULT_LABELS = {
    "checkmate": "Checkmate",
    "stalemate": "Stalemate",
    "draw_repetition": "Draw by repetition",
    "draw_50move": "Draw by 50-move rule",
    "draw_material": "Draw by insufficient material",
}


class MainWindow(QMainWindow):
    def __init__(self) -> None:
        super().__init__()

        self.model = BoardModel()
        self.board = BoardWidget(self.model)

        self.status_label = QLabel("Starting engine...")
        self.square_label = QLabel("")
        self.engine_label = QLabel("Engine: connecting")
        self.engine_label.setObjectName("muted")

        self.time_control_box = QComboBox()
        for control in TIME_CONTROLS:
            self.time_control_box.addItem(control.label, control)

        self.movetime_box = QComboBox()
        self.movetime_box.addItem("Engine move: 500 ms", 500)
        self.movetime_box.addItem("Engine move: 1000 ms", 1000)
        self.movetime_box.addItem("Engine move: 2000 ms", 2000)

        self.white_clock_label = QLabel("White  --:--")
        self.white_clock_label.setObjectName("clock")
        self.black_clock_label = QLabel("Black  --:--")
        self.black_clock_label.setObjectName("clock")

        self.engine: UciEngine | None = None
        self.move_history: list[str] = []
        self.selected_square: str | None = None
        self.legal_moves: list[str] = []
        self.search_thread: EngineSearchThread | None = None
        self.clock: GameClock | None = None
        self.clock_timer = QTimer(self)
        self.clock_timer.setInterval(100)
        self.clock_timer.timeout.connect(self._tick_clock)
        self.game_over = False

        self.setWindowTitle("Caissa")
        self.resize(1040, 780)
        self.setMinimumSize(720, 560)

        self._build_ui()
        self._build_actions()
        self._apply_style()

        self.board.square_clicked.connect(self._square_clicked)

        QTimer.singleShot(0, self._start_engine)

    # ------------------------------------------------------------------
    # UI construction
    # ------------------------------------------------------------------

    def _build_ui(self) -> None:
        central = QWidget()
        root = QHBoxLayout(central)
        root.setContentsMargins(20, 20, 20, 20)
        root.setSpacing(22)

        root.addWidget(self.board, 1)

        panel = QWidget()
        panel.setFixedWidth(260)
        panel_layout = QVBoxLayout(panel)
        panel_layout.setContentsMargins(8, 8, 8, 8)
        panel_layout.setSpacing(12)

        title = QLabel("CAISSA")
        title.setObjectName("title")

        subtitle = QLabel("Offline Chess")
        subtitle.setObjectName("subtitle")

        new_game = QPushButton("New game")
        new_game.clicked.connect(self._new_game)

        flip_board = QPushButton("Flip board")
        flip_board.clicked.connect(self._flip_board)

        engine_move = QPushButton("Let Caissa move")
        engine_move.clicked.connect(self._start_engine_move)

        panel_layout.addWidget(title)
        panel_layout.addWidget(subtitle)
        panel_layout.addSpacing(18)
        panel_layout.addWidget(self.status_label)
        panel_layout.addWidget(self.square_label)
        panel_layout.addWidget(self.engine_label)
        panel_layout.addSpacing(12)
        panel_layout.addWidget(self.white_clock_label)
        panel_layout.addWidget(self.black_clock_label)
        panel_layout.addWidget(self.time_control_box)
        panel_layout.addWidget(self.movetime_box)
        panel_layout.addWidget(new_game)
        panel_layout.addWidget(flip_board)
        panel_layout.addWidget(engine_move)
        panel_layout.addStretch()

        note = QLabel(
            "Click a piece of the side to move, then its destination. "
            "Caissa answers automatically. Promotion defaults to queen."
        )
        note.setObjectName("muted")
        note.setWordWrap(True)
        panel_layout.addWidget(note)

        root.addWidget(panel)
        self.setCentralWidget(central)

    def _build_actions(self) -> None:
        new_action = QAction("New game", self)
        new_action.setShortcut(QKeySequence.New)
        new_action.triggered.connect(self._new_game)
        self.addAction(new_action)

        flip_action = QAction("Flip board", self)
        flip_action.setShortcut("F")
        flip_action.triggered.connect(self._flip_board)
        self.addAction(flip_action)

        engine_action = QAction("Let Caissa move", self)
        engine_action.setShortcut("Space")
        engine_action.triggered.connect(self._start_engine_move)
        self.addAction(engine_action)

        quit_action = QAction("Quit", self)
        quit_action.setShortcut(QKeySequence.Quit)
        quit_action.triggered.connect(self.close)
        self.addAction(quit_action)

    def _flip_board(self) -> None:
        self.board.set_flipped(not self.board.flipped)

    # ------------------------------------------------------------------
    # Engine lifecycle
    # ------------------------------------------------------------------

    def _start_engine(self) -> None:
        try:
            jar = find_engine_jar()
            self.engine = UciEngine(jar)
            self.engine.start()
            self.engine.set_option("UCI_LimitStrength", "false")
            self.engine_label.setText("Engine: ready")
            self._new_game()
        except (FileNotFoundError, EngineError) as error:
            self.engine = None
            self.engine_label.setText("Engine: unavailable")
            self.status_label.setText("Build the JAR first")
            QMessageBox.critical(self, "Caissa engine unavailable", str(error))

    def closeEvent(self, event) -> None:
        if self._engine_busy():
            self.search_thread.wait(5000)

        if self.engine is not None:
            self.engine.close()
            self.engine = None

        super().closeEvent(event)

    def _engine_busy(self) -> bool:
        return self.search_thread is not None and self.search_thread.isRunning()

    # ------------------------------------------------------------------
    # Game flow
    # ------------------------------------------------------------------

    def _new_game(self) -> None:
        if self.engine is None:
            return

        if self._engine_busy():
            self.square_label.setText("Wait for Caissa to finish thinking")
            return

        self.engine.new_game()
        self._create_clock()
        self.move_history = []
        self.selected_square = None
        self.game_over = False

        self.model.set_fen(BoardModel.START_FEN)
        self.board.set_selected_square(None)
        self.board.refresh()

        self._sync_position()
        self._start_clock_if_needed()
        self._update_clock_labels()
        self.square_label.setText("Select a white piece")

    def _sync_position(self) -> None:
        """Push the move list to the engine and refresh legal moves and status.

        This is the only place the UI thread queries the engine, and it is
        never called while a search thread is running.
        """

        if self.engine is None:
            return

        self.engine.set_position(moves=self.move_history)
        state, in_check = self.engine.status()

        if state == "ongoing":
            self.game_over = False
            self.legal_moves = self.engine.legal_moves()
            side = "White" if self.model.side_to_move == "w" else "Black"
            check = " (in check)" if in_check else ""
            self.status_label.setText(f"{side} to move{check}")
            self._start_clock_if_needed()
            self._update_clock_labels()
            return

        self.game_over = True
        self.legal_moves = []
        if self.clock_timer.isActive():
            self.clock_timer.stop()
        if self.clock is not None:
            self.clock.pause(time.monotonic())
            self._update_clock_labels()
        self.status_label.setText(RESULT_LABELS.get(state, state))

    def _create_clock(self) -> None:
        control: TimeControl = self.time_control_box.currentData()

        if self.clock_timer.isActive():
            self.clock_timer.stop()

        if control.unlimited:
            self.clock = None
            self._update_clock_labels()
            return

        assert control.initial_ms is not None
        self.clock = GameClock(control.initial_ms, control.increment_ms)
        self._update_clock_labels()

    def _start_clock_if_needed(self) -> None:
        if self.clock is None or self.clock.running or self.game_over:
            return

        self.clock.start(self.model.side_to_move, time.monotonic())
        self.clock_timer.start()

    def _tick_clock(self) -> None:
        if self.clock is None:
            return

        snapshot = self.clock.update(time.monotonic())
        self._update_clock_labels()

        if snapshot.flagged_side is None:
            return

        self.game_over = True
        self.legal_moves = []
        flagged = "White" if snapshot.flagged_side == "w" else "Black"
        winner = "Black" if snapshot.flagged_side == "w" else "White"
        self.status_label.setText(f"{flagged} flagged. {winner} wins.")
        self.clock_timer.stop()

    def _update_clock_labels(self) -> None:
        if self.clock is None:
            self.white_clock_label.setText("White  --:--")
            self.black_clock_label.setText("Black  --:--")
            return

        snapshot = self.clock.snapshot(time.monotonic())
        white = format_clock(snapshot.white_ms)
        black = format_clock(snapshot.black_ms)
        white_marker = "● " if snapshot.active_side == "w" else "  "
        black_marker = "● " if snapshot.active_side == "b" else "  "
        self.white_clock_label.setText(f"{white_marker}White  {white}")
        self.black_clock_label.setText(f"{black_marker}Black  {black}")

    def _is_own_piece(self, piece: str | None) -> bool:
        if piece is None:
            return False

        if self.model.side_to_move == "w":
            return piece.isupper()

        return piece.islower()

    def _square_clicked(self, square: str) -> None:
        if self.engine is None or self.game_over or self._engine_busy():
            return

        piece = self.model.piece_at(square)

        if self.selected_square is None:
            if not self._is_own_piece(piece):
                side = "white" if self.model.side_to_move == "w" else "black"
                self.square_label.setText(f"Select a {side} piece")
                self.board.set_selected_square(None)
                return

            self.selected_square = square
            self.board.set_selected_square(BoardModel.square_index(square))
            self.square_label.setText(f"Selected {square}")
            return

        if square == self.selected_square:
            self.selected_square = None
            self.board.set_selected_square(None)
            self.square_label.setText("Selection cleared")
            return

        move = choose_legal_move(self.legal_moves, self.selected_square, square)

        if move is None:
            if self._is_own_piece(piece):
                self.selected_square = square
                self.board.set_selected_square(BoardModel.square_index(square))
                self.square_label.setText(f"Selected {square}")
            else:
                self.square_label.setText("Illegal move")
            return

        self._play_move(move, by_engine=False)

        if not self.game_over:
            self._start_engine_move()

    def _play_move(self, move: str, by_engine: bool) -> None:
        try:
            self.model.apply_uci_move(move)
        except ValueError as error:
            QMessageBox.warning(self, "Move failed", str(error))
            return

        if self.clock is not None and self.clock.running:
            self.clock.switch_after_move(time.monotonic())

        self.move_history.append(move)
        self.selected_square = None
        self.board.set_selected_square(None)
        self.board.refresh()

        who = "Caissa" if by_engine else "You"
        self.square_label.setText(f"{who} played {move}")

        self._sync_position()

    def _start_engine_move(self) -> None:
        if self.engine is None or self.game_over or self._engine_busy():
            return

        self.status_label.setText("Caissa is thinking...")

        control: TimeControl = self.time_control_box.currentData()
        movetime = int(self.movetime_box.currentData())

        if self.clock is not None and not control.unlimited:
            snapshot = self.clock.snapshot(time.monotonic())
            self.search_thread = EngineSearchThread(
                self.engine,
                self.move_history,
                white_time_ms=snapshot.white_ms,
                black_time_ms=snapshot.black_ms,
                increment_ms=control.increment_ms,
                parent=self,
            )
        else:
            self.search_thread = EngineSearchThread(
                self.engine,
                self.move_history,
                movetime_ms=movetime,
                parent=self,
            )
        self.search_thread.best_move.connect(self._engine_move_ready)
        self.search_thread.failed.connect(self._engine_move_failed)
        self.search_thread.start()

    def _engine_move_ready(self, move: str) -> None:
        # The worker emits after search() returned, so the engine is idle,
        # but wait for the QThread to fully finish before touching it.
        if self.search_thread is not None:
            self.search_thread.wait(2000)
            self.search_thread = None

        if move == "0000":
            self._sync_position()
            return

        self._play_move(move, by_engine=True)

    def _engine_move_failed(self, message: str) -> None:
        if self.search_thread is not None:
            self.search_thread.wait(2000)
            self.search_thread = None

        QMessageBox.warning(self, "Search failed", message)
        self.status_label.setText("Search failed")

    # ------------------------------------------------------------------
    # Styling
    # ------------------------------------------------------------------

    def _apply_style(self) -> None:
        self.setStyleSheet(
            """
            QMainWindow, QWidget {
                background: #15181E;
                color: #F4F4F1;
                font-family: "Segoe UI";
                font-size: 14px;
            }
            QLabel#title {
                color: #F4F4F1;
                font-size: 30px;
                font-weight: 800;
                letter-spacing: 3px;
            }
            QLabel#subtitle {
                color: #96A0AE;
                font-size: 15px;
            }
            QLabel#muted {
                color: #77808D;
                font-size: 12px;
            }
            QLabel#clock {
                background: #20242B;
                border: 1px solid #303743;
                border-radius: 9px;
                color: #F4F4F1;
                font-family: "Consolas";
                font-size: 22px;
                font-weight: 800;
                padding: 10px 12px;
            }
            QComboBox {
                background: #20242B;
                border: 1px solid #303743;
                border-radius: 7px;
                color: #F4F4F1;
                padding: 8px 10px;
            }
            QPushButton {
                background: #769656;
                border: 0;
                border-radius: 7px;
                color: white;
                font-weight: 700;
                padding: 11px 16px;
                text-align: left;
            }
            QPushButton:hover {
                background: #86A867;
            }
            QPushButton:pressed {
                background: #668447;
            }
            """
        )
