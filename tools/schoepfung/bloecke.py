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
# für das Nest der Diebesgilde (tools/schoepfung/nest.py): bleiches totes Holz, Erde, Wurzeln. „hohl“ heißt: Hier wird Luft; wo der Plan gar nichts sagt, bleibt, was da ist
_b("hohl", "cave_air", "#000000", 0.0, 0.0)
_b("bleich", "stripped_pale_oak_wood[axis=y]", "#f0e6e2")
_b("rinde", "pale_oak_wood[axis=y]", "#6d645f")
_b("bleichbrett", "pale_oak_planks", "#e6dbd8")
_b("bleichstufe_u", "pale_oak_slab[type=bottom]", "#e6dbd8")
_b("bleichstufe_o", "pale_oak_slab[type=top]", "#e6dbd8")
_b("bleichzaun", "pale_oak_fence", "#e0d5d2", 0.0, 0.5)
_b("dunkelbrett", "dark_oak_planks", "#432b14")
_b("dunkelstufe_u", "dark_oak_slab[type=bottom]", "#432b14")
_b("dunkelstufe_o", "dark_oak_slab[type=top]", "#432b14")
_b("wurzel", "mangrove_roots", "#4c3c27", 0.0, 0.75)
_b("schlammwurzel", "muddy_mangrove_roots[axis=y]", "#463a30")
_b("wurzelerde", "rooted_dirt", "#90674c")
_b("grobe_erde", "coarse_dirt", "#77553b")
_b("lehm", "packed_mud", "#8e6b50")
_b("erde", "dirt", "#866043")
_b("pfad", "dirt_path", "#948049")
_b("stein", "stone", "#7e7e7e")
_b("haengewurzel", "hanging_roots", "#a1735c", 0.0, 0.35)
_b("laterne", "lantern", "#f0b050", 1.0)
_b("laterne_h", "lantern[hanging=true]", "#f0b050", 1.0)
_b("seelenlaterne_h", "soul_lantern[hanging=true]", "#60d0e0", 1.0)
_b("kette", "iron_chain[axis=y]", "#3c4250", 0.0, 0.25)
_b("kerzen", "candle[candles=3,lit=true]", "#f0d8a0", 1.0, 0.4)
_b("fass", "barrel[facing=up]", "#86643a")
_b("fass_s", "barrel[facing=south]", "#86643a")
_b("truhe_wr", "chest[facing=west,type=right]", "#a07030")
_b("truhe_wl", "chest[facing=west,type=left]", "#a07030")
_b("gitter", "iron_bars", "#888b89", 0.0, 0.45)
_b("spinnweb", "cobweb", "#e4e9ea", 0.0, 0.3)
_b("licht_10", "light[level=10]", "#000000", 0.0, 0.0)
_b("licht_12", "light[level=12]", "#000000", 0.0, 0.0)
_b("licht_14", "light[level=14]", "#000000", 0.0, 0.0)
_b("moos_h", "pale_hanging_moss[tip=false]", "#9aa39a", 0.0, 0.3)
_b("moos_spitze", "pale_hanging_moss[tip=true]", "#9aa39a", 0.0, 0.22)
_b("blatt", "pale_oak_leaves[persistent=true,distance=7]", "#747d74", 0.0, 0.6)
_b("reisigzaun", "dark_oak_fence", "#3c2712", 0.0, 0.5)
_b("reisigholz", "dark_oak_wood[axis=y]", "#3b2e1c")
# für die Wunder der Siedlung (tools/schoepfung/wunder_arena.py, wunder_gaerten.py)
_b("kalkziegel", "kingdomsatwar:limestone_bricks", "#c9c5b2")
_b("haustein", "kingdomsatwar:hewn_sandstone", "#ccb187")
_b("steinziegel", "stone_bricks", "#7a797a")
_b("steinziegel_g", "chiseled_stone_bricks", "#777677")
_b("andesit", "polished_andesite", "#848684")
_b("glattstein", "smooth_stone", "#9e9e9e")
_b("glattstufe_u", "smooth_stone_slab[type=bottom]", "#9e9e9e")
_b("glattstufe_o", "smooth_stone_slab[type=top]", "#9e9e9e")
_b("sand", "sand", "#dbcfa3")
_b("rotsand", "red_sand", "#be6621")
_b("fichte", "spruce_planks", "#735531")
_b("fichtenstamm", "stripped_spruce_log[axis=y]", "#74603a")
_b("fichtenstufe_u", "spruce_slab[type=bottom]", "#735531")
_b("fichtenstufe_o", "spruce_slab[type=top]", "#735531")
_b("fichtenzaun", "spruce_fence", "#735531", 0.0, 0.5)
_b("rotwolle", "red_wool", "#a12722")
_b("blauwolle", "blue_wool", "#35399d")
_b("goldwolle", "yellow_wool", "#f9c628")
_b("teppich_rot", "red_carpet", "#a12722")
_b("kalkstufe_u", "kingdomsatwar:limestone_brick_slab[type=bottom]", "#c9c5b2")
_b("kalkstufe_o", "kingdomsatwar:limestone_brick_slab[type=top]", "#c9c5b2")
_b("zinne", "kingdomsatwar:limestone_brick_battlement", "#c9c5b2", 0.0, 0.8)
_b("feuerschale", "kingdomsatwar:fire_bowl[lit=true]", "#f0a040", 1.0, 0.6)
for _d, _z in (("n", "north"), ("s", "south"), ("w", "west"), ("o", "east")):
    for _h, _zz in (("u", "bottom"), ("o", "top")):
        _b(f"treppe_kalk_{_d}{_h}", f"kingdomsatwar:limestone_brick_stairs[facing={_z},half={_zz}]", "#c9c5b2")
        _b(f"treppe_fichte_{_d}{_h}", f"spruce_stairs[facing={_z},half={_zz}]", "#735531")
    _b(f"banner_rot_{_d}", f"red_wall_banner[facing={_z}]", "#a12722", 0.0, 0.7)
    _b(f"banner_blau_{_d}", f"blue_wall_banner[facing={_z}]", "#35399d", 0.0, 0.7)
    _b(f"thron_{_d}", f"kingdomsatwar:throne[facing={_z}]", "#c09030", 0.0, 0.8)
