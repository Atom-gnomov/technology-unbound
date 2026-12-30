"""Рукопись Внешнего Разума для книги: руны, глаз-мишень и вскрытый портал.

Руны это шифр: каждой русской букве отвечает один знак, поэтому строки можно прочесть.
Ключ даёт запись OUTER_MIND: первая строка whisper_runes переведена на её последней странице.
Рисуем в сетке 128, пиксель 2x2, фон прозрачный.
"""
import math
import os
import random
import sys
from PIL import Image, ImageDraw

N = 128
INK = (46, 38, 32, 235)
MID = (74, 60, 46, 190)
PALE = (96, 78, 58, 110)
RED = (138, 30, 22, 235)
GREEN = (52, 104, 40, 220)
ABC = "АБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ"
# Знак собран из черт руны и контактов схемы: ствол, две ветви и точка-пайка. Сетка 5x7.
STEMS = [((2, 0), (2, 6)), ((0, 0), (0, 6)), ((4, 0), (4, 6)), ((0, 6), (4, 0))]
ARMS = [((2, 0), (4, 2)), ((2, 3), (0, 1)), ((0, 3), (4, 3)), ((0, 6), (4, 6)), ((2, 4), (4, 6)),
        ((0, 0), (4, 0)), ((0, 4), (2, 6)), ((2, 2), (4, 0))]
DOTS = [(0, 5), (4, 4), (4, 1), (0, 2), (2, 1)]


def glyphs():
    rnd, seen, out = random.Random(41), set(), {}
    for ch in ABC:
        while True:
            g = Image.new("1", (5, 7))
            d = ImageDraw.Draw(g)
            d.line(rnd.choice(STEMS), fill=1)
            for a in rnd.sample(ARMS, 2):
                d.line(a, fill=1)
            x, y = rnd.choice(DOTS)
            free = not any(g.getpixel((i, j)) for i in range(max(0, x - 1), min(5, x + 2))
                           for j in range(max(0, y - 1), min(7, y + 2)))
            if free:
                g.putpixel((x, y), 1)
            bits = tuple(g.getdata())
            near = any(sum(p != q for p, q in zip(bits, s)) < 5 for s in seen)
            if 10 <= sum(map(bool, bits)) <= 18 and not near:
                seen.add(bits)
                out[ch] = g
                break
    return out


G = glyphs()


def rune(img, x, y, ch, color):
    g = G[ch]
    for j in range(7):
        for i in range(5):
            if g.getpixel((i, j)) and 0 <= x + i < N and 0 <= y + j < N:
                img.putpixel((int(x + i), int(y + j)), color)


def row(img, y, text, color=INK, rnd=random.Random(3)):
    width = sum(7 if c != " " else 5 for c in text)
    assert width <= N, (text, width)
    x = (N - width) // 2
    for c in text:
        if c == " ":
            x += 5
            continue
        rune(img, x, y + rnd.choice((0, 0, 0, 1)), c, color)
        x += 7


def canvas():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def blot(d, x, y, r, rnd, color=INK):
    d.ellipse((x - r, y - r, x + r, y + r), fill=color)
    for _ in range(r * 4):
        a, l = rnd.uniform(0, 6.28), rnd.uniform(r, r * 2.1)
        d.point((round(x + l * math.cos(a)), round(y + l * math.sin(a))), fill=color)


def runes():
    img, d = canvas()
    row(img, 2, "ТЫ СТРОИШЬ БЫСТРЕЕ")
    row(img, 13, "ЧЕМ ОНИ")
    row(img, 28, "МЫ ПОМНИМ ТОК")
    row(img, 39, "НЕ ГАСИ СВЕТ", MID)
    d.line((24, 42, 101, 44), fill=RED)          # строчку зачеркнули
    row(img, 54, "ДВЕРЬ УЖЕ ТВОЯ")
    blot(d, 112, 44, 3, random.Random(5))
    return img


