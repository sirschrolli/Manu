"""Woraus die Bühnen gebaut sind: Name → Blockzustand, Farbe für die Vorschau (ungefähr), wie es leuchtet, wie durchsichtig es ist.

Die Farben sind nach Augenmaß gewählt (keine Dateien von Minecraft): Sie dienen nur der Vorschau.
"""
from __future__ import annotations

import numpy as np

LUFT = "luft"
_T: dict[str, tuple[str, tuple[int, int, int], float, float]] = {}


def _b(name: str, zustand: str, farbe: str, glanz: float = 0.0, dicht: float = 1.0):
    f = farbe.lstrip("#")
    _T[name] = (zustand if ":" in zustand else "minecraft:" + zustand, tuple(int(f[i:i + 2], 16) for i in (0, 2, 4)), glanz, dicht)


_b("quarz", "smooth_quartz", "#ece6df")
_b("quarzblock", "quartz_block", "#ebe5de")
_b("quarzziegel", "quartz_bricks", "#e6dfd6")
_b("gemeisselt", "chiseled_quartz_block", "#e2d9ce")
for achse in "xyz":
    _b(f"saeule_{achse}", f"quartz_pillar[axis={achse}]", "#e9e2d9")
    _b(f"purpur_{achse}", f"purpur_pillar[axis={achse}]", "#ab7fab")
    _b(f"basalt_{achse}", f"polished_basalt[axis={achse}]", "#58585c")
    _b(f"ocker_{achse}", f"ochre_froglight[axis={achse}]", "#fbf2c8", 1.0)
    _b(f"perle_{achse}", f"pearlescent_froglight[axis={achse}]", "#f6eef1", 1.0)
    _b(f"tiefschiefer_{achse}", f"deepslate[axis={achse}]", "#505054")
    _b(f"knochen_{achse}", f"bone_block[axis={achse}]", "#d8d2b0")
