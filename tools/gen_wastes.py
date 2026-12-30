# -*- coding: utf-8 -*-
"""Гниющие Пустоши: блоки, растения, вода, споровый мешок и их модели. Всё своё.
Запуск: python tools/gen_wastes.py"""
import json, math, os, random
from PIL import Image
RES = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src/main/resources/assets/unboundtech")
S = 16
CLEAR = (0, 0, 0, 0)

def save(img, name):
    path = os.path.join(RES, "textures", name + ".png"); os.makedirs(os.path.dirname(path), exist_ok=True); img.save(path)

def dump(data, *path):
    path = os.path.join(RES, *path); os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as out: json.dump(data, out, indent=2)

def blank(colour=CLEAR): return Image.new("RGBA", (S, S), colour if len(colour) == 4 else colour + (255,))
def put(px, x, y, c): px[x % S, y % S] = c if len(c) == 4 else c + (255,)

def clump(r, x, y, n):
    """Пятно из n соседних пикселей."""
    spot = [(x, y)]
    while len(spot) < n:
        a, b = r.choice(spot); dx, dy = r.choice(((1, 0), (-1, 0), (0, 1), (0, -1)))
        if (a + dx, b + dy) not in spot: spot.append((a + dx, b + dy))
    return spot

def dirt():
    """Комки: у каждого светлая верхушка и тень снизу; кое-где уголь и ржавый камешек."""
    for k in range(3):
        r = random.Random(40 + k); img = blank((97, 92, 84)); px = img.load()
        for _ in range(11):
            for x, y in clump(r, r.randrange(S), r.randrange(S), r.randint(3, 6)): put(px, x, y, (82, 77, 71))
        for _ in range(12):
            x, y, n = r.randrange(S), r.randrange(S), r.randint(2, 3)
            for i in range(n):
                put(px, x + i, y, (121, 116, 106)); put(px, x + i, y + 1, (108, 103, 94))
            for i in range(n): put(px, x + i, y + 2, (64, 59, 55))
        for _ in range(4): put(px, r.randrange(S), r.randrange(S), (45, 41, 40))
        for _ in range(3): put(px, r.randrange(S), r.randrange(S), (146, 142, 131))
        if k:
            x, y = r.randrange(S), r.randrange(S)
            put(px, x, y, (139, 88, 56)); put(px, x + 1, y, (116, 70, 46)); put(px, x, y + 1, (74, 48, 38))
        save(img, "blocks/ashen_dirt_%d" % k)

