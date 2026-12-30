# -*- coding: utf-8 -*-
"""Сундуки цехов Разлома (docs/design/rift_kinds.md, §3).

Строка: предмет, метаданные или None, вес, сколько. Первая группа — то, ради
чего в этот цех идут, вторая — попутное сырьё.

Запуск: python tools/gen_rift_loot.py
"""
import json, os
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "src/main/resources/assets/unboundtech/loot_tables/chests")
IC, TC, UT, MC = "ic2:", "thaumcraft:", "unboundtech:", "minecraft:"
SHOPS = {
    "circuits": ((3, 4), [
        (IC + "crafting", 1, 10, (3, 6)), (IC + "crafting", 2, 7, (2, 4)),
        (IC + "energy_crystal", None, 4, 1), (IC + "crafting", 11, 4, (1, 2)),
        (IC + "crafting", 6, 4, (1, 3)), (UT + "vis_coil", None, 6, (1, 3))],
        (3, 5), [(IC + "crafting", 0, 8, (4, 10)), (IC + "plate", 1, 8, (3, 8)),
                 (MC + "redstone", None, 8, (6, 16)), (MC + "glowstone_dust", None, 5, (4, 10)),
                 (IC + "crafting", 5, 5, (1, 3))]),
    "crystals": ((3, 4), [
        *[(TC + "itemshard", m, 4, (2, 5)) for m in range(6)],
        (TC + "itemshard", 6, 2, (1, 2)), (IC + "energy_crystal", None, 5, 1),
        (IC + "lapotron_crystal", None, 1, 1), (UT + "charged_spark", None, 3, (1, 2)),
        (UT + "vis_crystal", None, 3, 1)],
        (3, 5), [(TC + "itemresource", 6, 6, (2, 6)), (MC + "quartz", None, 8, (4, 12)),
                 (MC + "diamond", None, 3, (1, 2)), (MC + "redstone", None, 6, (4, 10)),
                 (TC + "itemresource", 3, 4, (1, 3))]),
    "wands": ((2, 3), [
        (TC + "wandrod", 0, 8, (1, 2)), *[(TC + "wandrod", m, 3, 1) for m in (1, 3, 4, 5, 6, 7)],
        (TC + "wandrod", 2, 3, 1), (TC + "wandcap", 1, 6, 2), (TC + "wandcap", 2, 5, 2),
        (TC + "wandcap", 7, 1, 2)],
        (3, 5), [(TC + "itemresource", 2, 8, (2, 5)), (TC + "itemresource", 9, 5, (1, 3)),
                 (MC + "gold_ingot", None, 7, (3, 8)), (TC + "itemresource", 14, 5, (2, 6)),
                 (MC + "obsidian", None, 4, (2, 5))]),
    "foundry": ((3, 4), [
        (IC + "ingot", 5, 9, (3, 8)), (TC + "itemresource", 2, 8, (3, 7)),
        (UT + "tempered_thaumium_ingot", None, 5, (2, 4)), (IC + "plate", 16, 4, (1, 3)),
        (IC + "crafting", 3, 6, (3, 6)), (IC + "plate", 11, 2, 1),
        (UT + "thaum_carbon_mesh", None, 4, (1, 3)), (UT + "thaum_nanoweave", None, 3, (1, 2))],
        (3, 5), [(IC + "ingot", 1, 8, (4, 10)), (IC + "ingot", 2, 8, (6, 14)),
                 (IC + "ingot", 6, 8, (6, 14)), (MC + "iron_ingot", None, 8, (6, 14)),
                 (MC + "coal", None, 6, (8, 20)), (TC + "itemresource", 0, 4, (2, 6))]),
    "armory": ((3, 4), [
        (UT + "cartridge_ball", None, 8, (12, 24)), (UT + "cartridge_vis", None, 6, (8, 16)),
        (UT + "cartridge_flux", None, 5, (8, 16)), (UT + "cartridge_incendiary", None, 6, (8, 16)),
        (UT + "cartridge_spark", None, 5, (6, 12)), (UT + "charged_spark", None, 4, (1, 2)),
        (UT + "cartridge_belt", None, 3, 1), (UT + "thaum_nanoweave", None, 3, (1, 2))],
        (3, 5), [(UT + "casing", None, 8, (16, 32)), (MC + "gunpowder", None, 8, (6, 16)),
                 (IC + "plate", 7, 6, (2, 5)), (IC + "crafting", 13, 5, (2, 6)),
                 (IC + "ingot", 3, 6, (4, 10))]),
    # Нижний ярус (rift_halls.md): мастерская и ячейка архива.
    "workshop": ((3, 4), [
        (IC + "crafting", 2, 8, (2, 4)), (IC + "crafting", 6, 6, (1, 3)),
        (IC + "crafting", 3, 6, (3, 6)), (UT + "tempered_thaumium_ingot", None, 6, (2, 5)),
        (UT + "charged_spark", None, 4, (1, 2)), (UT + "mechanist_shunt", None, 4, 1),
        (IC + "energy_crystal", None, 3, 1)],
        (3, 5), [(IC + "crafting", 5, 7, (1, 3)), (IC + "plate", 11, 4, (1, 2)),
                 (IC + "crafting", 1, 8, (2, 6)), (IC + "plate", 7, 7, (2, 6)),
                 (UT + "casing", None, 6, (8, 20)), (MC + "redstone", None, 7, (6, 14))]),
    # Комнаты второй раскладки (rift_halls.md, §3).
    "library": ((3, 4), [
        (TC + "itemresource", 9, 10, (2, 5)), (MC + "book", "enchant", 5, 1),
        (MC + "writable_book", None, 2, 1), (TC + "itemresource", 14, 4, (2, 5)),
        (IC + "crafting", 1, 3, (2, 4))],
        (2, 4), [(MC + "book", None, 8, (2, 6)), (MC + "paper", None, 8, (6, 16)),
                 (MC + "feather", None, 4, (2, 6)), (MC + "leather", None, 5, (2, 6))]),
    "laboratory": ((3, 4), [
        (UT + "vis_crystal", None, 4, 1), (UT + "vis_coil", None, 5, (1, 2)),
        (TC + "itemshard", 6, 4, (1, 2)), (UT + "charged_spark", None, 4, (1, 2)),
        (TC + "itemresource", 1, 5, (2, 5)), (UT + "thaum_carbon_mesh", None, 4, (1, 3))],
        (3, 5), [(TC + "itemresource", 3, 8, (2, 5)), (MC + "glass_bottle", None, 6, (4, 10)),
                 (MC + "glowstone_dust", None, 6, (4, 10)), (MC + "redstone", None, 6, (4, 10)),
                 *[(TC + "itemshard", m, 2, (2, 4)) for m in range(6)]]),
    "greenhouse": ((2, 3), [
        (TC + "blockcustomplant", 2, 7, (2, 4)), (TC + "blockcustomplant", 3, 5, (1, 3)),
        (TC + "blockcustomplant", 0, 5, (1, 2)), (TC + "blockcustomplant", 1, 1, 1),
        (MC + "golden_apple", None, 3, 1), (MC + "nether_wart", None, 5, (3, 8))],
        (3, 5), [(MC + "dye", 15, 8, (6, 16)), (MC + "melon_seeds", None, 5, (2, 5)),
                 (MC + "pumpkin_seeds", None, 5, (2, 5)), (MC + "golden_carrot", None, 4, (2, 4)),
                 (MC + "slime_ball", None, 5, (2, 6))]),
    "reactor": ((3, 4), [
        (IC + "nuclear", 2, 7, (3, 8)), (IC + "nuclear", 5, 5, (2, 5)),
        (IC + "plate", 14, 5, (1, 3)), (UT + "glowing_flesh", None, 5, (1, 3)),
        (UT + "charged_spark", None, 4, (1, 2)), (UT + "mechanist_shunt", None, 2, 1)],
        (3, 5), [(IC + "ingot", 3, 8, (4, 10)), (IC + "crafting", 1, 6, (2, 5)),
                 (IC + "crafting", 5, 5, (1, 3)), (IC + "plate", 1, 7, (4, 10))]),
    "archive": (1, [(UT + "mechanist_arquebus", None, 1, 1)],
                2, [(UT + "cartridge_ball", None, 6, (16, 32)), (UT + "cartridge_vis", None, 5, (12, 24)),
                    (UT + "cartridge_spark", None, 4, (8, 16))]),
}