_b("kalzit", "calcite", "#dfe0dc")
_b("diorit", "polished_diorite", "#c1c1c3")
_b("gold", "gold_block", "#f6d33c")
_b("rohgold", "raw_gold_block", "#dda92e")
_b("leuchtstein", "glowstone", "#f2c97a", 1.0)
_b("pilzlicht", "shroomlight", "#f09246", 1.0)
_b("seelaterne", "sea_lantern", "#cfe3dc", 1.0)
_b("weissbeton", "white_concrete", "#cfd5d6")
_b("schnee", "snow_block", "#f8fdfd")
_b("weisswolle", "white_wool", "#e9ecec")
_b("lapis", "lapis_block", "#1e438c")
_b("blaubeton", "blue_concrete", "#2c2e8f")
_b("hellblau", "light_blue_concrete", "#2389c6")
_b("schwarzbeton", "black_concrete", "#080a0f")
_b("violettbeton", "purple_concrete", "#641f9c")
_b("magentabeton", "magenta_concrete", "#a9309f")
_b("obsidian", "obsidian", "#0f0a18")
_b("weinend", "crying_obsidian", "#2a0a52", 0.45)
_b("amethyst", "amethyst_block", "#8561bf")
_b("purpur", "purpur_block", "#a97da9")
_b("endstein", "end_stone", "#dbde9e")
_b("endziegel", "end_stone_bricks", "#dae0a2")
_b("schwarzstein", "polished_blackstone", "#35303a")
_b("schwarzziegel", "polished_blackstone_bricks", "#302a32")
_b("goldschwarz", "gilded_blackstone", "#4a3a2e")
_b("magma", "magma_block", "#8e3f1f", 0.7)
_b("rotziegel", "red_nether_bricks", "#45070a")
_b("netherziegel", "nether_bricks", "#2c151a")
_b("netherrack", "netherrack", "#612626")
_b("glatter_sandstein", "smooth_sandstone", "#dfd6aa")
_b("roter_sandstein", "smooth_red_sandstone", "#b5611f")
_b("terrakotta_orange", "orange_terracotta", "#a15325")
_b("orangebeton", "orange_concrete", "#e06100")
_b("gelbbeton", "yellow_concrete", "#f0af15")
_b("rotbeton", "red_concrete", "#8e2020")
_b("lava", "lava", "#d4611a", 1.0)
_b("wasser", "water", "#3f9ae6", 0.15, 0.55)
_b("wasserfall", "water[level=8]", "#56a8ea", 0.15, 0.5)
_b("glas_weiss", "white_stained_glass", "#ffffff", 0.0, 0.35)
_b("glas_gelb", "yellow_stained_glass", "#e5e533", 0.1, 0.42)
_b("glas_orange", "orange_stained_glass", "#d87f33", 0.1, 0.45)
_b("glas_blau", "blue_stained_glass", "#334cb2", 0.05, 0.5)
_b("glas_hellblau", "light_blue_stained_glass", "#6699d8", 0.1, 0.4)
_b("glas_violett", "purple_stained_glass", "#7f3fb2", 0.05, 0.5)
_b("glas_schwarz", "black_stained_glass", "#191919", 0.0, 0.72)
_b("getoent", "tinted_glass", "#2b2530", 0.0, 0.85)
_b("tiefziegel", "deepslate_bricks", "#464648")
_b("tieffliesen", "deepslate_tiles", "#363638")
_b("poliert_tief", "polished_deepslate", "#48484a")
_b("sculk", "sculk", "#0c1d24")
_b("kupfer", "waxed_copper_block", "#c06c50")
_b("kupfer_gruen", "waxed_oxidized_copper", "#52a284")
_b("prismarin", "prismarine_bricks", "#63ab9e")
_b("dunkelprismarin", "dark_prismarine", "#335b4b")
_b("diamant", "diamond_block", "#62ede4")
_b("blaueis", "blue_ice", "#74a7fd")
_b("packeis", "packed_ice", "#8db4fa")
_b("barriere", "barrier", "#000000", 0.0, 0.0)
_b("licht", "light[level=15]", "#000000", 0.0, 0.0)
for d, z in (("auf", "up"), ("ab", "down"), ("nord", "north"), ("sued", "south"), ("west", "west"), ("ost", "east")):
    _b(f"stab_{d}", f"end_rod[facing={z}]", "#f4eede", 1.0)
    _b(f"kristall_{d}", f"amethyst_cluster[facing={z}]", "#b48ee8", 0.5)
for d, z in (("n", "north"), ("s", "south"), ("w", "west"), ("o", "east")):
    for h, zz in (("u", "bottom"), ("o", "top")):
        _b(f"treppe_{d}{h}", f"smooth_quartz_stairs[facing={z},half={zz}]", "#e9e3dc")
        _b(f"treppe_purpur_{d}{h}", f"purpur_stairs[facing={z},half={zz}]", "#a97da9")
        _b(f"treppe_schwarz_{d}{h}", f"polished_blackstone_stairs[facing={z},half={zz}]", "#35303a")
_b("stufe_u", "smooth_quartz_slab[type=bottom]", "#ece6df")
_b("stufe_o", "smooth_quartz_slab[type=top]", "#ece6df")

NAMEN = [LUFT, *_T]
NUMMER = {n: i for i, n in enumerate(NAMEN)}
assert len(NAMEN) < 256


def zustand(nr: int) -> str:
    return "minecraft:air" if nr == 0 else _T[NAMEN[nr]][0]


def tafeln() -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Farbe (linear, 0–1), Glanz, Dichte je Nummer."""
    f = np.zeros((len(NAMEN), 3))
    g = np.zeros(len(NAMEN))
    d = np.zeros(len(NAMEN))
    for n, (_, rgb, glanz, dicht) in _T.items():
        i = NUMMER[n]
        f[i] = (np.array(rgb) / 255.0) ** 2.2
        g[i] = glanz
        d[i] = dicht
    return f, g, d