_b("fahne_rot", "red_banner[rotation=0]", "#a12722", 0.0, 0.6)
_b("fahne_blau", "blue_banner[rotation=0]", "#35399d", 0.0, 0.6)
for _t, _f in (("schwarz", "#15151a"), ("weiss", "#eaecec"), ("blau", "#35399d")):
    _b(f"teppich_{_t}", {"schwarz": "black", "weiss": "white", "blau": "blue"}[_t] + "_carpet", _f)
for _i in range(1, 8):
    _b(f"muenzen_{_i}", f"kingdomsatwar:coin_pile[layers={_i}]", "#e8b830", 0.06, 0.3 + _i * 0.1)
_b("kelch", "kingdomsatwar:golden_chalice", "#f0c040", 0.05, 0.4)
_b("tand", "kingdomsatwar:trinket", "#f0d070", 0.25, 0.35)
_b("glocke_x", "kingdomsatwar:bell_string[axis=x]", "#ffe080", 0.25, 0.35)
_b("glocke_z", "kingdomsatwar:bell_string[axis=z]", "#ffe080", 0.25, 0.35)
_b("elsternnest", "kingdomsatwar:magpie_nest", "#6a4c2c")

# für die Hängenden Gärten (wunder_gaerten.py)
_b("blaukachel", "blue_glazed_terracotta[facing=north]", "#2f4a9e")
_b("blaukachel_o", "blue_glazed_terracotta[facing=east]", "#2f4a9e")
_b("hellkachel", "light_blue_glazed_terracotta[facing=north]", "#5fa3cf")
_b("gras", "grass_block", "#6fa04a")
_b("moosblock", "moss_block", "#5a7030")
_b("moosteppich", "moss_carpet", "#5a7030", 0.0, 0.3)
_b("hecke", "azalea_leaves[persistent=true,distance=7]", "#5b7630", 0.0, 0.85)
_b("bluehhecke", "flowering_azalea_leaves[persistent=true,distance=7]", "#7f6f4a", 0.0, 0.85)
_b("kirschstamm", "cherry_log[axis=y]", "#3a2530")
_b("kirschlaub", "cherry_leaves[persistent=true,distance=7]", "#e7a9c9", 0.0, 0.85)
_b("zypressenlaub", "spruce_leaves[persistent=true,distance=7]", "#3b5a3a", 0.0, 0.9)
_b("palmstamm", "jungle_log[axis=y]", "#6b5730")
_b("palmwedel", "jungle_leaves[persistent=true,distance=7]", "#3f8a2a", 0.0, 0.8)
_b("orangenlaub", "oak_leaves[persistent=true,distance=7]", "#4f8a35", 0.0, 0.85)
_b("eichstamm", "oak_log[axis=y]", "#6b5231")
_b("seerose", "lily_pad", "#2f6a2a", 0.0, 0.25)
_b("beet", "coarse_dirt", "#77553b")
for _n, _z, _f in (("margerite", "oxeye_daisy", "#f0f0e8"), ("kornblume", "cornflower", "#4f6fd8"), ("tulpe_rot", "red_tulip", "#d8402c"), ("tulpe_rosa", "pink_tulip", "#eab8d8"), ("tulpe_orange", "orange_tulip", "#ee8c2c"),
                   ("lauch", "allium", "#b878e0"), ("mohn", "poppy", "#d8281c"), ("maigloeckchen", "lily_of_the_valley", "#f4f8f4"), ("farn", "fern", "#5a8a3a"), ("lavendel", "kingdomsatwar:lavender", "#9a78d0"),
                   ("gartenrose", "kingdomsatwar:garden_rose", "#d8304a")):
    _b(_n, _z, _f, 0.0, 0.35)
