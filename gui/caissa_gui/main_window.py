"""Main Caissa application window."""

from __future__ import annotations

from PySide6.QtCore import Qt
from PySide6.QtGui import QAction, QKeySequence
from PySide6.QtWidgets import (
    QHBoxLayout,
    QLabel,
    QMainWindow,
    QPushButton,
    QVBoxLayout,
    QWidget,
)

from caissa_gui.board_model import BoardModel
from caissa_gui.board_widget import BoardWidget


class MainWindow(QMainWindow):
    def __init__(self) -> None:
        super().__init__()

        self.model = BoardModel()
        self.board = BoardWidget(self.model)
        self.status_label = QLabel("White to move")
        self.square_label = QLabel("Select a piece")

        self.setWindowTitle("Caissa")
        self.resize(1040, 780)
        self.setMinimumSize(720, 560)

        self._build_ui()
        self._build_actions()
        self._apply_style()

        self.board.square_clicked.connect(self._square_clicked)

    def _build_ui(self) -> None:
        central = QWidget()
        root = QHBoxLayout(central)
        root.setContentsMargins(20, 20, 20, 20)
        root.setSpacing(22)

        root.addWidget(self.board, 1)

        panel = QWidget()
        panel.setFixedWidth(250)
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
        flip_board.clicked.connect(
            lambda: self.board.set_flipped(not self.board.flipped)
        )

        panel_layout.addWidget(title)
        panel_layout.addWidget(subtitle)
        panel_layout.addSpacing(20)
        panel_layout.addWidget(self.status_label)
        panel_layout.addWidget(self.square_label)
        panel_layout.addSpacing(12)
        panel_layout.addWidget(new_game)
        panel_layout.addWidget(flip_board)
        panel_layout.addStretch()

        engine_note = QLabel("Java engine connection ready")
        engine_note.setObjectName("muted")
        engine_note.setWordWrap(True)
        panel_layout.addWidget(engine_note)

        root.addWidget(panel)
        self.setCentralWidget(central)

    def _build_actions(self) -> None:
        new_action = QAction("New game", self)
        new_action.setShortcut(QKeySequence.New)
        new_action.triggered.connect(self._new_game)
        self.addAction(new_action)

        flip_action = QAction("Flip board", self)
        flip_action.setShortcut("F")
        flip_action.triggered.connect(
            lambda: self.board.set_flipped(not self.board.flipped)
        )
        self.addAction(flip_action)

        quit_action = QAction("Quit", self)
        quit_action.setShortcut(QKeySequence.Quit)
        quit_action.triggered.connect(self.close)
        self.addAction(quit_action)

    def _new_game(self) -> None:
        self.model.set_fen(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        )
        self.board.set_selected_square(None)
        self.board.refresh()
        self.status_label.setText("White to move")
        self.square_label.setText("Select a piece")

    def _square_clicked(self, square: str) -> None:
        piece = self.model.piece_at(square)
        name = piece if piece is not None else "empty"
        self.square_label.setText(f"{square}: {name}")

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
