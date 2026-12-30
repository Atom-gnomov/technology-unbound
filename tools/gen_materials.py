# -*- coding: utf-8 -*-
"""Промежуточные материалы (`docs/design/materials.md`): Таум-углеродная ткань,
Вис-кристалл, Вис-катушка, Таум-нановолокно, Квант-пустотная пластина и
Ихор-квантовая ткань, 32x32. Ткань берёт очертания у ткани IC2, кристалл рисуется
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


COPPER = [(74, 32, 16), (122, 58, 28), (172, 92, 44), (214, 134, 72), (244, 184, 122)]
STEEL = [(38, 40, 46), (66, 70, 80), (104, 110, 122), (150, 157, 168), (206, 212, 220)]
VOID = [(14, 8, 24), (28, 16, 46), (46, 28, 74), (70, 46, 108), (104, 74, 150)]
IRID = [(70, 78, 88), (112, 124, 134), (158, 172, 180), (204, 216, 220), (244, 250, 250)]
GOLD = [(98, 48, 8), (158, 88, 14), (212, 138, 26), (246, 190, 58), (255, 236, 150)]
QUANT = [(12, 60, 92), (30, 120, 164), (92, 206, 236), (214, 250, 255)]
NANO = (96, 236, 110)


def outline(im, colour):
    """Тёмный край по силуэту, по одной точке."""
    px = im.load()
    solid = {(x, y) for x in range(32) for y in range(32) if px[x, y][3]}
    for x, y in solid:
        if any((x + a, y + b) not in solid for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            px[x, y] = colour + (255,)
    return im


def coil(frame):
    """Сердечник наискось, медные витки через один с нитью виса; огонёк бежит по нити."""
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            along, across = (x - y) / 1.4142, (x + y - 31) / 1.4142
            if abs(along) <= 17.5 and abs(across) <= 3.2:                       # сердечник
                px[x, y] = STEEL[max(0, min(4, int(3.4 - across * .75)))] + (255,)
            if 14.2 < abs(along) <= 16.2 and abs(across) <= 5.6:                # щёчки катушки
                px[x, y] = STEEL[4 if across < -3 else 2 if across < 2 else 1] + (255,)
            if abs(along) <= 13.6 and abs(across) <= 8.2 - .012 * along * along:
                turn = int((along + across * .28 + 40) // 2.6)                  # витки чуть скошены
                edge = (along + across * .28 + 40) % 2.6
                tone = 4 if across < -5 else 3 if across < -1.5 else 2 if across < 3.5 else 1
                if edge < .8:
                    tone = max(0, tone - 2)
                if turn % 3 == 1:
                    lit = (turn // 3 + frame) % 4 == 0
                    px[x, y] = ((246, 226, 255) if lit and tone > 1 else THAUM[min(4, tone + (1 if lit else 0))]) + (255,)
                else:
                    px[x, y] = COPPER[tone] + (255,)
    outline(im, (30, 16, 20))
    for i, (x, y) in enumerate(((4, 21), (3, 22), (3, 23), (4, 24), (21, 4), (22, 3), (23, 3), (24, 4))):
        px[x, y] = COPPER[3 if i % 4 < 2 else 1] + (255,)                       # выводы
    return im


def weave():
    """Рулон: сверху намотка с торца, вниз спадает край с сотами и зелёными узлами."""
    im = Image.new("RGBA", (32, 32))
    px = im.load()

    def cloth(u, v, light):
        row = v // 3
        cell = (u + (row % 2) * 2) % 4
        if v % 3 == 0 and cell != 0:
            return THAUM[max(0, min(4, 2 + light))]
        if cell == 0:
            return NANO if (u // 4 + row * 3) % 7 == 0 and v % 3 == 1 else THAUM[max(0, min(4, 1 + light))]
        return CARBON[max(0, min(4, 2 + light - (1 if cell == 3 else 0)))]
    for y in range(4, 14):                                                      # валик
        for x in range(4, 28):
            light = (1, 2, 1, 1, 0, 0, -1, -1, -2, -2)[y - 4]
            px[x, y] = cloth(x, y, light) + (255,)
    for y in range(14, 30):                                                     # свисающий край
        for x in range(7, 28):
            sway = int(1.6 * __import__("math").sin(y * .5 + x * .16))
            if x < 7 + max(0, sway) or y > 27 + (x // 3) % 2:
                continue
            fold = (x + y // 5) % 9
            light = 1 if fold in (2, 3) else -1 if fold in (6, 7) else 0
            px[x, y] = cloth(x + y // 6, y, light - (1 if y < 16 else 0)) + (255,)
    outline(im, CARBON[0])
    for y in range(3, 15):                                                      # торец с намоткой
        for x in range(1, 9):
            r = ((x - 4.5) / 3.6) ** 2 + ((y - 8.6) / 5.4) ** 2
            if r <= 1:
                ring = int(r ** .5 * 5)
                px[x, y] = (CARBON[0] if r > .84 else THAUM[4 if ring == 0 else 3] if ring % 2 == 0 else CARBON[2]) + (255,)
    return im


def plate(frame):
    """Скошенная пластина: иридиевая рама с заклёпками, внутри пустотный металл с трещиной."""
    im = Image.new("RGBA", (32, 32))
    px = im.load()
    rnd = random.Random(5)
    crack = [(10, 21), (11, 20), (12, 20), (13, 19), (13, 18), (14, 17), (15, 17), (16, 16), (17, 15), (17, 14),
             (18, 13), (19, 13), (20, 12), (21, 11), (15, 18), (16, 19), (17, 20), (18, 20), (14, 14), (13, 13),
             (15, 15), (19, 16), (20, 16)]
    for y in range(3, 29):
        for x in range(3, 29):
            cut = min(x - 3 + y - 3, 28 - x + 28 - y, x - 3 + 28 - y, 28 - x + y - 3)
            if cut < 4:
                continue
            rim = min(x - 3, y - 3, 28 - x, 28 - y, (cut - 4) * .8)
            if rim < 4:
                lit = x - 3 < 4 and y < 24 or y - 3 < 4
                tone = (3 if lit else 1) + (1 if rim < 1.2 and lit else 0) - (1 if rim >= 3 else 0)
                if rnd.random() < .12:
                    tone = max(0, tone - 1)
                px[x, y] = IRID[tone] + (255,)
            else:
                n = rnd.random()
                tone = 3 if x + y < 24 and n < .55 else 2 if n < .7 else 1
                px[x, y] = VOID[tone] + (255,)
    for x, y in ((8, 5), (22, 5), (5, 9), (26, 9), (5, 22), (26, 22), (8, 26), (22, 26)):
        for a, b, c in ((0, 0, IRID[4]), (1, 0, IRID[2]), (0, 1, IRID[1]), (1, 1, IRID[0])):
            px[x + a, y + b] = c + (255,)
    glow = (.45, .75, 1.0, .75)[frame]
    for i, (x, y) in enumerate(crack):
        base = (222, 170, 255) if i < 14 else (164, 96, 226)
        px[x, y] = tuple(int(c * glow + v * (1 - glow)) for c, v in zip(base, VOID[3])) + (255,)
        if px[x, y + 1][:3] in (VOID[1], VOID[2], VOID[3]):
            px[x, y + 1] = VOID[0] + (255,)
    return outline(im, (18, 14, 30))


def ichor(frame):
    """Сложенный втрое отрез: золотая нить, по верху дорожки кванта, по складке течёт блик."""
    im = Image.new("RGBA", (32, 32))
    px = im.load()

    def thread(u, v, light):
        tone = 2 + light + (1 if (u + v) % 4 == 0 else 0) - (1 if (u - v) % 4 == 2 else 0)
        return GOLD[max(0, min(4, tone))]
    for y in range(5, 18):                                                      # верх, ромбом
        half = 13 - abs(y - 11) * 1.9
        for x in range(32):
            if abs(x - 15.5) <= half + 1:
                px[x, y] = thread(x, y, 1 if y < 11 else 0) + (255,)
    for layer in range(3):                                                      # три слоя складок
        for x in range(2, 30):
            top = 12 + int(abs(x - 15.5) * -.42) + 5 + layer * 4
            for d in range(4):
                left = x < 16
                tone = (3 if left else 2) - (0, 0, 1, 2)[d]
                shine = left and d < 2 and (x + frame * 4 + layer * 5) % 16 < 3
                px[x, top + d] = GOLD[4 if shine else max(0, tone)] + (255,)
    path = [(8, 11), (9, 11), (10, 11), (11, 10), (12, 9), (13, 9), (14, 9), (15, 9), (16, 10), (17, 11), (18, 11),
            (19, 11), (20, 11), (21, 11), (22, 11), (14, 13), (15, 13), (16, 13), (17, 12), (12, 12), (13, 13)]
    for i, (x, y) in enumerate(path):
        px[x, y] = QUANT[3 if (i + frame * 4) % 16 < 3 else 2] + (255,)
        if px[x, y + 1][:3] in GOLD:
            px[x, y + 1] = QUANT[0] + (255,)
    for x, y in ((8, 11), (22, 11), (15, 9), (14, 13)):
        px[x, y] = QUANT[3] + (255,)
    return outline(im, (66, 30, 6))


def save_strip(name, draw, count, time):
    strip = Image.new("RGBA", (32, 32 * count))
    for i in range(count):
        strip.paste(draw(i), (0, 32 * i))
    strip.save(os.path.join(OUT, name + ".png"))
    with open(os.path.join(OUT, name + ".png.mcmeta"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"animation": {"frametime": time, "interpolate": True}}, f)
        f.write("\n")


def main():
    cloth = mesh()
    cloth.save(os.path.join(OUT, "thaum_carbon_mesh.png"))
    roll = weave()
    roll.save(os.path.join(OUT, "thaum_nanoweave.png"))
    save_strip("vis_crystal", crystal, 6, 9)
    save_strip("vis_coil", coil, 4, 5)
    save_strip("quant_void_plate", plate, 4, 14)
    save_strip("ichor_quant_cloth", ichor, 4, 8)
    if len(sys.argv) > 1:
        icons = (cloth, crystal(0), coil(0), roll, plate(2), ichor(0))
        sheet = Image.new("RGB", (330 * 3, 330 * 2), (139, 139, 139))
        for i, im in enumerate(icons):
            big = im.resize((288, 288), 0)
            at = (10 + i % 3 * 330, 34 + i // 3 * 330)
            sheet.paste(big, at, big)
            sheet.paste(im, (at[0], at[1] - 33), im)
        sheet.save(sys.argv[1])


main()
