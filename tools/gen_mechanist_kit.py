"""Механистское исполнение вещей IC2 (docs/design/mechanist_gear.md).

Берёт текстуры из jar IC2 и перекрашивает: вороная сталь, латунный кант,
янтарные огни, шестерня на груди. Результат — дериватив, в репозиторий не идёт.

Запуск: python tools/gen_mechanist_kit.py [ic2.jar] [--sheet лист.png]
"""
import colorsys, io, json, os, sys, zipfile
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/unboundtech")
args = sys.argv[1:]
sheet = args.pop(args.index("--sheet") + 1) if "--sheet" in args else None
args = [a for a in args if a != "--sheet"]
JAR = zipfile.ZipFile(args[0] if args else os.path.join(ROOT, "run/ut/client/mods/ic2.jar"))
IC2 = "assets/ic2/textures/"

GUN = [(20, 19, 17), (38, 37, 32), (58, 56, 47), (82, 79, 65), (108, 104, 86), (140, 135, 112), (176, 170, 144)]
BRASS = [(70, 46, 14), (122, 84, 26), (170, 124, 40), (212, 166, 62), (244, 208, 104)]
AMBER = [(120, 44, 0), (196, 88, 4), (248, 140, 16), (255, 196, 80), (255, 236, 176)]

ICONS = {
    "bronze_helmet": "items/armor/bronze_helmet", "bronze_chestplate": "items/armor/bronze_chestplate",
    "bronze_leggings": "items/armor/bronze_leggings", "bronze_boots": "items/armor/bronze_boots",
    "nano_helmet": "items/armor/nano_helmet", "nano_chestplate": "items/armor/nano_chestplate",
    "nano_leggings": "items/armor/nano_leggings", "nano_boots": "items/armor/nano_boots",
    "quantum_helmet": "items/armor/quantum_helmet", "quantum_chestplate": "items/armor/quantum_chestplate",
    "quantum_leggings": "items/armor/quantum_leggings", "quantum_boots": "items/armor/quantum_boots",
    "alloy_chestplate": "items/armor/alloy_chestplate", "batpack": "items/armor/batpack",
    "lappack": "items/armor/lappack", "jetpack_electric": "items/armor/jetpack_electric",
    "nightvision_goggles": "items/armor/nightvision_goggles", "static_boots": "items/armor/static_boots",
    "bronze_sword": "items/tool/bronze_sword", "chainsaw": "items/tool/electric/chainsaw",
    "nano_saber": "items/tool/electric/nano_saber", "nano_saber_active": "items/tool/electric/nano_saber_active",
    "mining_laser": "items/tool/electric/mining_laser",
}
HANDHELD = {"bronze_sword", "chainsaw", "nano_saber", "nano_saber_active", "mining_laser"}
LAYERS = ["bronze_1", "bronze_2", "nano_1", "nano_2", "quantum_1", "quantum_2", "alloy_1",
          "batpack_1", "lappack_1", "jetpack_1", "nightvision_1", "rubber_1"]
CHESTS = {"bronze_chestplate", "nano_chestplate", "quantum_chestplate", "alloy_chestplate"}
BLOCKS = {
    "mech_reinforced_stone": "blocks/resource/reinforced_stone",
    "mech_reinforced_glass": "blocks/reinforced_glass",
    "mech_machine_casing": "blocks/resource/machine",
    "mech_advanced_casing": "blocks/resource/advanced_machine",
}
GEAR = ["..#..", ".###.", "##.##", ".###.", "..#.."]


def has(path):
    return IC2 + path + ".png" in JAR.namelist()


def load(path):
    return Image.open(io.BytesIO(JAR.read(IC2 + path + ".png"))).convert("RGBA")


def with_overlay(path):
    img = load(path)
    if has(path + "_overlay"):
        img.alpha_composite(load(path + "_overlay"))
    return img


def ramp(colours, k):
    return colours[max(0, min(len(colours) - 1, int(k * len(colours))))]


def stretch(img):
    """Светлые корпуса сливаются в одну ступень: растягиваем яркость перед покраской."""
    lums = [0.3 * r + 0.59 * g + 0.11 * b for r, g, b, a in img.getdata() if a]
    low, span = min(lums), max(1.0, max(lums) - min(lums))
    out = img.copy()
    out.putdata([(int(30 + (0.3 * r + 0.59 * g + 0.11 * b - low) / span * 150),) * 3 + (a,)
                 for r, g, b, a in img.getdata()])
    return out


def recolour(src):
    out = Image.new("RGBA", src.size)
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = src.getpixel((x, y))
            if not a:
                continue
            hue, sat, val = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            lum = (0.3 * r + 0.59 * g + 0.11 * b) / 255
            lamp = sat > 0.5 and val > 0.45 and not 0.02 < hue < 0.17
            colour = ramp(AMBER, val) if lamp else ramp(GUN, min(1.0, lum * 1.15 + 0.04))
            out.putpixel((x, y), colour + (a,))
    return out


