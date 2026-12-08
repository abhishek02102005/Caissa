"""Custom painted chess board widget."""

from __future__ import annotations

from PySide6.QtCore import QPoint, QRect, Qt, Signal
from PySide6.QtGui import QColor, QFont, QPainter, QPen
from PySide6.QtWidgets import QSizePolicy, QWidget

from caissa_gui.board_model import BoardModel
from caissa_gui.board_themes import BoardTheme, theme_by_key


UNICODE_PIECES = {
    "K": "♔",
    "Q": "♕",
    "R": "♖",
    "B": "♗",
    "N": "♘",
    "P": "♙",
    "k": "♚",
    "q": "♛",
    "r": "♜",
    "b": "♝",
    "n": "♞",
    "p": "♟",
}


class BoardWidget(QWidget):
    """Resizable chessboard with click-to-move support."""

    square_clicked = Signal(str)

    def __init__(self, model: BoardModel, parent=None) -> None:
        super().__init__(parent)
        self.model = model
        self.flipped = False
        self.selected_square: int | None = None
        self.legal_targets: set[int] = set()
        self.capture_targets: set[int] = set()
        self.last_move: tuple[int, int] | None = None
        self.theme: BoardTheme = theme_by_key("classic")

        self.setMinimumSize(420, 420)
        self.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Expanding)
        self.setMouseTracking(True)

    def set_flipped(self, flipped: bool) -> None:
        self.flipped = flipped
        self.update()

    def set_theme(self, theme_key: str) -> None:
        self.theme = theme_by_key(theme_key)
        self.update()

    def set_selected_square(self, square: int | None) -> None:
        self.selected_square = square
        self.update()

    def set_legal_targets(self, targets: set[int] | list[int] | tuple[int, ...]) -> None:
        self.legal_targets = set(targets)
        self.update()

    def set_capture_targets(self, targets: set[int] | list[int] | tuple[int, ...]) -> None:
        self.capture_targets = set(targets)
        self.update()

    def set_last_move(self, move: str | None) -> None:
        if move is None or len(move) < 4:
            self.last_move = None
        else:
            self.last_move = (
                BoardModel.square_index(move[:2]),
                BoardModel.square_index(move[2:4]),
            )
        self.update()

    def clear_hints(self) -> None:
        self.selected_square = None
        self.legal_targets.clear()
        self.capture_targets.clear()
        self.update()

    def refresh(self) -> None:
        self.update()

    def paintEvent(self, event) -> None:  # noqa: N802 - Qt API
        painter = QPainter(self)
        painter.setRenderHint(QPainter.Antialiasing)
        painter.setRenderHint(QPainter.TextAntialiasing)

        board_rect = self._board_rect()
        square_size = board_rect.width() / 8

        self._draw_squares(painter, board_rect, square_size)
        self._draw_coordinates(painter, board_rect, square_size)
        self._draw_hints(painter, board_rect, square_size)
        self._draw_pieces(painter, board_rect, square_size)

    def mousePressEvent(self, event) -> None:  # noqa: N802 - Qt API
        if event.button() != Qt.LeftButton:
            return

        square = self._square_at(event.position().toPoint())

        if square is None:
            return

        self.square_clicked.emit(BoardModel.square_name(square))

    def _board_rect(self) -> QRect:
        side = min(self.width(), self.height())
        x = (self.width() - side) // 2
        y = (self.height() - side) // 2
        return QRect(x, y, side, side)

    def _draw_squares(self, painter: QPainter, rect: QRect, square_size: float) -> None:
        for square in range(64):
            row, col = self._visual_row_col(square)
            is_light = (BoardModel.square_index_to_rank(square) + BoardModel.square_index_to_file(square)) % 2 == 0
            colour = self.theme.light if is_light else self.theme.dark

            if self.last_move is not None and square in self.last_move:
                colour = self.theme.last_move

            if square == self.selected_square:
                colour = self.theme.selected

            painter.fillRect(
                QRect(
                    int(rect.x() + col * square_size),
                    int(rect.y() + row * square_size),
                    int(square_size + 1),
                    int(square_size + 1),
                ),
                QColor(colour),
            )

    def _draw_coordinates(self, painter: QPainter, rect: QRect, square_size: float) -> None:
        font = QFont("Segoe UI", max(8, int(square_size * 0.13)))
        font.setBold(True)
        painter.setFont(font)

        for visual_col in range(8):
            file_index = 7 - visual_col if self.flipped else visual_col
            label = "abcdefgh"[file_index]
            square = self._square_from_visual(7, visual_col)
            is_light = (BoardModel.square_index_to_rank(square) + BoardModel.square_index_to_file(square)) % 2 == 0
            painter.setPen(QColor(self.theme.coordinate_light if is_light else self.theme.coordinate_dark))
            painter.drawText(
                int(rect.x() + visual_col * square_size + square_size - 16),
                int(rect.y() + 8 * square_size - 6),
                label,
            )

        for visual_row in range(8):
            rank_index = visual_row if self.flipped else 7 - visual_row
            label = str(rank_index + 1)
            square = self._square_from_visual(visual_row, 0)
            is_light = (BoardModel.square_index_to_rank(square) + BoardModel.square_index_to_file(square)) % 2 == 0
            painter.setPen(QColor(self.theme.coordinate_light if is_light else self.theme.coordinate_dark))
            painter.drawText(
                int(rect.x() + 5),
                int(rect.y() + visual_row * square_size + 15),
                label,
            )

    def _draw_hints(self, painter: QPainter, rect: QRect, square_size: float) -> None:
        for square in self.legal_targets:
            row, col = self._visual_row_col(square)
            cx = rect.x() + col * square_size + square_size / 2
            cy = rect.y() + row * square_size + square_size / 2

            if square in self.capture_targets:
                pen = QPen(QColor(self.theme.capture_ring), max(3, int(square_size * 0.055)))
                painter.setPen(pen)
                painter.setBrush(Qt.NoBrush)
                radius = square_size * 0.42
                painter.drawEllipse(
                    QPoint(int(cx), int(cy)),
                    int(radius),
                    int(radius),
                )
            else:
                painter.setPen(Qt.NoPen)
                colour = QColor(self.theme.legal_dot)
                colour.setAlpha(135)
                painter.setBrush(colour)
                radius = max(6, int(square_size * 0.13))
                painter.drawEllipse(QPoint(int(cx), int(cy)), radius, radius)

    def _draw_pieces(self, painter: QPainter, rect: QRect, square_size: float) -> None:
        font = QFont("Segoe UI Symbol", int(square_size * 0.68))
        font.setStyleStrategy(QFont.PreferAntialias)
        painter.setFont(font)

        for square in range(64):
            piece = self.model.piece_at(square)

            if piece is None:
                continue

            row, col = self._visual_row_col(square)
            square_rect = QRect(
                int(rect.x() + col * square_size),
                int(rect.y() + row * square_size),
                int(square_size),
                int(square_size),
            )

            symbol = UNICODE_PIECES.get(piece, piece)
            shadow_rect = square_rect.translated(2, 3)

            painter.setPen(QColor(0, 0, 0, 95))
            painter.drawText(shadow_rect, Qt.AlignCenter, symbol)

            painter.setPen(QColor("#F9F7F0" if piece.isupper() else "#16181D"))
            painter.drawText(square_rect, Qt.AlignCenter, symbol)

            if piece.isupper():
                painter.setPen(QColor(0, 0, 0, 130))
                painter.drawText(square_rect.adjusted(1, 1, 1, 1), Qt.AlignCenter, symbol)

    def _visual_row_col(self, square: int) -> tuple[int, int]:
        file_index = BoardModel.square_index_to_file(square)
        rank_index = BoardModel.square_index_to_rank(square)

        if self.flipped:
            return rank_index, 7 - file_index

        return 7 - rank_index, file_index

    def _square_from_visual(self, row: int, col: int) -> int:
        if self.flipped:
            file_index = 7 - col
            rank_index = row
        else:
            file_index = col
            rank_index = 7 - row

        return rank_index * 8 + file_index

    def _square_at(self, point: QPoint) -> int | None:
        rect = self._board_rect()

        if not rect.contains(point):
            return None

        square_size = rect.width() / 8
        col = int((point.x() - rect.x()) / square_size)
        row = int((point.y() - rect.y()) / square_size)

        if not (0 <= row < 8 and 0 <= col < 8):
            return None

        return self._square_from_visual(row, col)