_b("grasbueschel", "short_grass", "#6f9a44", 0.0, 0.3)
for _n, _z, _f in (("rot", "potted_red_tulip", "#d8402c"), ("weiss", "potted_oxeye_daisy", "#f0f0e8"), ("lavendel", "kingdomsatwar:potted_lavender", "#9a78d0"), ("rose", "kingdomsatwar:potted_garden_rose", "#d8304a")):
    _b(f"topf_{_n}", _z, _f, 0.0, 0.3)
_b("kugelbaum", "kingdomsatwar:topiary_ball", "#4f7a34", 0.0, 0.7)
_b("leuchtmoos", "kingdomsatwar:glowing_moss", "#6fd09a", 0.5)
_b("sockel", "kingdomsatwar:statue_pedestal", "#8a8a88")
for _d, _z in (("n", "north"), ("s", "south"), ("w", "west"), ("o", "east")):
    _b(f"bank_{_d}", f"kingdomsatwar:oak_bench[facing={_z}]", "#a5844e", 0.0, 0.5)
    _b(f"loewe_{_d}", f"kingdomsatwar:lion_statue[facing={_z},half=lower]", "#e8e4dc", 0.0, 0.8)
    _b(f"loewe_oben_{_d}", f"kingdomsatwar:lion_statue[facing={_z},half=upper]", "#e8e4dc", 0.0, 0.5)
for _n, _f in (("lila", "#a678e0"), ("rosa", "#f08ac0"), ("weiss", "#f4f2ea"), ("gelb", "#f4c63c")):
    for _d, _z in (("n", "north"), ("s", "south"), ("w", "west"), ("o", "east")):
        for _e, _ee in (("", "false"), ("_e", "true")):
            _b(f"ranke_{_n}_{_d}{_e}", "kingdomsatwar:" + {"lila": "purple", "rosa": "pink", "weiss": "white", "gelb": "yellow"}[_n] + f"_blossom_vine[facing={_z},end={_ee}]", _f, 0.0, 0.6)

# für die Riesenwiese des Schmetterlings-Bosses (riesenwiese.py)
for _n, _z, _f in (("limettenbeton", "lime_concrete", "#5ea918"), ("gruenbeton", "green_concrete", "#495b24"), ("limettenwolle", "lime_wool", "#70b919"), ("gruenwolle", "green_wool", "#546d1b"),
                   ("terra_limette", "lime_terracotta", "#677535"), ("terra_gruen", "green_terracotta", "#4c532a"), ("rosabeton", "pink_concrete", "#d5658e"), ("rosawolle", "pink_wool", "#ed8dac"),
                   ("magentawolle", "magenta_wool", "#bd44b3"), ("violettwolle", "purple_wool", "#792aac"), ("hellblauwolle", "light_blue_wool", "#3aafd9"), ("orangewolle", "orange_wool", "#f07613"),
                   ("warzenblock", "nether_wart_block", "#730302"), ("wirrwarze", "warped_wart_block", "#167e79"), ("wabe", "honeycomb_block", "#e5941d"), ("podsol", "podzol[snowy=false]", "#5b3f18"),
                   ("eisen", "iron_block", "#dcdcdc"), ("graubeton", "light_gray_concrete", "#7d7d73"), ("pilzhut", "red_mushroom_block", "#c82e2d"), ("pilzstiel", "mushroom_stem", "#cbc4b9"),
                   ("cyanbeton", "cyan_concrete", "#157788"), ("terra_weiss", "white_terracotta", "#d2b2a1"), ("schlammziegel", "packed_mud", "#8e6b50"), ("moosstein", "mossy_cobblestone", "#6e765e"),
                   ("redstein", "redstone_block", "#af1805"), ("schwarzwolle", "black_wool", "#15151a")):
    _b(_n, _z, _f)
_b("gruenlicht_y", "verdant_froglight[axis=y]", "#d6f4c8", 1.0)
_b("glas_limette", "lime_stained_glass", "#7fcc19", 0.1, 0.42)
_b("glas_rosa", "pink_stained_glass", "#f27fa5", 0.1, 0.42)
_b("glas_tau", "light_blue_stained_glass", "#a8dcff", 0.12, 0.30)
_b("glas_klar", "glass", "#f4fcff", 0.15, 0.22)

_b("stufe_u", "smooth_quartz_slab[type=bottom]", "#ece6df")
_b("stufe_o", "smooth_quartz_slab[type=top]", "#ece6df")

NAMEN = [LUFT, *_T]
NUMMER = {n: i for i, n in enumerate(NAMEN)}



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