def edge(img, size):
    """Латунный кант по верхнему и нижнему краю силуэта (для значков)."""
    out = img.copy()
    for top in range(0, img.height, size):
        for y in range(top, min(top + size, img.height)):
            for x in range(img.width):
                p = img.getpixel((x, y))
                if not p[3] or p[0] > 190 and p[2] < 90:
                    continue
                above = y == top or not img.getpixel((x, y - 1))[3]
                below = y == top + size - 1 or not img.getpixel((x, y + 1))[3]
                if above or below:
                    out.putpixel((x, y), ramp(BRASS, (p[0] + p[1]) / 420 + (0.25 if above else 0)) + (p[3],))
    return out


def stamp(img, left, top, unit=1):
    for j, row in enumerate(GEAR):
        for i, c in enumerate(row):
            for u in range(unit * unit):
                at = (left + i * unit + u % unit, top + j * unit + u // unit)
                if c == "#" and img.getpixel(at)[3]:
                    img.putpixel(at, BRASS[3 if j < 2 else 2] + (255,))


def bands(img, name):
    """Кант по низу граней развёртки и по верху шлема."""
    s = img.width // 64
    rows = [15] + ([31] if name.endswith("_1") else [31, 21])
    for row in rows:
        for x in range(img.width):
            for dy in range(s):
                y = row * s + dy
                if y < img.height and img.getpixel((x, y))[3]:
                    img.putpixel((x, y), BRASS[2 if (x // s) % 4 else 4] + (255,))


def save(img, *path):
    target = os.path.join(ASSETS, *path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    img.save(target)


def write(data, *path):
    target = os.path.join(ASSETS, *path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    with open(target, "w", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps(data, indent=2) + "\n")


shown = []
for name, path in ICONS.items():
    src = with_overlay(path)
    img = edge(recolour(src), src.width)
    if name in CHESTS:
        u = max(1, src.width // 16)
        stamp(img, 5 * u + u // 2, 6 * u, u)
    save(img, "textures", "items", "mech", name + ".png")
    if IC2 + path + ".png.mcmeta" in JAR.namelist():
        with open(os.path.join(ASSETS, "textures/items/mech", name + ".png.mcmeta"), "wb") as f:
            f.write(JAR.read(IC2 + path + ".png.mcmeta"))
    write({"parent": "item/handheld" if name in HANDHELD else "item/generated",
           "textures": {"layer0": "unboundtech:items/mech/" + name}}, "models", "item", "mech", name + ".json")
    shown.append((src, img))
for name in LAYERS:
    src = with_overlay("armor/" + name)
    img = recolour(src)
    bands(img, name)
    s = img.width // 64
    if name in ("bronze_1", "nano_1", "quantum_1", "alloy_1"):
        stamp(img, 22 * s, 22 * s, s)
    save(img, "textures", "models", "armor", "mech_" + name + ".png")
    shown.append((src, img))
for name, path in BLOCKS.items():
    src = load(path).crop((0, 0, 16, 16)) if load(path).width == 16 else load(path)
    img = recolour(stretch(src) if name.endswith("casing") else src)
    w = img.width
    if name == "mech_advanced_casing":
        for i in range(3, w - 3):
            for x, y in ((i, 1), (i, w - 2), (1, i), (w - 2, i)):
                img.putpixel((x, y), BRASS[1 + i % 2] + (255,))
    for x, y in ((1, 1), (w - 3, 1), (1, w - 3), (w - 3, w - 3)):
        for dx, dy, tone in ((0, 0, 4), (1, 0, 3), (0, 1, 2), (1, 1, 1)):
            img.putpixel((x + dx, y + dy), BRASS[tone] + (255,))
    save(img, "textures", "blocks", name + ".png")
    write({"parent": "block/cube_all", "textures": {"all": "unboundtech:blocks/" + name}},
          "models", "block", name + ".json")
    write({"variants": {"normal": {"model": "unboundtech:" + name}}}, "blockstates", name + ".json")
    write({"parent": "unboundtech:block/" + name}, "models", "item", name + ".json")
    shown.append((src, img))

if sheet:
    cols = 6
    board = Image.new("RGBA", (cols * 280, ((len(shown) + cols - 1) // cols) * 140), (150, 150, 150, 255))
    for n, pair in enumerate(shown):
        for side, img in enumerate(pair):
            wide = img.width >= img.height * 2
            big = img.crop((0, 0, img.width, img.width if not wide else img.height))
            big = big.resize((128, 64 if wide else 128), Image.NEAREST)
            board.alpha_composite(big, (n % cols * 280 + side * 134, n // cols * 140))
    board.save(sheet)
print("готово:", len(ICONS), "значков,", len(LAYERS), "слоёв,", len(BLOCKS), "блока")
