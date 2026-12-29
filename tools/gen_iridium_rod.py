"""Иридиевый стержень жезла: развёртка для ModelWand порта и значок.

Коробка стержня 2x18x2 лежит в развёртке 32x32 с (0,8); рисуем её вчетверо
плотнее. Оболочка собрана из пластин с фасками и заклёпками, по спирали идёт
прорезь, в которой виден свет Сердца Колосса.
"""
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                    "src", "main", "resources", "assets", "unboundtech", "textures")
SILVER = [(0x23, 0x25, 0x2E), (0x43, 0x47, 0x55), (0x6A, 0x70, 0x81),
          (0x95, 0x9C, 0xAD), (0xC2, 0xC9, 0xD6), (0xF1, 0xF5, 0xFB)]
VOID = [(0x0B, 0x07, 0x14), (0x1C, 0x12, 0x30), (0x35, 0x22, 0x58)]
GLOW = [(0x6B, 0x2F, 0xB4), (0xA9, 0x5C, 0xEC), (0xE3, 0xB4, 0xFF), (0xFF, 0xFA, 0xFF)]
W, H = 32, 72            # четыре грани по 8 точек, высота 18 * 4
CUFFS = ((0, 5), (33, 39), (67, 72))


def shell():
    """Поверхность стержня: x по окружности, y сверху вниз."""
    img = Image.new("RGB", (W, H))
    px = img.load()
    for y in range(H):
        for x in range(W):
            face, u = divmod(x, 8)
            # полированный металл: резкий блик у ребра и отражённый свет с тёмной стороны
            tone = (3, 5, 4, 3, 2, 1, 1, 2)[u] - (0, 1, 1, 0)[face]
            # длинные пластины, стык с фаской; блик на стыке ломается
            row = (y + face * 8) % 16
            if row == 0:
                tone = 0
            elif row == 1:
                tone += 1
            elif row in (8, 9, 10) and u in (2, 3):
                tone += 1 if u == 3 else -1
            if row in (3, 13) and u == 5:
                tone = 4
            elif row in (4, 14) and u == 5:
                tone = 0
            px[x, y] = SILVER[max(0, min(5, tone))]
    # прорезь: полтора витка между обоймами
    for y in range(5, 67):
        for x in range(W):
            d = (x - y * 24 / 31.0) % W
            d = min(d, W - d)
            if d < 1.0:
                spark = (y // 3) % 7
                px[x, y] = GLOW[3 if spark == 0 else 2 if spark in (1, 6) else 1]
            elif d < 2.0:
                px[x, y] = GLOW[0]
            elif d < 3.0:
                px[x, y] = VOID[0]
    # обоймы Пустотного Иридия
    for top, bottom in CUFFS:
        for y in range(top, bottom):
            for x in range(W):
                u = x % 8
                if y == top:
                    c = SILVER[4]
                elif y == bottom - 1:
                    c = VOID[0]
                elif u in (0, 7):
                    c = VOID[1] if u else SILVER[2]
                else:
                    c = VOID[2] if (u + y) % 3 else VOID[1]
                if u == 3 and y == (top + bottom) // 2:
                    c = SILVER[5]
                px[x, y] = c
    return img


def model(surface):
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    img.paste(surface, (0, 40))
    for y in range(8):
        for x in range(16):
            u = x % 8
            rim = u in (0, 7) or y in (0, 7)
            core = 2 < u < 5 and 2 < y < 5
            c = SILVER[4] if rim else GLOW[2] if core else VOID[1]
            img.putpixel((8 + x, 32 + y), c + (255,))
    return img


def icon(surface):
    """Тот же стержень, положенный по диагонали значка 64x64."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    half = 4
    for y in range(64):
        for x in range(64):
            along = (x + (63 - y)) / 2.0           # 0 внизу слева
            across = (x - (63 - y)) / 2.0
            if not 6 <= along <= 57 or abs(across) > half + 0.6:
                continue
            if abs(across) > half - 0.4 or along < 7 or along > 56:
                img.putpixel((x, y), VOID[0] + (255,))
                continue
            v = int((56 - along) / 50.0 * (H - 1))
            u = int((across + half) / (2 * half) * 15) + 4
            img.putpixel((x, y), surface.getpixel((max(0, min(31, u)), max(0, min(H - 1, v)))) + (255,))
    return img


if __name__ == "__main__":
    s = shell()
    model(s).save(os.path.join(ROOT, "models", "wand_rod_iridium.png"))
    icon(s).save(os.path.join(ROOT, "items", "iridium_wand_rod.png"))
