# -*- coding: utf-8 -*-
"""Панель с ячейками и лист деталей для экранов машин.

machine_frame.png (панель без ячеек) уже есть и здесь не трогается: из неё
берутся латунная рама и тёмное поле, чтобы обе панели были одной работой.

    python tools/gen_gui_assets.py

Лист деталей machine_widgets.png читает client/gui/GuiMachine.java; при
перестановке менять координаты в обоих местах.
"""
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
GUI = os.path.join(HERE, "..", "src", "main", "resources", "assets",
                   "unboundtech", "textures", "gui")
MATERIALS = os.path.join(HERE, "materials")

PANEL_W, PANEL_H = 184, 193
RIM = 8          # латунная рама
CORNER = 13      # угол с заклёпкой
LINE_Y = 101     # планка между машиной и инвентарём
INV_X, INV_Y, HOTBAR_Y = 11, 107, 165

DARK = (12, 12, 14, 255)
EDGE = (6, 6, 8, 255)


def rim_brass():
    """Латунь самой рамы, без светлой кромки и нижней тени."""
    frame = Image.open(os.path.join(GUI, "machine_frame.png")).convert("RGBA")
    return frame.crop((20, 2, 84, 6))


def tile(src, w, h, dx=0, dy=0):
    if isinstance(src, str):
        src = Image.open(os.path.join(MATERIALS, src + ".png")).convert("RGBA")
    out = Image.new("RGBA", (w, h))
    for y in range(h):
        for x in range(w):
            out.putpixel((x, y), src.getpixel(((x + dx) % src.width,
                                               (y + dy) % src.height)))
    return out


def shade(img, k, box=None):
    x0, y0, x1, y1 = box or (0, 0, img.width, img.height)
    for y in range(y0, y1):
        for x in range(x0, x1):
            r, g, b, a = img.getpixel((x, y))
            img.putpixel((x, y), (min(255, int(r * k)), min(255, int(g * k)),
                                  min(255, int(b * k)), a))


def stretch(strip, length, axis):
    """Повторяет кусок рамы до нужной длины, не растягивая пиксели."""
    w, h = (length, strip.height) if axis == "x" else (strip.width, length)
    out = Image.new("RGBA", (w, h))
    step = strip.width if axis == "x" else strip.height
    for i in range(0, length, step):
        out.paste(strip, (i, 0) if axis == "x" else (0, i))
    return out


def cell(img, x, y, w=18, h=18, floor=(40, 40, 43), rim=(84, 81, 82)):
    """Утопленная ячейка: тень сверху и слева, светлая кромка снизу и справа."""
    rnd = random.Random(x * 91 + y * 17 + w)
    for yy in range(h):
        for xx in range(w):
            if xx == 0 or yy == 0:
                c = EDGE[:3]
            elif xx == w - 1 or yy == h - 1:
                k = rnd.choice((0.9, 1.0, 1.0, 1.12))
                c = tuple(int(v * k) for v in rim)
            else:
                k = rnd.choice((0.86, 0.94, 1.0, 1.0, 1.08))
                if yy == 1 or xx == 1:
                    k *= 0.72
                c = tuple(int(v * k) for v in floor)
            img.putpixel((x + xx, y + yy), c + (255,))
    img.putpixel((x, y + h - 1), DARK)
    img.putpixel((x + w - 1, y), DARK)


def panel():
    frame = Image.open(os.path.join(GUI, "machine_frame.png")).convert("RGBA")
    fw, fh = 176, 166
    out = Image.new("RGBA", (256, 256))
    # поле: то же тёмное железо, что в нише первой панели
    field = frame.crop((30, 62, 126, 142))
    for y in range(RIM - 1, PANEL_H - RIM + 1, field.height):
        for x in range(RIM - 1, PANEL_W - RIM + 1, field.width):
            out.paste(field, (x, y))
    # всё, что вылезло за раму, прочь
    clean = Image.new("RGBA", out.size)
    clean.paste(out.crop((0, 0, PANEL_W, PANEL_H)), (0, 0))
    out = clean
    top = stretch(frame.crop((20, 0, 84, RIM)), PANEL_W, "x")
    bottom = stretch(frame.crop((20, fh - RIM, 84, fh)), PANEL_W, "x")
    left = stretch(frame.crop((0, 20, RIM, 84)), PANEL_H, "y")
    right = stretch(frame.crop((fw - RIM, 20, fw, 84)), PANEL_H, "y")
    out.paste(top, (0, 0))
    out.paste(bottom, (0, PANEL_H - RIM))
    out.paste(left, (0, 0))
    out.paste(right, (PANEL_W - RIM, 0))
    for sx, dx in ((0, 0), (fw - CORNER, PANEL_W - CORNER)):
        for sy, dy in ((0, 0), (fh - CORNER, PANEL_H - CORNER)):
            corner = frame.crop((sx, sy, sx + CORNER, sy + CORNER))
            # внутренний угол первой панели железный, оставляем только латунь
            for y in range(CORNER):
                for x in range(CORNER):
                    px, py = dx + x, dy + y
                    inside = RIM <= px < PANEL_W - RIM and RIM <= py < PANEL_H - RIM
                    r, g, b, a = corner.getpixel((x, y))
                    if a and (not inside or r > b + 22):
                        out.putpixel((px, py), (r, g, b, a))
    # планка: светлая латунь, тень под ней, заклёпки по концам
    brass = tile(rim_brass(), PANEL_W - 2 * RIM, 2)
    out.paste(brass, (RIM, LINE_Y))
    for x in range(RIM, PANEL_W - RIM):
        out.putpixel((x, LINE_Y - 1), EDGE)
        out.putpixel((x, LINE_Y + 2), EDGE)
    for row in range(3):
        for col in range(9):
            cell(out, INV_X - 1 + col * 18, INV_Y - 1 + row * 18)
    for col in range(9):
        cell(out, INV_X - 1 + col * 18, HOTBAR_Y - 1)
    out.save(os.path.join(GUI, "machine_panel_slots.png"))