def eye():
    img, d = canvas()
    cx, cy = 64, 48
    for r in (46, 38):                            # мишень
        for a in range(0, 360, 3):
            if a % 15:
                d.point((round(cx + r * math.cos(math.radians(a))),
                         round(cy + r * math.sin(math.radians(a)))), fill=MID)
    d.line((cx, 0, cx, 9), fill=INK)
    d.line((cx, 87, cx, 96), fill=INK)
    d.line((12, cy, 21, cy), fill=INK)
    d.line((107, cy, 116, cy), fill=INK)
    for x in range(-34, 35):                      # веки
        h = 19 * math.cos(x / 34 * math.pi / 2)
        d.line((cx + x, round(cy - h) - 1, cx + x, round(cy - h)), fill=INK)
        d.point((cx + x, round(cy + h * .8)), fill=INK)
        if x % 6 == 0 and abs(x) < 30:
            d.line((cx + x, round(cy - h) - 2, cx + round(x * 1.18), round(cy - h) - 6), fill=MID)
    d.ellipse((cx - 13, cy - 13, cx + 13, cy + 13), outline=INK)
    for a in range(0, 360, 20):                   # радужка из дорожек схемы
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        d.line((cx + 7 * ca, cy + 7 * sa, cx + 11 * ca, cy + 11 * sa), fill=GREEN)
    d.ellipse((cx - 5, cy - 5, cx + 5, cy + 5), fill=INK)
    d.rectangle((cx - 3, cy - 3, cx - 2, cy - 2), fill=(0, 0, 0, 0))
    for k, (sx, l) in enumerate(((-22, 16), (-15, 24), (18, 20), (25, 11))):   # потёки
        h = 19 * math.cos(sx / 34 * math.pi / 2) * .8
        d.line((cx + sx, cy + h, cx + sx, cy + h + l), fill=RED if k == 1 else MID)
        d.rectangle((cx + sx - 1, cy + h + l, cx + sx + 1, cy + h + l + 2), fill=RED if k == 1 else MID)
    row(img, 104, "ОН СМОТРИТ")
    row(img, 115, "ЧЕРЕЗ ЧЕРТЁЖ".replace("Ё", "Е"))
    return img


def portal():
    img, d = canvas()
    rnd = random.Random(400)
    gx, gy = 64, 74                               # арка портала
    for w, c in ((22, INK), (18, MID)):
        d.arc((gx - w, 14, gx + w, 14 + 2 * w), 180, 360, fill=c)
        d.line((gx - w, 14 + w, gx - w, gy), fill=c)
        d.line((gx + w, 14 + w, gx + w, gy), fill=c)
    for y in range(24, gy, 7):                    # кладка
        d.line((gx - 22, y + 10, gx - 18, y + 10), fill=INK) if y + 10 < gy else None
        d.line((gx + 18, y + 10, gx + 22, y + 10), fill=INK) if y + 10 < gy else None
    for i in range(900):                          # тьма внутри гуще к середине
        x, y = rnd.gauss(gx, 6), rnd.gauss(48, 11)
        if abs(x - gx) < 16 and 22 < y < gy - 2:
            d.point((round(x), round(y)), fill=INK if rnd.random() < .6 else MID)
    d.ellipse((gx - 6, 40, gx + 6, 46), fill=(0, 0, 0, 0), outline=INK)
    d.rectangle((gx - 1, 42, gx + 1, 44), fill=RED)
    for side in (-1, 1):                          # катушки и разряды в арку
        bx = gx + side * 50
        d.rectangle((bx - 5, 52, bx + 5, gy), outline=INK)
        for y in range(55, gy, 3):
            d.line((bx - 4, y, bx + 4, y), fill=MID)
        d.rectangle((bx - 2, 46, bx + 2, 51), fill=INK)
        x, y = bx - side * 3, 47
        while abs(x - gx) > 24:
            nx, ny = x - side * rnd.randint(3, 5), y + rnd.choice((-5, -3, 3, 4))
            d.line((x, y, nx, ny), fill=GREEN)
            x, y = nx, ny
        d.line((x, y, gx + side * 22, y - 2), fill=GREEN)
        d.line((bx, gy, bx + side * 12, gy + 5), fill=INK)
    d.line((2, gy + 1, 125, gy + 1), fill=INK)
    for i in range(11):                           # солдаты с ящиками идут внутрь
        x = 8 + i * 11
        if abs(x - gx) < 4:
            continue
        y = gy + 5 + (i % 2)
        d.rectangle((x - 1, y, x + 1, y + 2), fill=INK)
        d.point((x, y + 1), fill=GREEN)
        d.rectangle((x - 2, y + 4, x + 2, y + 8), fill=INK)
        d.line((x - 1, y + 9, x - 2, y + 12), fill=INK)
        d.line((x + 1, y + 9, x + 2, y + 12), fill=INK)
        if i % 3 != 1:
            d.rectangle((x + 3, y + 4, x + 6, y + 7), outline=MID)
            d.point((x + 5, y + 5), fill=RED)
    row(img, 97, "ВОШЛИ ВОШЛИ ВОШЛИ")
    return img


out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources",
                   "assets", "unboundtech", "textures", "misc")
for name, make in (("whisper_runes", runes), ("whisper_eye", eye), ("whisper_portal", portal)):
    make().resize((256, 256), Image.NEAREST).save(os.path.join(out, name + ".png"))
if len(sys.argv) > 1:                             # лист для просмотра на бумаге
    s = Image.new("RGB", (3 * 520, 520), (222, 205, 170))
    for i, name in enumerate(("whisper_runes", "whisper_eye", "whisper_portal")):
        p = Image.open(os.path.join(out, name + ".png")).resize((512, 512), Image.NEAREST)
        s.paste(p, (i * 520 + 4, 4), p)
    s.save(sys.argv[1])
