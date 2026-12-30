# -*- coding: utf-8 -*-
"""Грязный алюментум и Фокус Распада. Основа взята у родни из Таумкрафта (алюментум, набалдашник),
перекрашена и дорисована; знаки улучшений свои.
Запуск: python tools/gen_rad_magic.py <jar порта Таумкрафта>"""
import io, math, os, random, sys, zipfile
from PIL import Image
RES = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src/main/resources/assets/unboundtech")
KIN = zipfile.ZipFile(sys.argv[1])

def kin(name): return Image.open(io.BytesIO(KIN.read("assets/thaumcraft/textures/items/%s.png" % name))).convert("RGBA")
def light(c): return (c[0] * 3 + c[1] * 6 + c[2]) / 2550.0
def ramp(tones, v):
    return tones[min(len(tones) - 1, int(v * len(tones)))]
def save(img, name):
    path = os.path.join(RES, "textures", name + ".png"); os.makedirs(os.path.dirname(path), exist_ok=True); img.save(path); print(name)

def alumentum():
    """Уголёк с тем же язычком пламени, но пламя зелёное, а бока в мясе."""
    img = kin("alumentum"); px = img.load()
    fire = [(22, 26, 14), (36, 66, 18), (60, 124, 26), (104, 196, 40), (176, 244, 92), (234, 255, 184)]
    meat = [(44, 18, 16), (82, 36, 32), (122, 58, 44), (164, 88, 62)]
    for y in range(16):
        for x in range(16):
            if px[x, y][3] < 40: continue
            v = light(px[x, y])
            low = y >= 9 and (x <= 5 or x >= 11 or y >= 14)
            px[x, y] = (ramp(meat, v * 1.25) if low and v < .8 else ramp(fire, v)) + (px[x, y][3],)
    for x, y in ((4, 11), (12, 13), (6, 14)): px[x, y] = (150, 236, 60, 255)
    save(img, "items/dirty_alumentum")

def focus():
    """Стеклянный шар, внутри трилистник."""
    img = kin("focus"); px = img.load()
    glass = [(20, 30, 12), (38, 58, 18), (62, 92, 26), (96, 136, 36), (140, 184, 58), (206, 236, 130)]
    for y in range(16):
        for x in range(16):
            if px[x, y][3] > 40: px[x, y] = ramp(glass, min(.99, light(px[x, y]) * 1.35)) + (px[x, y][3],)
    leaf = """...YYYY...
...YYYY...
....YY....
..........
....WW....
....WW....
.YY....YY.
YYYY..YYYY
.YYY..YYY.
..Y....Y..""".split("\n")
    for y in range(16):   # под знаком стекло темнее, чтобы он читался
        for x in range(16):
            if px[x, y][3] > 40 and math.hypot(x - 7.5, y - 7.5) < 5.2: px[x, y] = tuple(int(c * .62) for c in px[x, y][:3]) + (px[x, y][3],)
    for y, row in enumerate(leaf):
        for x, c in enumerate(row):
            if c != ".": px[x + 3, y + 3] = ((255, 255, 214) if c == "W" else (232, 244, 84) if y < 7 else (186, 214, 48)) + (255,)
    save(img, "items/focus_decay")

def dot(px, x, y, rad, tones, r):
    for j in range(32):
        for i in range(32):
            d = math.hypot(i - x, j - y) / rad + r.uniform(-.08, .08)
            if d < 1: px[i, j] = tones[min(len(tones) - 1, int((1 - d) * len(tones)))] + (255,)

def dust():
    r = random.Random(4); img = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); px = img.load()
    tones = [(34, 58, 16), (62, 108, 24), (104, 168, 38), (164, 222, 74), (226, 250, 160)]
    for x, y, rad in ((9, 20, 7), (22, 21, 8), (15, 13, 8), (24, 11, 4), (6, 11, 3), (15, 23, 6)): dot(px, x, y, rad, tones, r)
    for _ in range(12): px[r.randrange(2, 30), r.randrange(2, 30)] = (190, 240, 90, 255)
    save(img, "foci/decay_dust")

def downpour():
    r = random.Random(9); img = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); px = img.load()
    tones = [(40, 74, 18), (98, 170, 34), (196, 244, 100), (246, 255, 210)]
    for x, y, n in ((9, 12, 9), (18, 20, 14), (26, 13, 9)):
        for i in range(n):
            for w in range(-1, 2):
                a, b = x - (n - i) // 3 + w, y - n + i
                if 0 <= a < 32 and 0 <= b < 32 and (w == 0 or i > n // 2): px[a, b] = tones[2 if w == 0 else 0] + (255,)
        dot(px, x, y, 4.2, tones, r)
    for x in range(4, 29):   # щит, который ливень пробивает
        if x not in (16, 17, 18, 19): px[x, 27] = (150, 158, 170, 255); px[x, 28] = (84, 90, 104, 255)
    save(img, "foci/decay_downpour")

for name in ("dirty_alumentum", "focus_decay"):
    with open(os.path.join(RES, "models/item", name + ".json"), "w", newline="\n") as f:
        f.write('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "unboundtech:items/%s"\n  }\n}\n' % name)
alumentum(); focus(); dust(); downpour()