def entry(name, meta, weight, count):
    out = {"type": "item", "name": name, "weight": weight}
    what = []
    if meta == "enchant":
        what.append({"function": "minecraft:enchant_with_levels", "levels": {"min": 22, "max": 30},
                     "treasure": True})
    elif meta is not None:
        what.append({"function": "minecraft:set_data", "data": meta})
    if count != 1:
        what.append({"function": "minecraft:set_count", "count":
                     count if isinstance(count, int) else dict(zip(("min", "max"), count))})
    if what:
        out["functions"] = what
    out["entryName"] = name.split(":")[1] if name.startswith(UT) and meta is None else "%s_%s" % (
        name.split(":")[1], meta)
    return out


for key, (much, goods, more, spare) in SHOPS.items():
    pools = [{"name": n, "rolls": r if isinstance(r, int) else dict(zip(("min", "max"), r)), "entries": [entry(*e) for e in g]}
             for n, r, g in (("goods", much, goods), ("spare", more, spare))]
    with open(os.path.join(OUT, "rift_%s.json" % key), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"pools": pools}, f, indent=2)
        f.write("\n")
    print(key, len(goods), len(spare))

# Сундуки верхнего яруса: как в преддверии, но без Шунтов.
with open(os.path.join(OUT, "rift_hall.json"), encoding="utf-8") as f:
    hall = json.load(f)
hall["pools"] = [p for p in hall["pools"] if p["name"] != "shunts"]
with open(os.path.join(OUT, "rift_tier.json"), "w", encoding="utf-8", newline="\n") as f:
    json.dump(hall, f, indent=2)
    f.write("\n")
