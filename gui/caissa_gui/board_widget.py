"""Resizable chessboard widget."""

from __future__ import annotations

from PySide6.QtCore import QRectF, Qt, Signal
from PySide6.QtGui import QColor, QFont, QPainter, QPen
from PySide6.QtWidgets import QWidget

from caissa_gui.board_model import BoardModel


PIECE_GLYPHS = {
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
    """Painted board with square selection and optional board flipping."""

    square_clicked = Signal(str)

    LIGHT = QColor("#EEEED2")
    DARK = QColor("#769656")
    LAST_LIGHT = QColor("#F6F669")
    LAST_DARK = QColor("#BACA44")
    SELECTED = QColor("#F2CA52")
    BORDER = QColor("#20242B")
    WHITE_PIECE = QColor("#F7F7F2")
    BLACK_PIECE = QColor("#20242B")

    def __init__(self, model: BoardModel, parent=None) -> None:
        super().__init__(parent)
        self.model = model
        self.flipped = False
        self.selected_square: int | None = None
        self.setMinimumSize(360, 360)
        self.setMouseTracking(True)

    def sizeHint(self):
        from PySide6.QtCore import QSize

        return QSize(720, 720)

    def set_flipped(self, flipped: bool) -> None:
        self.flipped = flipped
        self.update()

    def set_selected_square(self, square: int | None) -> None:
        self.selected_square = square
        self.update()

    def refresh(self) -> None:
        self.update()

    def _geometry(self) -> tuple[float, float, float]:
        side = float(min(self.width(), self.height()))
        left = (self.width() - side) / 2.0
        top = (self.height() - side) / 2.0
        return left, top, side / 8.0

    def _display_to_square(self, display_file: int, display_rank: int) -> int:
        if self.flipped:
            file_index = 7 - display_file
            rank_index = display_rank
        else:
            file_index = display_file
            rank_index = 7 - display_rank

        return rank_index * 8 + file_index

    def paintEvent(self, _event) -> None:
        painter = QPainter(self)
        painter.setRenderHint(QPainter.Antialiasing)
        painter.fillRect(self.rect(), self.BORDER)

        left, top, square_size = self._geometry()
        last = self.model.last_move

        piece_font = QFont("Segoe UI Symbol")
        piece_font.setStyleStrategy(QFont.PreferAntialias)
        piece_font.setPointSizeF(square_size * 0.60)
        painter.setFont(piece_font)

        label_font = QFont("Segoe UI", max(7, int(square_size * 0.10)))
        label_font.setBold(True)

        for display_rank in range(8):
            for display_file in range(8):
                square = self._display_to_square(display_file, display_rank)
                rectangle = QRectF(
                    left + display_file * square_size,
                    top + display_rank * square_size,
                    square_size,
                    square_size,
                )

                light = (display_file + display_rank) % 2 == 0
                colour = self.LIGHT if light else self.DARK

                if last and square in (last.source, last.target):
                    colour = self.LAST_LIGHT if light else self.LAST_DARK

                if square == self.selected_square:
                    colour = self.SELECTED

                painter.fillRect(rectangle, colour)

                piece = self.model.piece_at(square)

                if piece:
                    glyph = PIECE_GLYPHS[piece]
                    painter.setFont(piece_font)

                    # Subtle opposite-colour outline keeps both sets visible.
                    outline = self.BLACK_PIECE if piece.isupper() else QColor("#EDEDE7")
                    fill = self.WHITE_PIECE if piece.isupper() else self.BLACK_PIECE

                    painter.setPen(QPen(outline, max(1.0, square_size * 0.018)))
                    painter.drawText(rectangle, Qt.AlignCenter, glyph)
                    painter.setPen(fill)
                    painter.drawText(rectangle, Qt.AlignCenter, glyph)

                painter.setFont(label_font)

                if display_file == 0:
                    rank_label = str(square // 8 + 1)
                    painter.setPen(self.DARK if light else self.LIGHT)
                    painter.drawText(
                        rectangle.adjusted(3, 1, -2, -2),
                        Qt.AlignLeft | Qt.AlignTop,
                        rank_label,
                    )

                if display_rank == 7:
                    file_label = chr(ord("a") + square % 8)
                    painter.setPen(self.DARK if light else self.LIGHT)
                    painter.drawText(
                        rectangle.adjusted(2, 1, -3, -2),
                        Qt.AlignRight | Qt.AlignBottom,
                        file_label,
                    )

    def mousePressEvent(self, event) -> None:
        if event.button() != Qt.LeftButton:
            return

        left, top, square_size = self._geometry()
        x = event.position().x() - left
        y = event.position().y() - top

        if x < 0 or y < 0:
            return

        display_file = int(x // square_size)
        display_rank = int(y // square_size)

        if not 0 <= display_file < 8 or not 0 <= display_rank < 8:
            return

        square = self._display_to_square(display_file, display_rank)
        self.selected_square = square
        self.square_clicked.emit(BoardModel.square_name(square))
        self.update()