def stone():
    """Камень плыл и застыл: наплывы с блестящей кромкой, между ними тёмные швы."""
    for k in range(3):
        r = random.Random(70 + k); img = blank(); px = img.load()
        seeds = [(r.randrange(S), r.randrange(S), r.choice(((86, 84, 86), (97, 95, 96), (78, 75, 79)))) for _ in range(5)]
        def cell(x, y):
            d = lambda a, b: min(abs(a - b), S - abs(a - b))
            return min(range(5), key=lambda i: math.hypot(d(x, seeds[i][0]), 1.5 * d(y, seeds[i][1])))
        grid = [[cell(x, y) for x in range(S)] for y in range(S)]
        for y in range(S):
            for x in range(S):
                me = grid[y][x]; c = seeds[me][2]
                if grid[(y + 1) % S][x] != me: c = (62, 59, 63)
                elif grid[y - 1][x] != me: c = (112, 109, 109) if r.random() < .6 else (101, 98, 99)
                elif grid[y][(x + 1) % S] != me: c = (70, 67, 71)
                put(px, x, y, c)
        for _ in range(5):
            x, y = r.randrange(S), r.randrange(S); put(px, x, y, (60, 57, 61)); put(px, x, y + 1, (104, 101, 101))
        if k == 1:
            x, y = r.randrange(S), r.randrange(S)
            for i in range(3): put(px, x + i, y + i // 2, (124, 79, 52))
        save(img, "blocks/scorched_stone_%d" % k)

def slag():
    """Застывшие капли металла: блик, тело, тень, поры и ржавчина в швах."""
    for k in range(2):
        r = random.Random(90 + k); img = blank((40, 35, 36)); px = img.load()
        for _ in range(7): put(px, r.randrange(S), r.randrange(S), (112, 64, 40))
        drops = [(1, 1, 3), (8, 0, 2), (12, 4, 3), (5, 6, 3), (0, 9, 2), (10, 10, 3), (4, 12, 2), (15, 11, 1), (7, 3, 1), (15, 0, 1), (8, 14, 1)]
        for a, b, rad in drops:
            a += r.randint(0, 1) + 5 * k; b += r.randint(0, 1) + 3 * k; warm = r.random() < .35
            body, lit, dark = ((104, 88, 80), (164, 138, 118), (66, 52, 48)) if warm else ((88, 87, 92), (158, 157, 160), (57, 55, 60))
            for dx in range(-rad, rad + 1):
                for dy in range(-rad, rad + 1):
                    if dx * dx + dy * dy > rad * rad + .6: continue
                    side = dx + dy
                    put(px, a + dx, b + dy, lit if side <= -rad and side > -rad - 2 else dark if side >= rad else body)
            if rad > 1: put(px, a - 1, b - 1, (205, 203, 200)); put(px, a + 1, b, (38, 34, 36))
        save(img, "blocks/slag_block_%d" % k)

def ash():
    """Хлопья: светлые чешуйки с тенью и редкие недогоревшие крошки."""
    r = random.Random(17); img = blank((158, 156, 151)); px = img.load()
    for _ in range(15):
        x, y = r.randrange(S), r.randrange(S)
        for a, b in clump(r, x, y, r.randint(2, 4)): put(px, a, b, (180, 178, 172))
        put(px, x, y + 1, (131, 128, 125))
    for _ in range(9): put(px, r.randrange(S), r.randrange(S), (143, 140, 136))
    for _ in range(6): put(px, r.randrange(S), r.randrange(S), (203, 201, 194))
    for _ in range(4): put(px, r.randrange(S), r.randrange(S), (84, 79, 77))
    save(img, "blocks/ash_layer")

def brick():
    """Кирпич из пепла: ряды по 4, у каждого кирпича фаска и свой тон."""
    r = random.Random(23); img = blank((71, 68, 66)); px = img.load()
    for row in range(4):
        for at in range(2):
            tone = r.choice(((126, 122, 116), (117, 113, 109), (134, 129, 121))); left = at * 8 + (4 if row % 2 else 0)
            for dx in range(7):
                for dy in range(3):
                    k = 24 if dy == 0 else -22 if dy == 2 else 0
                    if dx == 0 and dy: k += 9
                    if dx == 6: k -= 14
                    put(px, left + dx, row * 4 + dy, tuple(c + k for c in tone))
            put(px, left + r.randint(1, 5), row * 4 + 1, (92, 87, 83)); put(px, left + r.randint(1, 5), row * 4 + 1, (160, 155, 146))
            if r.random() < .3: put(px, left + r.randint(1, 5), row * 4 + 2, (118, 72, 48))
    save(img, "blocks/ash_brick")

def crust():
    """Корка: лепёшки с тёмным краем, внутри яркие натёки; между лепёшками видна земля."""
    for k in range(2):
        r = random.Random(120 + k); img = blank(); px = img.load()
        spots = ((5, 5, 5.2), (12, 11, 4.4), (4, 13, 3.0), (13, 3, 2.7)) if k == 0 else ((8, 9, 5.8), (2, 3, 2.8), (14, 2, 2.6), (2, 14, 2.4))
        skin = set()
        for a, b, rad in spots: skin.update((x % S, y % S) for x, y in clump(r, int(a), int(b), int(rad * rad * 2.6)))
        for x, y in skin:
            rim = sum(((x + dx) % S, (y + dy) % S) not in skin for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            put(px, x, y, (38, 62, 24) if rim > 1 else (66, 106, 30) if rim else (98, 156, 38))
        inner = sorted(p for p in skin if all(((p[0] + dx) % S, (p[1] + dy) % S) in skin for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))))
        for x, y in r.sample(inner, len(inner) // 5):
            put(px, x, y, (178, 240, 74))
            if (x, (y + 1) % S) in inner: put(px, x, y + 1, (58, 96, 28))
        for x, y in r.sample(inner, 4): put(px, x, y, (228, 255, 150))
        for x, y in r.sample(sorted(skin), 8): put(px, x, y, (112, 92, 50))
        save(img, "blocks/rad_crust_%d" % k)

def water():
    """Муть: плёнка с разводами медленно ходит по кругу; кадров 16."""
    frames = 16; img = Image.new("RGBA", (S, S * frames)); px = img.load(); r = random.Random(6)
    bits = [(r.randrange(S), r.randrange(S), r.randrange(frames)) for _ in range(7)]
    for f in range(frames):
        t = 2 * math.pi * f / frames
        for y in range(S):
            for x in range(S):
                u, v = 2 * math.pi * x / S, 2 * math.pi * y / S
                h = math.sin(u + 1.3 * math.sin(v + t)) + math.sin(2 * v + math.sin(u - t) * 1.2) * .7 + .5 * math.sin(u * 2 - v + t)
                px[x, y + f * S] = ((60, 72, 26) if h < -.75 else (84, 98, 32) if h < .35 else (112, 128, 40) if h < 1.15 else (164, 178, 66)) + (226,)
        for x, y, at in bits:
            if (f - at) % frames < 6: px[x, y + f * S] = (206, 232, 96, 236)
    save(img, "blocks/contaminated_water")
    dump({"animation": {"frametime": 4}}, "textures", "blocks", "contaminated_water.png.mcmeta")

def art(name, tone, *rows):
    """Рисунок строками: точка пусто, буква из палитры."""
    img = blank(); px = img.load()
    assert len(rows) == S and all(len(row) == S for row in rows), (name, [len(row) for row in rows])
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": put(px, x, y, tone[c])
    save(img, name)

def plants():
    dry = dict(k=(58, 50, 42), d=(92, 80, 64), m=(128, 113, 90), l=(166, 150, 120), r=(136, 84, 50))
    art("blocks/dead_grass", dry,
        "................", "...........l....", "....l......m....", "....m.....lm....",
        "....ml....m...l.", ".l...m...lm..lm.", ".ml..m...m...m..", "..m..ml.dm..lm..",
        "..ml..m.dm.lm...", "...m..m.dmrm..l.", "l..dm.dmdmmd.lm.", ".m.dmmdmdmdlmm..",
        ".dm.dmdddmdmd...", "..dmddkddkdmd...", "...kddkdkkddk...", "....kkkkkkkk....")
    glow = dict(k=(30, 40, 22), d=(56, 74, 32), m=(88, 112, 42), g=(120, 188, 44), l=(182, 240, 86), w=(238, 255, 178), b=(96, 82, 60))
    art("blocks/rad_bloom", glow,
        "................", ".....g..........", "....glg....g....", "...glwlg..glg...",
        "....glgk.glwlg..", ".....gd...glg...", ".....d....kd....", "..g...d...d.....",
        ".glg..dm..d.....", "glwlg..d.dm.dm..", ".glgk..dmd.dmd..", "..d..m.dmdmmd...",
        "..kd.mmdmdmd....", "...kdmddmdd.....", "....bddkdkdb....", "....bbkkkkbb....")
    rope = dict(k=(28, 32, 24), d=(48, 58, 36), m=(76, 90, 48), l=(112, 128, 66), g=(138, 210, 58), r=(110, 68, 46))
    art("blocks/tendril_vine", rope,
        "....kd....dk....", "....dm....md....", "...kdl....mlk...", "...dmk....kmd...",
        "..kml......dmk..", "..dmd..g...kmd..", "..kmlk.d..dmlk..", "...dmd.mk.kmd...",
        "...kmlkdmkdmk...", "....dmdkmdmd....", "....kmld.lmk....", "..g..dmdkmd.....",
        "..dk.kmlkmk..g..", "..kmkdmd.dmkdd..", "...kmmdk.kdmmk..", "....kd....dk....")
    skin = dict(k=(36, 34, 24), d=(74, 82, 38), m=(108, 122, 48), l=(148, 160, 72), g=(170, 226, 70), w=(226, 250, 148), b=(82, 66, 48), s=(136, 118, 90))
    art("blocks/bloatcap_top", skin,
        "kdddddkddddkdddk", "dmmlmmmmdmmmmmld", "dmggmmlmmmmggmmd", "dlgwgmmmdmgwgmmd",
        "dmmggmmmmmmggmlk", "kmmmmmdmmlmmmmmd", "dmlmmmmmgggmmdmd", "dmmmdmmgwwggmmmd",
        "dmmmmlmggwggmmmk", "kdmmmmmmgggmmlmd", "dmmggmmmmmmmmmmd", "dmgwggmdmmmggmmd",
        "dlmgggmmmlmgwgmd", "dmmmmmmmmmmmgmmk", "dmmldmmmdmmmmlmd", "kdddkddddddkdddk")
    art("blocks/bloatcap_side", skin,
        "dlmmllmmmlmmlmmd", "mmgmmmmlmmmmggmm", "mgwgmmdmmmmgwggm", "mmggmmmmmgmmggmm",
        "dmmmmlmmgwgmmmmd", "dmdmmmmmmgmmdmmd", "kdmmdmmmmmmmmmdk", "kkdddmddddmdddkk",
        "bskbsbbsbbskbsbb", "sbbssbkbssbbssbk", "bsbbsbbsbbsbbsbb", "bskbbsbbsbkbsbbs",
        "ssbbsbbssbbsbbsb", "bsbksbbsbbsksbbs", "bbsbbskbbsbbsbkb", "kbbkbbkbkbbkbbkb")
    sac = dict(k=(34, 34, 22), d=(70, 80, 34), m=(106, 122, 46), l=(150, 166, 74), g=(168, 226, 68), w=(230, 252, 152), b=(98, 74, 50), s=(150, 122, 82))
    art("items/spore_sac", sac,
        "................", "......kk.kk.....", ".....ksskbsk....", "......kbbbk.....",
        ".....kkssbkk....", "....kdmbbmddk...", "...kdmllmmmgdk..", "..kdmlggmmgwgdk.",
        "..kmllgwgmmgmdk.", "..kmlmmgmmmmmdk.", "..kmmgmmmggmmdk.", "..kdmwgmmgwgddk.",
        "...kdgmmmmgmdk..", "....kddmmmddk...", ".....kkkkkkk....", "................")

def trunk():
    """Кора слезла полосами: под ней светлая сухая древесина."""
    r = random.Random(31); img = blank(); px = img.load(); tones = []
    while len(tones) < S:
        bark = len(tones) // 3 % 2 == 0; tones += [bark] * r.choice((2, 3))
    for x in range(S):
        bark = tones[x]; edge = tones[(x + 1) % S] != bark
        base = (84, 78, 72) if bark else (138, 130, 117)
        for y in range(S):
            c = tuple(v - 30 for v in base) if edge and bark else base
            put(px, x, y, c)
        for _ in range(3):
            y, n = r.randrange(S), r.randint(2, 5); k = r.choice((18, -20)) if not bark else r.choice((14, -22))
            for i in range(n): put(px, x, y + i, tuple(v + k for v in base))
    for x, y in ((4, 5), (11, 12)):
        for dx, dy, c in ((0, 0, (36, 31, 29)), (1, 0, (36, 31, 29)), (0, 1, (52, 46, 42)), (1, 1, (52, 46, 42)), (0, -1, (160, 151, 136)), (1, -1, (160, 151, 136)), (-1, 0, (70, 63, 57)), (2, 0, (70, 63, 57))): put(px, x + dx, y + dy, c)
    save(img, "blocks/dead_trunk")
    img = blank(); px = img.load()
    for y in range(S):
        for x in range(S):
            ring = int(max(abs(x - 7.5), abs(y - 7.5)) + .5)
            c = (74, 68, 63) if ring == 8 else (152, 143, 128) if ring % 2 else (120, 111, 98)
            if ring < 2: c = (44, 38, 35)
            put(px, x, y, c)
    for i in range(3, 8): put(px, 8 + i - 1, 7 - i // 2, (66, 58, 52)); put(px, 7 - i, 8 + i // 3, (66, 58, 52))
    for _ in range(12):
        x, y = r.randint(2, 13), r.randint(2, 13); put(px, x, y, (170, 161, 144))
    save(img, "blocks/dead_trunk_top")

T = "unboundtech:blocks/"
def block(name, model): dump(model, "models", "block", name + ".json")
def item(name, model): dump(model, "models", "item", name + ".json")
def state(name, variants): dump({"variants": variants}, "blockstates", name + ".json")

def models():
    M = "unboundtech:"
    for name, n in (("ashen_dirt", 3), ("scorched_stone", 3), ("slag_block", 2)):
        for k in range(n): block("%s_%d" % (name, k), {"parent": "block/cube_all", "textures": {"all": "%s%s_%d" % (T, name, k)}})
        state(name, {"normal": [{"model": "%s%s_%d" % (M, name, k), "y": turn} for k in range(n) for turn in (0, 90, 180, 270)]})
        item(name, {"parent": "%sblock/%s_0" % (M, name)})
    block("ash_brick", {"parent": "block/cube_all", "textures": {"all": T + "ash_brick"}}); state("ash_brick", {"normal": {"model": M + "ash_brick"}}); item("ash_brick", {"parent": M + "block/ash_brick"})
    ash = {"texture": T + "ash_layer", "particle": T + "ash_layer"}
    for h in range(2, 16, 2): block("ash_layer_%d" % h, {"parent": "block/snow_height%d" % h, "textures": ash})
    block("ash_layer_16", {"parent": "block/cube_all", "textures": {"all": T + "ash_layer"}})
    state("ash_layer", {"layers=%d" % i: {"model": "%sash_layer_%d" % (M, i * 2)} for i in range(1, 9)}); item("ash_layer", {"parent": M + "block/ash_layer_2"})
    for k in range(2):
        t = "#t"; side = lambda f: {"uv": [0, 15, 16, 16], "texture": t}
        block("rad_crust_%d" % k, {"ambientocclusion": False, "textures": {"t": "%srad_crust_%d" % (T, k), "particle": "%srad_crust_%d" % (T, k)},
            "elements": [{"from": [0, 0, 0], "to": [16, .5, 16], "faces": {"up": {"uv": [0, 0, 16, 16], "texture": t}, "down": {"uv": [0, 0, 16, 16], "texture": t, "cullface": "down"}}},
                         {"from": [3, .5, 3], "to": [8, 1.5, 7], "faces": {f: {"uv": [4, 4, 9, 8] if f == "up" else [4, 5, 8, 6], "texture": t} for f in ("up", "north", "south", "west", "east")}},
                         {"from": [9, .5, 9], "to": [12, 1.2, 13], "faces": {f: {"uv": [9, 9, 12, 12] if f == "up" else [9, 10, 12, 11], "texture": t} for f in ("up", "north", "south", "west", "east")}}]})
    look = [{"model": "%srad_crust_%d" % (M, k), "y": turn} for k in range(2) for turn in (0, 90, 180, 270)]
    state("rad_crust", {"root=false": look, "root=true": look}); item("rad_crust", {"parent": "item/generated", "textures": {"layer0": T + "rad_crust_1"}})
    for name in ("dead_grass", "rad_bloom", "tendril_vine"):
        block(name, {"parent": "block/cross", "textures": {"cross": T + name}}); state(name, {"normal": {"model": M + name}}); item(name, {"parent": "item/generated", "textures": {"layer0": T + name}})
    def box(a, b, *skip):
        x0, y0, z0 = a; x1, y1, z1 = b; faces = {}
        for f, uv, tex in (("up", (x0, z0, x1, z1), "#top"), ("down", (x0, z0, x1, z1), "#side"), ("north", (x0, 8 - y1, x1, 8 - y0), "#side"), ("south", (x0, 8 - y1, x1, 8 - y0), "#side"), ("west", (z0, 8 - y1, z1, 8 - y0), "#side"), ("east", (z0, 8 - y1, z1, 8 - y0), "#side")):
            if f not in skip: faces[f] = {"uv": [max(0, min(16, v)) for v in uv], "texture": tex}
        return {"from": list(a), "to": list(b), "faces": faces}
    foot = box((6, 0, 6), (10, 3, 10), "up")
    for f in ("north", "south", "west", "east"): foot["faces"][f]["uv"] = [6, 9, 10, 12]
    block("bloatcap", {"parent": "block/block", "textures": {"top": T + "bloatcap_top", "side": T + "bloatcap_side", "particle": T + "bloatcap_top"},
        "elements": [foot, box((2, 2, 3), (14, 6, 13)), box((3, 2, 2), (13, 6, 14)), box((4, 6, 4), (12, 7.5, 12), "down"), box((3, 6, 9), (6, 8, 12), "down"), box((10, 6, 3), (13, 7, 6), "down")]})
    state("bloatcap", {"normal": [{"model": M + "bloatcap", "y": turn} for turn in (0, 90, 180, 270)]}); item("bloatcap", {"parent": M + "block/bloatcap"})
    block("dead_trunk", {"parent": "block/cube_column", "textures": {"end": T + "dead_trunk_top", "side": T + "dead_trunk"}})
    state("dead_trunk", {"axis=y": {"model": M + "dead_trunk"}, "axis=z": {"model": M + "dead_trunk", "x": 90}, "axis=x": {"model": M + "dead_trunk", "x": 90, "y": 90}}); item("dead_trunk", {"parent": M + "block/dead_trunk"})
    tex = {k: T + "scorched_stone_0" for k in ("bottom", "top", "side")}
    for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")): block("scorched_stairs" + suffix, {"parent": "block/" + parent, "textures": tex})
    v = {}
    for f, y in (("east", 0), ("west", 180), ("south", 90), ("north", 270)):
        for half in ("bottom", "top"):
            for shape in ("straight", "outer_right", "outer_left", "inner_right", "inner_left"):
                turn = y if shape == "straight" or (shape.endswith("right") == (half == "bottom")) else y - 90 if half == "bottom" else y + 90
                d = {"model": M + "scorched_stairs" + ("" if shape == "straight" else "_" + shape.split("_")[0])}
                if half == "top": d["x"] = 180
                if turn % 360: d["y"] = turn % 360
                if half == "top" or turn % 360: d["uvlock"] = True
                v["facing=%s,half=%s,shape=%s" % (f, half, shape)] = d
    # у перевёрнутых угловых поворот считается наоборот: правый на четверть дальше
    for f, y in (("east", 0), ("west", 180), ("south", 90), ("north", 270)):
        for shape in ("outer", "inner"):
            for hand, add in (("right", 90), ("left", 0)):
                d = {"model": M + "scorched_stairs_" + shape, "x": 180, "uvlock": True}
                if (y + add) % 360: d["y"] = (y + add) % 360
                v["facing=%s,half=top,shape=%s_%s" % (f, shape, hand)] = d
    state("scorched_stairs", v); item("scorched_stairs", {"parent": M + "block/scorched_stairs"})
    block("scorched_slab", {"parent": "block/half_slab", "textures": tex}); block("scorched_slab_top", {"parent": "block/upper_slab", "textures": tex})
    state("scorched_slab", {"half=%s,plain=%s" % (h, p): {"model": M + "scorched_slab" + ("_top" if h == "top" else "")} for h in ("bottom", "top") for p in ("true", "false")})
    state("scorched_slab_double", {"plain=%s" % p: {"model": M + "scorched_stone_0"} for p in ("true", "false")}); item("scorched_slab", {"parent": M + "block/scorched_slab"})
    dump({"forge_marker": 1, "variants": {"normal": {"model": "forge:fluid", "custom": {"fluid": "contaminated_water"}}}}, "blockstates", "contaminated_water.json")
    item("spore_sac", {"parent": "item/generated", "textures": {"layer0": "unboundtech:items/spore_sac"}})

if __name__ == "__main__": dirt(); stone(); slag(); ash(); brick(); crust(); water(); plants(); trunk(); models()
