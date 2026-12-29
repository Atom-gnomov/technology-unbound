# -*- coding: utf-8 -*-
"""Рад-гроза: шкура мутантов, зелёный дождь, плоть и щелчок счётчика. Всё своё.
Запуск: python tools/gen_radiation.py"""
import math, os, random
import numpy as np
from PIL import Image
import soundfile as sf
RES = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src/main/resources/assets/unboundtech")
S = 64

def save(img, name):
    path = os.path.join(RES, "textures", name + ".png"); os.makedirs(os.path.dirname(path), exist_ok=True); img.save(path); print(name, img.size)

def ash():
    """Пепельная корка: крупные пятна с тёмным краем и трещинами, между ними видна прежняя шкура."""
    r = random.Random(11); img = Image.new("RGBA", (S, S), (38, 44, 34, 92)); px = img.load()
    spots = [(r.randrange(S), r.randrange(S), r.uniform(3, 7.5), r.random()) for _ in range(26)]
    dist = lambda a, b: min(abs(a - b), S - abs(a - b))
    for y in range(S):
        for x in range(S):
            best = min(((math.hypot(dist(x, a), dist(y, b)) + r.uniform(-.8, .8)) / rad, tone) for a, b, rad, tone in spots)
            if best[0] < .82:
                base = [(92, 96, 80), (72, 78, 64), (110, 110, 90)][int(best[1] * 3)]; k = r.choice((-10, 0, 0, 8))
                px[x, y] = tuple(max(0, c + k) for c in base) + (205,)
            elif best[0] < 1.0: px[x, y] = (24, 30, 20, 215)
            elif r.random() < .12: px[x, y] = (58, 66, 46, 150)
    save(img, "entity/mutation_ash")

def veins():
    """Прожилки: ветвятся, у ствола светлая сердцевина и зелёный край."""
    r = random.Random(5); core, edge = set(), set()
    def grow(x, y, a, n, thick):
        for _ in range(n):
            core.add((int(x) % S, int(y) % S, thick))
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if thick or r.random() < .3: edge.add((int(x + dx) % S, int(y + dy) % S))
            a += r.uniform(-.55, .55); x += math.cos(a); y += math.sin(a)
            if thick and r.random() < .13: grow(x, y, a + r.choice((-1, 1)) * r.uniform(.7, 1.3), r.randint(4, 10), 0)
    for i in range(16): grow(i % 4 * 16 + r.randrange(16), i // 4 * 16 + r.randrange(16), r.uniform(0, 6.28), r.randint(11, 19), 1)   # по одной на клетку 4x4, без пустых мест
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0)); px = img.load()
    for x, y in edge: px[x, y] = (46, 128, 22, 190)
    for x, y, t in sorted(core, key=lambda c: c[2]): px[x, y] = (198, 255, 96, 255) if t else (104, 214, 40, 240)
    save(img, "entity/mutation_veins")

def rain():
    r = random.Random(3); img = Image.new("RGBA", (64, 256), (0, 0, 0, 0)); px = img.load()
    for _ in range(30):
        x, y, n, tone = r.randrange(64), r.randrange(256), r.randint(7, 22), r.choice(((118, 196, 44), (150, 224, 62), (84, 150, 36)))
        for i in range(n): px[x, (y + i) % 256] = tone + (int(40 + 110 * i / n),)
        px[x, (y + n) % 256] = (200, 245, 120, 170)
    save(img, "environment/rad_rain")

FLESH = """................
..........kkk...
...kkk...krRrk..
..krRrkkkrRRrk..
..kRRgRrrRgrk...
.krRgGrRRgGrk...
.kdRrGgrgGrrrk..
.krRRrGGWgRRRrk.
..kbrRrWGrRdRRk.
..kbrRgGrGRRdrk.
.kbbrgGrrgGrRrk.
.kwbrrRRrrgbrbk.
..kwbbrRrbbkbk..
...kkwbbbbk.kk..
.....kkkkk......
................"""
def flesh():
    tone = dict(k=(38, 22, 20), r=(120, 58, 44), R=(158, 84, 60), d=(82, 36, 32), b=(94, 46, 38), w=(206, 190, 150), g=(66, 168, 32), G=(120, 232, 48), W=(224, 255, 150))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); px = img.load()
    for y, row in enumerate(FLESH.split("\n")):
        for x, c in enumerate(row):
            if c != ".": px[x, y] = tone[c] + (255,)
    save(img, "items/glowing_flesh")

def clicks():
    """Разряд трубки счётчика: короткий сухой щелчок и звон корпуса."""
    sr = 44100
    for k in range(3):
        rnd = np.random.RandomState(20 + k); t = np.arange(int(sr * .045)) / sr
        x = rnd.randn(len(t)) * np.exp(-t / .0009) + .5 * np.sin(2 * np.pi * (2300 + 260 * k) * t) * np.exp(-t / .004) + .25 * np.sin(2 * np.pi * (5200 - 400 * k) * t) * np.exp(-t / .002)
        x = x / np.abs(x).max() * .8; x[-200:] *= np.linspace(1, 0, 200)
        sf.write(os.path.join(RES, "sounds", "geiger_click_%d.ogg" % (k + 1)), x.astype("float32"), sr, format="OGG", subtype="VORBIS")
    print("geiger_click x3")

if __name__ == "__main__": ash(); veins(); rain(); flesh(); clicks()