def button(img, x, y, base, light, dark, w=24, h=14):
    face = tile("dark_steel" if base is None else rim_brass(), w, h, 11, 23)
    if base is not None:
        shade(face, base)
    else:   # сталь материала синевата, рядом с рамой нужна серая
        for yy in range(h):
            for xx in range(w):
                r, g, b, a = face.getpixel((xx, yy))
                v = int((r + g + b) / 3 * 0.62)
                face.putpixel((xx, yy), (v + 2, v, v + 1, a))
    img.paste(face, (x, y))
    for i in range(w):
        img.putpixel((x + i, y), EDGE)
        img.putpixel((x + i, y + h - 1), EDGE)
    for i in range(h):
        img.putpixel((x, y + i), EDGE)
        img.putpixel((x + w - 1, y + i), EDGE)
    for i in range(1, w - 1):
        img.putpixel((x + i, y + 1), light + (255,))
        img.putpixel((x + i, y + h - 2), dark + (255,))
    for i in range(1, h - 1):
        img.putpixel((x + 1, y + i), light + (255,))
        img.putpixel((x + w - 2, y + i), dark + (255,))


def widgets():
    out = Image.new("RGBA", (256, 256))
    rnd = random.Random(7)
    cell(out, 0, 0)                                           # ячейка предмета
    cell(out, 64, 0, floor=(42, 33, 54), rim=(104, 84, 128))   # ячейка аспекта
    cell(out, 20, 0, 14, 54, floor=(20, 20, 23))              # желоб шкалы

    # заливка EU: накал пластинами по 4 пикселя, между ними тёмный шов
    hot = [(255, 196, 92), (244, 130, 44), (214, 78, 30), (150, 44, 22)]
    for y in range(52):
        for x in range(12):
            seam = y % 4 == 3
            tone = hot[3] if seam or x in (0, 11) else hot[1]
            if not seam and x in (2, 3):
                tone = hot[0]
            elif not seam and x in (8, 9, 10):
                tone = hot[2]
            if not seam and rnd.random() < 0.16:
                tone = tuple(int(v * 0.88) for v in tone)
            out.putpixel((36 + x, y), tone + (255,))

    # жидкость в серых тонах: цвет даёт экран
    for y in range(52):
        for x in range(12):
            v = 178
            if x in (1, 2):
                v = 226
            elif x >= 9:
                v = 132
            if (x * 5 + y * 3) % 17 == 0:
                v += 30
            elif (x * 7 + y * 11) % 19 == 0:
                v -= 34
            v = max(60, min(255, v + rnd.choice((-8, 0, 0, 6))))
            out.putpixel((50 + x, y), (v, v, v, 255))

    # стрелка прогресса 40x9: стержень и наконечник; пустая и полная
    for row, full in ((60, False), (70, True)):
        for x in range(40):
            for y in range(9):
                head = x >= 33
                half = 4 - (x - 33) * 4 // 6 if head else 1
                if abs(y - 4) > half:
                    continue
                rim = abs(y - 4) == half or x in (0, 39)
                if full:
                    c = (250, 214, 120) if y < 4 else (222, 164, 62)
                    if rim:
                        c = (168, 108, 34) if y >= 4 else (240, 190, 90)
                    if x % 5 == 4:
                        c = tuple(int(v * 0.86) for v in c)
                else:
                    c = (58, 56, 60) if y >= 4 else (30, 30, 33)
                    if not rim and not head:
                        c = (20, 20, 23)
                out.putpixel((x, row + y), c + (255,))

    button(out, 0, 84, None, (104, 102, 108), (30, 30, 34))        # обычная
    button(out, 24, 84, None, (212, 176, 96), (120, 92, 40))       # под курсором
    button(out, 48, 84, 0.78, (240, 208, 128), (92, 68, 28))       # выбранная

    lamps = ((44, 44, 48), (92, 214, 84), (240, 190, 60), (226, 62, 44))
    for i, colour in enumerate(lamps):
        for y in range(8):
            for x in range(8):
                d = max(abs(x - 3.5), abs(y - 3.5)) + min(abs(x - 3.5), abs(y - 3.5)) * 0.5
                if d > 5:
                    continue
                k = 0.45 if d > 4 else 1.0
                if k == 1.0 and x in (2, 3) and y in (2, 3):
                    k = 1.35
                elif k == 1.0 and (x > 4 or y > 4):
                    k = 0.78
                out.putpixel((i * 8 + x, 100 + y),
                             tuple(min(255, int(v * k)) for v in colour) + (255,))

    # значок «i» на латунной бляшке
    plate = tile(rim_brass(), 9, 9)
    shade(plate, 1.1)
    for y in range(9):
        for x in range(9):
            if (x in (0, 8)) and (y in (0, 8)):
                continue
            c = plate.getpixel((x, y))
            if x in (0, 8) or y in (0, 8):
                c = (60, 46, 22, 255)
            out.putpixel((34 + x, 100 + y), c)
    for y in (2, 4, 5, 6):
        out.putpixel((38, 100 + y), (26, 20, 12, 255))
    out.save(os.path.join(GUI, "machine_widgets.png"))


if __name__ == "__main__":
    panel()
    widgets()
