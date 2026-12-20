"""Draw the Google Play store graphics from the app icon (banner.draw_icon).

    python tools/make_play_graphics.py [OUTPUT_FOLDER]

Writes icon-512.png (the store icon) and feature-graphic.png (1024 x 500, no transparency).
"""
import os
import sys

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))

from PyQt6.QtCore import QRectF, Qt  # noqa: E402
from PyQt6.QtGui import QColor, QFont, QGuiApplication, QImage, QLinearGradient, QPainter  # noqa: E402

import banner  # noqa: E402


def font(family, pixels, weight=QFont.Weight.Normal):
    f = QFont(family)
    f.setPixelSize(pixels)
    f.setWeight(weight)
    return f


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join("docs", "play")
    os.makedirs(out, exist_ok=True)
    app = QGuiApplication(sys.argv)  # noqa: F841 - Qt needs this before drawing
    banner.draw_icon(512, full_bleed=True).save(os.path.join(out, "icon-512.png"))

    w, h = 1024, 500
    img = QImage(w, h, QImage.Format.Format_RGB32)
    p = QPainter(img)
    p.setRenderHint(QPainter.RenderHint.Antialiasing)
    grad = QLinearGradient(0, 0, w, h)
    grad.setColorAt(0, QColor("#0b1020"))
    grad.setColorAt(1, QColor("#1b2a4a"))
    p.fillRect(0, 0, w, h, grad)
    p.drawImage(QRectF(70, 110, 280, 280), banner.draw_icon(560))
    p.setPen(QColor("#ffffff"))
    p.setFont(font("DejaVu Sans", 54, QFont.Weight.Bold))
    p.drawText(QRectF(390, 115, 620, 90), Qt.AlignmentFlag.AlignLeft | Qt.AlignmentFlag.AlignVCenter, "Ham Radio Banner")
    p.setPen(QColor("#9fd3ff"))
    p.setFont(font("DejaVu Sans", 28))
    p.drawText(QRectF(394, 212, 620, 110), Qt.AlignmentFlag.AlignLeft | Qt.TextFlag.TextWordWrap,
               "UTC clocks, weather, band conditions\nand ham news for your shack")
    p.setPen(QColor("#ffd75f"))
    p.setFont(font("DejaVu Sans Mono", 21, QFont.Weight.Bold))
    p.drawText(QRectF(394, 330, 620, 50), Qt.AlignmentFlag.AlignLeft, "SFI 150   K 2   20m GOOD   ☀ ↑07:12 ↓16:22")
    p.end()
    img.save(os.path.join(out, "feature-graphic.png"))
    print("Wrote", os.path.join(out, "icon-512.png"), "and", os.path.join(out, "feature-graphic.png"))


if __name__ == "__main__":
    main()
