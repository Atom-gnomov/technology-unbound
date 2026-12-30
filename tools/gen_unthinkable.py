"""Схема заряда бомбы для записи UNTHINKABLE: чернила на странице книги, фон прозрачный.

Восемь гнёзд и середина стоят так же, как в окне бомбы IC2. Рисуем в сетке 128, пиксель 2x2.
"""
import math
import os
import random
from PIL import Image, ImageDraw

N = 128
rnd = random.Random(1986)
INK = (46, 38, 32, 235)
MID = (74, 60, 46, 200)
PALE = (96, 78, 58, 120)
RED = (138, 30, 22, 235)
GREEN = (52, 104, 40, 220)

img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
FONT = {"6": "111100111101111", "4": "101101111001001", "1": "010110010010111",
        "2": "111001111100111", "x": "000101010101000"}


def number(x, y, text, color, k=2):
    for ch in text:
        for i, bit in enumerate(FONT[ch]):
            if bit == "1":
                px, py = x + i % 3 * k, y + i // 3 * k
                d.rectangle((px, py, px + k - 1, py + k - 1), fill=color)
        x += 4 * k


def poly(points, color, width=1):
    d.line(list(points) + [points[0]], fill=color, width=width)


def octagon(cx, cy, rx, ry, cut):
    return [(cx - rx + cut, cy - ry), (cx + rx - cut, cy - ry), (cx + rx, cy - ry + cut),
            (cx + rx, cy + ry - cut), (cx + rx - cut, cy + ry), (cx - rx + cut, cy + ry),
            (cx - rx, cy + ry - cut), (cx - rx, cy - ry + cut)]


CX, CY = 58, 60
# циркульные круги чертежа
for r in (52, 29):
    for a in range(0, 360, 4):
        if a % 12:
            x, y = CX + r * math.cos(math.radians(a)), CY + r * math.sin(math.radians(a))
            d.point((round(x), round(y)), fill=PALE)
# корпус: двойная стенка, заклёпки, штриховка в толще
poly(octagon(CX, CY, 48, 48, 17), INK, 2)
poly(octagon(CX, CY, 43, 43, 15), MID)
for x, y in octagon(CX, CY, 45, 45, 16):
    d.rectangle((x - 1, y - 1, x + 1, y + 1), fill=INK)
for t in range(-28, 29, 4):
    for x, y, dx, dy in ((CX + t, CY - 46, 2, 2), (CX + t, CY + 44, 2, 2),
                         (CX - 46, CY + t, 2, 2), (CX + 44, CY + t, 2, 2)):
        d.line((x, y, x + dx, y + dy), fill=MID)

# восемь гнёзд с динамитом, как в окне бомбы
cells = [(-14, -32), (14, -32), (-32, -14), (32, -14), (-32, 14), (32, 14), (-14, 32), (14, 32)]
for ox, oy in cells:
    x, y = CX + ox, CY + oy
    n = math.hypot(ox, oy)          # стрелка к середине
    ax, ay = x - ox / n * 10, y - oy / n * 10
    bx, by = x - ox / n * 17, y - oy / n * 17
    d.line((ax, ay, bx, by), fill=MID)
    for s in (2.6, -2.6):
        a = math.atan2(oy, ox) + s * 0.25
        d.line((bx, by, bx + 3 * math.cos(a), by + 3 * math.sin(a)), fill=MID)
    d.rectangle((x - 7, y - 7, x + 7, y + 7), outline=INK)
    for i in (-4, 0, 4):            # три шашки, перетянутые лентой
        d.rectangle((x + i - 1, y - 4, x + i + 1, y + 5), outline=MID)
        d.point((x + i, y - 5), fill=INK)
    d.line((x - 5, y, x + 5, y), fill=INK)
    d.line((x - 5, y + 1, x + 5, y + 1), fill=INK)

# середина: плутоний
d.ellipse((CX - 11, CY - 11, CX + 11, CY + 11), outline=INK)
d.ellipse((CX - 6, CY - 6, CX + 6, CY + 6), fill=(70, 120, 52, 110), outline=GREEN)
d.arc((CX - 3, CY - 3, CX + 3, CY + 3), 170, 290, fill=GREEN)
d.point((CX + 2, CY + 3), fill=GREEN)
for a in range(20, 380, 45):        # от руки обведено красным
    x, y = math.cos(math.radians(a)), math.sin(math.radians(a))
    d.line((CX + 13 * x, CY + 13 * y, CX + 15 * x, CY + 15 * y), fill=RED)

# выноски
d.line((CX + 36, CY - 22, 108, 17), fill=INK)
d.line((108, 17, 125, 17), fill=INK)
number(103, 5, "x64", INK)
d.line((CX + 9, CY + 9, CX + 32, CY + 33, 94, 108), fill=RED)
d.line((94, 108, 124, 108), fill=RED)
number(99, 111, "x12", RED)
d.line((97, 123, 122, 122), fill=RED)
d.line((99, 125, 118, 124), fill=RED)


def scrawl(x, y, count, color):
    """Неразборчивая приписка."""
    for _ in range(count):
        px, py = x + rnd.randint(0, 3), y + rnd.randint(0, 4)
        for _ in range(3):
            qx, qy = x + rnd.randint(0, 3), y + rnd.randint(0, 4)
            d.line((px, py, qx, qy), fill=color)
            px, py = qx, qy
        x += 6


scrawl(4, 114, 6, MID)
scrawl(4, 121, 9, MID)
scrawl(108, 50, 3, PALE)
scrawl(108, 57, 2, PALE)
# кляксы
for cx, cy, r in ((118, 78, 4), (112, 86, 2), (8, 8, 3)):
    for x in range(cx - r - 1, cx + r + 2):
        for y in range(cy - r - 1, cy + r + 2):
            if math.hypot(x - cx, y - cy) < r + rnd.uniform(-0.9, 0.7):
                d.point((x, y), fill=(40, 32, 26, rnd.randint(150, 215)))

out = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets",
                   "unboundtech", "textures", "misc", "unthinkable.png")
img.resize((256, 256), Image.NEAREST).save(out)
