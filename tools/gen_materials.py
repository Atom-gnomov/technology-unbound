# -*- coding: utf-8 -*-
"""Промежуточные материалы (`docs/design/materials.md`): Таум-углеродная ткань
и Вис-кристалл, 32x32. Ткань берёт очертания у ткани IC2, кристалл рисуется
гранями по очертаниям энергокристалла, внутри сидят четыре осколка.

    python tools/gen_materials.py [лист.png]
"""
import json
import os
import random
import sys

from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main",
                   "resources", "assets", "unboundtech", "textures", "items")
CARBON = [(13, 13, 16), (25, 25, 29), (38, 38, 43), (54, 54, 61), (74, 74, 83)]
THAUM = [(44, 31, 74), (74, 55, 118), (110, 86, 163), (152, 127, 205), (203, 184, 240)]
PRIMAL = [(255, 255, 126), (255, 90, 1), (60, 212, 252), (86, 210, 60), (213, 212, 236), (150, 110, 160)]


def mesh():
    """Лоскут саржевого плетения ромбом: каждая четвёртая нить таумиевая."""
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    rnd = random.Random(7)
    inside = {}
    for y in range(32):
        for x in range(32):
            u, v = x + y - 31, x - y                    # вдоль и поперёк лоскута
            if abs(u) <= 20 and abs(v) <= 19:
                inside[x, y] = (u + 20, v + 19)
    for (x, y), (u, v) in inside.items():
        warp, weft = u // 4, v // 4
        over = (warp + weft) % 4 < 2                    # какая нить сверху
        thread, along, across = (warp, v % 8, u % 4) if over else (weft, u % 8, v % 4)
        metal = thread % 4 == 1
        ramp = THAUM if metal else CARBON
        tone = 3 if across < 2 else 2
        if along in (0, 7):                             # нить ныряет под соседнюю
            tone -= 2
        elif metal and along == 3 and across < 2:
            tone = 4
        elif not metal and rnd.random() < .10:
            tone -= 1
        px[x, y] = ramp[max(0, tone)] + (255,)
    for (x, y) in inside:                               # кромка и бахрома
        near = [(x + a, y + b) in inside for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))]
        if not all(near):
            px[x, y] = (CARBON[0] if (x + y) % 6 else THAUM[2]) + (255,)
    # отогнутый угол: видна изнанка, там металла больше
    fold = [(x, y) for (x, y) in inside if x - y > 11 and x + y - 31 > -9 and x + y - 31 < 12]
    for x, y in fold:
        u = x + y
        px[x, y] = (THAUM[3 if u % 4 < 2 else 2] if u % 8 < 4 else CARBON[4 if u % 4 < 2 else 3]) + (255,)
        if x - y in (12, 13):
            px[x, y] = CARBON[0] + (255,)
        if x - y == 14:
            px[x, y] = THAUM[4 if u % 8 < 4 else 3] + (255,)
    return im


# грани: многоугольник и ступень цвета, свет слева сверху
FACETS = [([(11, 3), (20, 3), (22, 9), (9, 9)], 4), ([(11, 3), (9, 9), (4, 14), (5, 9)], 5),
          ([(20, 3), (27, 9), (27, 15), (22, 9)], 2), ([(9, 9), (4, 14), (5, 22), (10, 20)], 4),
          ([(9, 9), (22, 9), (21, 20), (10, 20)], 3), ([(22, 9), (27, 15), (27, 22), (21, 20)], 1),
          ([(5, 22), (10, 20), (12, 29), (9, 28)], 3), ([(10, 20), (21, 20), (20, 29), (12, 29)], 2),
          ([(21, 20), (27, 22), (22, 28), (20, 29)], 0)]
GLASS = [(66, 30, 110), (98, 50, 152), (134, 78, 192), (168, 112, 220), (204, 160, 242), (240, 220, 255)]
EDGE = (38, 14, 66)


def crystal(frame):
    im = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(im)
    for poly, tone in FACETS:
        d.polygon(poly, fill=GLASS[tone] + (255,))
    for poly, tone in FACETS:                           # рёбра светлее граней
        a, b = poly[0], poly[1]
        d.line([a, b], fill=GLASS[min(5, tone + 1)] + (255,))
    px = im.load()
    body = [(x, y) for x in range(32) for y in range(32) if px[x, y][3]]
    rnd = random.Random(11)
    for x, y in rnd.sample(body, 26):                   # сколы и пузырьки
        r, g, b, _ = px[x, y]
        px[x, y] = tuple(max(0, c - 24) for c in (r, g, b)) + (255,)
    # четыре осколка вокруг ядра; у каждого загорается свой цвет по очереди
    for i, (x, y, w, h) in enumerate(((12, 11, 3, 6), (18, 11, 3, 5), (11, 19, 3, 5), (17, 18, 3, 7))):
        near, far = PRIMAL[(i + frame) % 6], PRIMAL[(i + frame + 3) % 6]
        for b in range(h):
            for a in range(w):
                if (a, b) in ((0, 0), (w - 1, h - 1)):
                    continue
                c = near if a < 2 else tuple(int(k * .62) for k in near)
                if b >= h - 2:
                    c = tuple((m + n) // 2 for m, n in zip(c, far))
                px[x + a, y + b] = c + (255,)
        px[x + 1, y + 1] = (255, 255, 255, 255)
    core = [(15, 16), (16, 16), (15, 17), (16, 17)] + ([(14, 16), (17, 17), (15, 15), (16, 18)] if frame % 2 else [])
    for x, y in core:
        px[x, y] = (255, 250, 255, 255)
    for x, y in ((11, 5), (12, 5), (13, 5), (7, 11), (7, 12), (6, 13)):
        px[x, y] = (255, 255, 255, 255)
    solid = set(body)
    for x, y in body:
        if any((x + a, y + b) not in solid for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            px[x, y] = EDGE + (255,)
    return im


def main():
    cloth = mesh()
    cloth.save(os.path.join(OUT, "thaum_carbon_mesh.png"))
    strip = Image.new("RGBA", (32, 32 * 6))
    for i in range(6):
        strip.paste(crystal(i), (0, 32 * i))
    strip.save(os.path.join(OUT, "vis_crystal.png"))
    with open(os.path.join(OUT, "vis_crystal.png.mcmeta"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"animation": {"frametime": 9, "interpolate": True}}, f)
        f.write("\n")
    if len(sys.argv) > 1:
        sheet = Image.new("RGB", (1240, 420), (139, 139, 139))
        for i, im in enumerate((cloth, crystal(0), crystal(3))):
            big = im.resize((384, 384), 0)
            sheet.paste(big, (10 + i * 400, 18), big)
            sheet.paste(im, (10 + i * 400, 2), im)
        sheet.save(sys.argv[1])


main()
