# -*- coding: utf-8 -*-
"""Состояния Нано-Таума (`nano_thaum_armor.md` §8.3) из готовых текстур:
*_glow.png - только лампы и провода (слой полной яркости),
*_off.png  - та же броня с погасшими лампами.
Исходные nano_thaum_armor_{1,2}.png не меняются."""
import colorsys
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main",
                    "resources", "assets", "unboundtech", "textures", "models", "armor")


def is_lamp(r, g, b):
    h, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
    return 75 / 360.0 <= h <= 165 / 360.0 and s > 0.45 and v > 0.28


def main():
    for layer in (1, 2):
        base = Image.open(os.path.join(ROOT, "nano_thaum_armor_%d.png" % layer)).convert("RGBA")
        glow = Image.new("RGBA", base.size, (0, 0, 0, 0))
        off = base.copy()
        src, lit, dead = base.load(), glow.load(), off.load()
        count = 0
        for y in range(base.size[1]):
            for x in range(base.size[0]):
                r, g, b, a = src[x, y]
                if a < 128 or not is_lamp(r, g, b):
                    continue
                count += 1
                lit[x, y] = (r, g, b, 255)
                # погасшее стекло: рельеф остаётся, цвет уходит в тусклый металл
                tone = 22 + int(g * 0.16)
                dead[x, y] = (tone, tone + 4, tone + 3, a)
        glow.save(os.path.join(ROOT, "nano_thaum_armor_%d_glow.png" % layer))
        off.save(os.path.join(ROOT, "nano_thaum_armor_%d_off.png" % layer))
        print("layer", layer, "lamp pixels", count)


if __name__ == "__main__":
    main()
