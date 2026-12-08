"""Main Caissa application window."""

from __future__ import annotations

import time
from pathlib import Path

from PySide6.QtCore import Qt, QTimer
from PySide6.QtGui import QAction, QKeySequence
from PySide6.QtWidgets import (
    QComboBox,
    QFileDialog,
    QHBoxLayout,
    QLabel,
    QListWidget,
    QMainWindow,
    QMessageBox,
    QPushButton,
    QScrollArea,
    QVBoxLayout,
    QWidget,
)

from caissa_gui.board_model import BoardModel
from caissa_gui.board_themes import BOARD_THEMES
from caissa_gui.board_widget import BoardWidget
from caissa_gui.difficulty import DIFFICULTIES, Difficulty
from caissa_gui.engine import EngineError, UciEngine
from caissa_gui.engine_locator import find_engine_jar
from caissa_gui.engine_worker import EngineSearchThread
from caissa_gui.game_clock import GameClock, format_clock
from caissa_gui.move_selection import choose_legal_move, matching_legal_moves, needs_promotion_choice
from caissa_gui.promotion_dialog import choose_promotion_piece
from caissa_gui.notation import (
    MoveRecord,
    captured_piece_for_move,
    export_pgn,
    format_move_list,
    material_summary,
)
from caissa_gui.san import parse_pgn_moves, to_san
from caissa_gui.settings_store import GuiSettings, SettingsStore
from caissa_gui.storage import GameStore, NewGameRecord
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

        self.theme_box = QComboBox()
        for theme in BOARD_THEMES.values():
            self.theme_box.addItem(theme.label, theme.key)

        self.strength_box = QComboBox()
        for difficulty in DIFFICULTIES:
            self.strength_box.addItem(difficulty.label, difficulty)

        self.white_clock_label = QLabel("White  --:--")
        self.white_clock_label.setObjectName("clock")
        self.white_clock_label.setMinimumHeight(56)

        self.black_clock_label = QLabel("Black  --:--")
        self.black_clock_label.setObjectName("clock")
        self.black_clock_label.setMinimumHeight(56)

        self.move_list = QListWidget()
        self.move_list.setObjectName("moveList")
        self.move_list.setMinimumHeight(180)
        self.white_captures = QLabel("White captured: -")
        self.white_captures.setObjectName("muted")
        self.black_captures = QLabel("Black captured: -")
        self.black_captures.setObjectName("muted")
        self.material_label = QLabel("Material: equal")
        self.material_label.setObjectName("muted")

        self.recent_games_box = QComboBox()
        self.recent_games_box.addItem("Recent games", None)

        self.engine: UciEngine | None = None
        self.move_history: list[str] = []
        self.move_records: list[MoveRecord] = []
        self.captured_pieces: list[str] = []
        self.selected_square: str | None = None
        self.legal_moves: list[str] = []
        self.search_thread: EngineSearchThread | None = None
        self.clock: GameClock | None = None
        self.clock_timer = QTimer(self)
        self.clock_timer.setInterval(100)
        self.clock_timer.timeout.connect(self._tick_clock)
        self.game_over = False
        self.game_over_announced = False
        self.result = "*"
        self._game_saved = False

        self.settings_store = SettingsStore()
        self.game_store = GameStore()

        self.setWindowTitle("Caissa")
        self.resize(1120, 800)
        self.setMinimumSize(900, 560)

        self._build_ui()
        self._build_actions()
        self._apply_style()
        self._load_settings_into_controls()
        self._refresh_recent_games()

        self.time_control_box.currentIndexChanged.connect(
            lambda _index: self._save_settings_from_controls()
        )
        self.movetime_box.currentIndexChanged.connect(
            lambda _index: self._save_settings_from_controls()
        )
        self.theme_box.currentIndexChanged.connect(
            lambda _index: self._theme_changed()
        )
        self.strength_box.currentIndexChanged.connect(
            lambda _index: self._strength_changed()
        )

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
        panel.setObjectName("sidePanel")
        panel.setMinimumWidth(320)
        panel_layout = QVBoxLayout(panel)
        panel_layout.setContentsMargins(8, 8, 8, 8)
        panel_layout.setSpacing(10)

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

        export_pgn_button = QPushButton("Export PGN")
        export_pgn_button.clicked.connect(self._export_pgn)

        import_pgn_button = QPushButton("Import PGN")
        import_pgn_button.clicked.connect(self._import_pgn)

        load_recent_button = QPushButton("Load recent")
        load_recent_button.clicked.connect(self._load_selected_recent_game)

        resign_button = QPushButton("Resign")
        resign_button.clicked.connect(self._resign_game)

        draw_button = QPushButton("Agree draw")
        draw_button.clicked.connect(self._agree_draw)

        panel_layout.addWidget(title)
        panel_layout.addWidget(subtitle)
        panel_layout.addSpacing(12)
        panel_layout.addWidget(self.status_label)
        panel_layout.addWidget(self.square_label)
        panel_layout.addWidget(self.engine_label)
        panel_layout.addSpacing(10)
        panel_layout.addWidget(self.white_clock_label)
        panel_layout.addWidget(self.black_clock_label)
        panel_layout.addWidget(self.time_control_box)
        panel_layout.addWidget(self.movetime_box)
        panel_layout.addWidget(self.strength_box)
        panel_layout.addWidget(self.theme_box)
        panel_layout.addWidget(new_game)
        panel_layout.addWidget(flip_board)
        panel_layout.addWidget(engine_move)
        panel_layout.addWidget(export_pgn_button)
        panel_layout.addWidget(import_pgn_button)
        panel_layout.addWidget(self.recent_games_box)
        panel_layout.addWidget(load_recent_button)
        panel_layout.addWidget(resign_button)
        panel_layout.addWidget(draw_button)

        move_title = QLabel("Moves")
        move_title.setObjectName("sectionTitle")
        panel_layout.addWidget(move_title)
        panel_layout.addWidget(self.move_list, 1)

        panel_layout.addWidget(self.white_captures)
        panel_layout.addWidget(self.black_captures)
        panel_layout.addWidget(self.material_label)

        note = QLabel(
            "Click a piece of the side to move, then its destination. "
            "Promotion defaults to queen."
        )
        note.setObjectName("muted")
        note.setWordWrap(True)
        panel_layout.addWidget(note)

        # The controls exceed the height of smaller displays, so the
        # complete side panel must scroll instead of compressing its widgets.
        # Qt shrinks children when the panel is taller than the screen, so
        # every control gets an explicit minimum height and the panel keeps a
        # tall minimum that forces the scroll area to scroll instead.
        for button in panel.findChildren(QPushButton):
            button.setMinimumHeight(38)

        for combo in panel.findChildren(QComboBox):
            combo.setMinimumHeight(34)

        for label in (self.white_clock_label, self.black_clock_label):
            label.setMinimumHeight(52)

        self.move_list.setMinimumHeight(200)
        panel.adjustSize()
        panel.setMinimumHeight(max(980, panel_layout.sizeHint().height()))

        panel_scroll = QScrollArea()
        panel_scroll.setObjectName("sideScroll")
        panel_scroll.setWidgetResizable(True)
        panel_scroll.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)
        panel_scroll.setWidget(panel)
        panel_scroll.setMinimumWidth(340)
        panel_scroll.setMaximumWidth(370)

        root.addWidget(panel_scroll)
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

        export_action = QAction("Export PGN", self)
        export_action.setShortcut("Ctrl+S")
        export_action.triggered.connect(self._export_pgn)
        self.addAction(export_action)

        resign_action = QAction("Resign", self)
        resign_action.setShortcut("Ctrl+R")
        resign_action.triggered.connect(self._resign_game)
        self.addAction(resign_action)

        draw_action = QAction("Agree draw", self)
        draw_action.setShortcut("Ctrl+D")
        draw_action.triggered.connect(self._agree_draw)
        self.addAction(draw_action)

        quit_action = QAction("Quit", self)
        quit_action.setShortcut(QKeySequence.Quit)
        quit_action.triggered.connect(self.close)
        self.addAction(quit_action)

    def _flip_board(self) -> None:
        self.board.set_flipped(not self.board.flipped)
        self._save_settings_from_controls()

    def _theme_changed(self) -> None:
        theme_key = self.theme_box.currentData() or "classic"
        self.board.set_theme(str(theme_key))
        self._save_settings_from_controls()

    def _strength_changed(self) -> None:
        self._apply_strength()
        self._save_settings_from_controls()

    def _apply_strength(self) -> None:
        if self.engine is None:
            return

        difficulty: Difficulty = self.strength_box.currentData()

        if difficulty is None or not difficulty.limited:
            self.engine.set_option("UCI_LimitStrength", "false")
            self.engine_label.setText("Engine: full strength")
            return

        assert difficulty.elo is not None
        self.engine.set_option("UCI_LimitStrength", "true")
        self.engine.set_option("UCI_Elo", str(difficulty.elo))
        self.engine_label.setText(f"Engine: {difficulty.elo} Elo")

    # ------------------------------------------------------------------
    # Engine lifecycle
    # ------------------------------------------------------------------

    def _start_engine(self) -> None:
        try:
            jar = find_engine_jar()
            self.engine = UciEngine(jar)
            self.engine.start()
            self._apply_strength()
            self._new_game()
        except (FileNotFoundError, EngineError) as error:
            self.engine = None
            self.engine_label.setText("Engine: unavailable")
            self.status_label.setText("Build the JAR first")
            QMessageBox.critical(self, "Caissa engine unavailable", str(error))

    def closeEvent(self, event) -> None:
        if self._engine_busy():
            self.search_thread.wait(5000)

        self._save_settings_from_controls()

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
        self.move_records = []
        self.captured_pieces = []
        self.selected_square = None
        self.game_over = False
        self.game_over_announced = False
        self.result = "*"

        self.model.set_fen(BoardModel.START_FEN)
        self.board.clear_hints()
        self.board.set_last_move(None)
        self.board.refresh()
        self._refresh_side_panel()

        self._sync_position()
        self._start_clock_if_needed()
        self._update_clock_labels()
        self.square_label.setText("Select a white piece")

    def _sync_position(self) -> None:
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

        self.result = self._result_for_state(state)
        message = RESULT_LABELS.get(state, state)
        self.status_label.setText(message)
        self._announce_game_over(message)
        self._save_completed_game()

    def _result_for_state(self, state: str) -> str:
        if state == "checkmate":
            return "0-1" if self.model.side_to_move == "w" else "1-0"
        if state in {"stalemate", "draw_repetition", "draw_50move", "draw_material"}:
            return "1/2-1/2"
        return "*"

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
                self.board.clear_hints()
                return

            self.selected_square = square
            self.board.set_selected_square(BoardModel.square_index(square))
            self.square_label.setText(f"Selected {square}")
            return

        if square == self.selected_square:
            self.selected_square = None
            self.board.clear_hints()
            self.square_label.setText("Selection cleared")
            return

        if needs_promotion_choice(self.legal_moves, self.selected_square, square):
            promotion = choose_promotion_piece(self)
            if promotion is None:
                self.square_label.setText("Promotion cancelled")
                return
            move = choose_legal_move(
                self.legal_moves,
                self.selected_square,
                square,
                promotion=promotion,
            )
        else:
            matches = matching_legal_moves(self.legal_moves, self.selected_square, square)
            move = matches[0] if len(matches) == 1 else choose_legal_move(
                self.legal_moves,
                self.selected_square,
                square,
            )

        if move is None:
            if self._is_own_piece(piece):
                self.selected_square = square
                self.board.set_selected_square(BoardModel.square_index(square))
                self._show_legal_hints(square)
                self.square_label.setText(f"Selected {square}")
            else:
                self.square_label.setText("Illegal move")
            return

        self._play_move(move, by_engine=False)

        if not self.game_over:
            self._start_engine_move()

    def _show_legal_hints(self, source: str) -> None:
        targets: set[int] = set()
        captures: set[int] = set()

        for move in self.legal_moves:
            if not move.startswith(source):
                continue

            target = move[2:4]
            target_index = BoardModel.square_index(target)
            targets.add(target_index)

            if self.model.piece_at(target) is not None:
                captures.add(target_index)
            else:
                source_piece = self.model.piece_at(source)
                if (
                    source_piece is not None
                    and source_piece.lower() == "p"
                    and source[0] != target[0]
                ):
                    captures.add(target_index)

        self.board.set_legal_targets(targets)
        self.board.set_capture_targets(captures)

    def _play_move(self, move: str, by_engine: bool) -> None:
        side = self.model.side_to_move
        move_number = self.model.fullmove_number
        captured = captured_piece_for_move(self.model, move)
        san_before = self.model  # snapshot for notation
        base_san = to_san(self.model, move)

        try:
            self.model.apply_uci_move(move)
        except ValueError as error:
            QMessageBox.warning(self, "Move failed", str(error))
            return

        if self.clock is not None and self.clock.running:
            self.clock.switch_after_move(time.monotonic())

        self.move_history.append(move)

        if captured is not None:
            self.captured_pieces.append(captured)

        self.selected_square = None
        self.board.clear_hints()
        self.board.set_last_move(move)
        self.board.refresh()

        self._sync_position()

        status = self.status_label.text()
        gives_mate = status == "Checkmate"
        gives_check = "in check" in status

        notation = base_san
        if gives_mate:
            notation += "#"
        elif gives_check:
            notation += "+"

        self.move_records.append(
            MoveRecord(
                number=move_number,
                side=side,
                move=move,
                notation=notation,
                captured_piece=captured,
                gives_check=gives_check,
                gives_mate=gives_mate,
            )
        )

        who = "Caissa" if by_engine else "You"
        self.square_label.setText(f"{who} played {move}")
        self._refresh_side_panel()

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
    # Clock
    # ------------------------------------------------------------------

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
        self.result = "0-1" if snapshot.flagged_side == "w" else "1-0"
        message = f"{flagged} flagged. {winner} wins."
        self.status_label.setText(message)
        self.clock_timer.stop()
        self._announce_game_over(message)
        self._save_completed_game()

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

    # ------------------------------------------------------------------
    # Side panel and PGN
    # ------------------------------------------------------------------

    def _refresh_side_panel(self) -> None:
        self.move_list.clear()
        for row in format_move_list(self.move_records):
            self.move_list.addItem(row)
        if self.move_list.count() > 0:
            self.move_list.scrollToBottom()

        by_white, by_black, diff = material_summary(self.captured_pieces)
        self.white_captures.setText(f"White captured: {by_white or '-'}")
        self.black_captures.setText(f"Black captured: {by_black or '-'}")

        if diff == 0:
            self.material_label.setText("Material: equal")
        elif diff > 0:
            self.material_label.setText(f"Material: White +{diff}")
        else:
            self.material_label.setText(f"Material: Black +{-diff}")

    def _finish_manual_result(self, message: str, result: str) -> None:
        if self.game_over:
            return

        if self._engine_busy():
            self.square_label.setText("Wait for Caissa to finish thinking")
            return

        self.game_over = True
        self.legal_moves = []
        self.result = result
        self.selected_square = None
        self.board.clear_hints()

        if self.clock_timer.isActive():
            self.clock_timer.stop()

        if self.clock is not None:
            self.clock.pause(time.monotonic())
            self._update_clock_labels()

        self.status_label.setText(message)
        self._announce_game_over(message)
        self._save_completed_game()

    def _resign_game(self) -> None:
        side = "White" if self.model.side_to_move == "w" else "Black"
        winner = "Black" if self.model.side_to_move == "w" else "White"
        result = "0-1" if self.model.side_to_move == "w" else "1-0"

        self._finish_manual_result(f"{side} resigned. {winner} wins.", result)

    def _agree_draw(self) -> None:
        self._finish_manual_result("Draw agreed.", "1/2-1/2")

    def _announce_game_over(self, message: str) -> None:
        if self.game_over_announced:
            return

        self.game_over_announced = True
        QMessageBox.information(self, "Game over", message)

    def _san_to_uci(self, san: str) -> str | None:
        """Resolve a SAN token to a legal UCI move in the current position."""

        if self.engine is None:
            return None

        self.engine.set_position(moves=self.move_history)
        legal = self.engine.legal_moves()
        cleaned = san.replace("+", "").replace("#", "")

        for candidate in legal:
            produced = to_san(self.model, candidate)
            if produced.replace("+", "").replace("#", "") == cleaned:
                return candidate

        return None

    def _import_pgn(self) -> None:
        if self.engine is None:
            return

        if self._engine_busy():
            self.square_label.setText("Wait for Caissa to finish thinking")
            return

        path, _filter = QFileDialog.getOpenFileName(
            self,
            "Import PGN",
            str(Path.home() / "Documents"),
            "PGN files (*.pgn);;All files (*)",
        )

        if not path:
            return

        try:
            pgn_text = Path(path).read_text(encoding="utf-8")
        except OSError as error:
            QMessageBox.warning(self, "Import failed", str(error))
            return

        self._replay_pgn_text(pgn_text, f"Imported {Path(path).name}")

    def _load_settings_into_controls(self) -> None:
        settings = self.settings_store.load()

        for index in range(self.time_control_box.count()):
            if self.time_control_box.itemText(index) == settings.time_control_label:
                self.time_control_box.setCurrentIndex(index)
                break

        for index in range(self.movetime_box.count()):
            if self.movetime_box.itemData(index) == settings.engine_movetime_ms:
                self.movetime_box.setCurrentIndex(index)
                break

        for index in range(self.theme_box.count()):
            if self.theme_box.itemData(index) == settings.theme:
                self.theme_box.setCurrentIndex(index)
                break

        for index in range(self.strength_box.count()):
            difficulty: Difficulty = self.strength_box.itemData(index)
            if difficulty.elo == settings.engine_elo:
                self.strength_box.setCurrentIndex(index)
                break

        for index in range(self.theme_box.count()):
            if self.theme_box.itemData(index) == settings.theme:
                self.theme_box.setCurrentIndex(index)
                break

        self.board.set_flipped(settings.board_flipped)
        self.board.set_theme(settings.theme)
        self.board.set_theme(settings.theme)

    def _save_settings_from_controls(self) -> None:
        try:
            movetime = int(self.movetime_box.currentData() or 1000)
        except TypeError:
            movetime = 1000

        self.settings_store.save(
            GuiSettings(
                time_control_label=self.time_control_box.currentText() or "Unlimited",
                engine_movetime_ms=movetime,
                board_flipped=self.board.flipped,
                theme=str(self.theme_box.currentData() or "classic"),
                engine_elo=(
                    self.strength_box.currentData().elo
                    if self.strength_box.currentData() is not None
                    else None
                ),
            )
        )

    def _save_completed_game(self) -> None:
        if self._game_saved or not self.move_records or self.result == "*":
            return

        control = self.time_control_box.currentText() or "Unlimited"
        pgn = export_pgn(self.move_records, result=self.result)
        game_id = self.game_store.save_game(
            NewGameRecord(
                white="Human",
                black="Caissa",
                result=self.result,
                moves=" ".join(self.move_history),
                pgn=pgn,
                time_control=control,
            )
        )

        self._game_saved = True
        self._refresh_recent_games()
        self.square_label.setText(f"Game saved #{game_id}")

    def _refresh_recent_games(self) -> None:
        self.recent_games_box.clear()
        self.recent_games_box.addItem("Recent games", None)

        for game in self.game_store.recent_games(limit=10):
            label = f"#{game.id}  {game.result}  {game.time_control}"
            self.recent_games_box.addItem(label, game.id)

    def _load_selected_recent_game(self) -> None:
        game_id = self.recent_games_box.currentData()

        if game_id is None:
            self.square_label.setText("Choose a recent game first")
            return

        game = self.game_store.get_game(int(game_id))

        if game is None:
            self.square_label.setText("Saved game not found")
            self._refresh_recent_games()
            return

        self._replay_pgn_text(game.pgn, f"Loaded game #{game.id}", mark_saved=True)

    def _replay_pgn_text(
        self,
        pgn_text: str,
        source_label: str,
        mark_saved: bool = False,
    ) -> None:
        tokens = parse_pgn_moves(pgn_text)

        if not tokens:
            QMessageBox.information(self, "PGN", "No moves found.")
            return

        self._new_game()
        self._game_saved = True

        failed_token: str | None = None

        for token in tokens:
            uci = self._san_to_uci(token)
            if uci is None:
                failed_token = token
                break

            self._play_move(uci, by_engine=True)

            if self.game_over:
                break

        if self.clock_timer.isActive():
            self.clock_timer.stop()

        if self.clock is not None:
            self.clock.pause(time.monotonic())
            self._update_clock_labels()

        self._game_saved = mark_saved or self._game_saved
        self.square_label.setText(f"{source_label}: {len(self.move_records)} moves")

        if failed_token is not None:
            QMessageBox.warning(
                self,
                "Replay stopped",
                f"Could not play move: {failed_token}",
            )

    def _export_pgn(self) -> None:
        if not self.move_records:
            QMessageBox.information(self, "Export PGN", "No moves to export yet.")
            return

        default_path = str(Path.home() / "Documents" / "caissa-game.pgn")
        path, _filter = QFileDialog.getSaveFileName(
            self,
            "Export PGN",
            default_path,
            "PGN files (*.pgn);;All files (*)",
        )

        if not path:
            return

        pgn = export_pgn(self.move_records, result=self.result)

        try:
            Path(path).write_text(pgn, encoding="utf-8")
        except OSError as error:
            QMessageBox.warning(self, "Export failed", str(error))
            return

        self.square_label.setText(f"PGN saved: {path}")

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
            QLabel#sectionTitle {
                color: #F4F4F1;
                font-size: 15px;
                font-weight: 800;
                margin-top: 8px;
            }
            QLabel#muted {
                color: #A1AAB6;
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
            QListWidget#moveList {
                background: #20242B;
                border: 1px solid #303743;
                border-radius: 9px;
                color: #F4F4F1;
                font-family: "Consolas";
                font-size: 14px;
                padding: 6px;
            }
            QScrollArea#sideScroll {
                background: transparent;
                border: none;
            }
            QWidget#sidePanel {
                background: #15181E;
            }
            QScrollBar:vertical {
                background: #20242B;
                width: 10px;
                border-radius: 5px;
            }
            QScrollBar::handle:vertical {
                background: #596273;
                min-height: 40px;
                border-radius: 5px;
            }
            QScrollBar::add-line:vertical,
            QScrollBar::sub-line:vertical {
                height: 0px;
            }
            QComboBox {
                background: #20242B;
                border: 1px solid #303743;
                border-radius: 7px;
                color: #F4F4F1;
                min-height: 22px;
                padding: 8px 10px;
            }
            QPushButton {
                background: #769656;
                border: 0;
                border-radius: 7px;
                color: white;
                font-weight: 700;
                min-height: 22px;
                padding: 9px 16px;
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
