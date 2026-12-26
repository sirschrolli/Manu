"""Biome: die Namen von Java und Bedrock, die Biom-Merkmale, nach denen Erze und Pflanzen fragen, und die zehn eigenen Biome der Oberwelt.

Bedrock setzt eigene Biome an die Stelle eines Teils der vorhandenen (minecraft:replace_biomes, ohne Experiment). Java tut dasselbe über das Klima
(OverworldRegions): Der Anteil hier ist der Anteil dort. Was auf den Biomen wächst, steht in worldgen.py."""
from __future__ import annotations

from .common import MOD

#: Java -> Bedrock, wo die Namen verschieden sind
NAMES = {
    "snowy_plains": "ice_plains", "ice_spikes": "ice_plains_spikes", "swamp": "swampland", "old_growth_birch_forest": "birch_forest_mutated",
    "dark_forest": "roofed_forest", "old_growth_pine_taiga": "mega_taiga", "old_growth_spruce_taiga": "redwood_taiga_mutated", "snowy_taiga": "cold_taiga",
    "windswept_hills": "extreme_hills", "windswept_gravelly_hills": "extreme_hills_mutated", "windswept_forest": "extreme_hills_plus_trees",
    "windswept_savanna": "savanna_mutated", "sparse_jungle": "jungle_edge", "badlands": "mesa", "eroded_badlands": "mesa_bryce",
    "wooded_badlands": "mesa_plateau_stone", "snowy_beach": "cold_beach", "stony_shore": "stone_beach", "mushroom_fields": "mushroom_island",
    "nether_wastes": "hell", "soul_sand_valley": "soulsand_valley", "end_highlands": "the_end", "end_midlands": "the_end", "end_barrens": "the_end",
    "small_end_islands": "the_end",
}
OWN = ("ash_fields", "frost_peaks", "storm_coast", "primeval_forest", "rock_gorges", "coral_coast", "royal_meadows", "mist_moor", "dragon_graveyard", "wisteria_vale")
_SNOWY = ["snowy_beach", "snowy_plains", "ice_spikes", "snowy_taiga", "grove", "snowy_slopes", "jagged_peaks", "frozen_peaks", "kaw:frost_peaks"]
_SWAMP = ["swamp", "mangrove_swamp", "kaw:mist_moor"]
#: Biom-Merkmale der Java-Mod -> Biome („kaw:“ = eigenes; „*ocean“ = alles, was in Bedrock dieses Merkmal trägt) oder eine ganze Welt
TAGS = {
    "minecraft:is_overworld": "overworld", "minecraft:is_nether": "nether", "minecraft:is_end": "the_end",
    "minecraft:is_mountain": ["meadow", "frozen_peaks", "jagged_peaks", "stony_peaks", "snowy_slopes", "cherry_grove", "kaw:frost_peaks"],
    "minecraft:is_forest": ["forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dappled_forest", "dark_forest", "pale_garden", "grove",
                            "kaw:primeval_forest"],
    "minecraft:is_savanna": ["savanna", "savanna_plateau", "windswept_savanna", "kaw:rock_gorges"],
    "c:is_plains": ["plains", "sunflower_plains", "kaw:royal_meadows"], "c:is_snowy": _SNOWY, "c:is_swamp": _SWAMP,
    f"{MOD}:has_will_o_wisps": [*_SWAMP, "dark_forest", "pale_garden"], "minecraft:is_badlands": ["*mesa"], "minecraft:is_ocean": ["*ocean"],
}


def bedrock_biome(java: str) -> str:
    """„minecraft:swamp“ -> „minecraft:swampland“, „kaw:mist_moor“ -> „kingdomsatwar:mist_moor“."""
    space, _, name = java.rpartition(":")
    if space in ("kaw", MOD):
        return f"{MOD}:{name}"
    return "minecraft:" + NAMES.get(name, name)


#: Woran man ein Biom von Minecraft in Bedrock erkennt. (Nach dem Namen darf eine feature_rule nicht fragen, nur nach Merkmalen; „!“ = hat es nicht.)
MARKS = {
    "plains": "plains !mutated !kaw_royal_meadows", "sunflower_plains": "plains mutated", "forest": "oak_forest", "birch_forest": "birch !mutated", "birch_forest_mutated": "birch mutated",
    "roofed_forest": "roofed", "taiga": "taiga !cold !mega", "cold_taiga": "taiga cold", "mega_taiga": "taiga mega !mutated", "redwood_taiga_mutated": "taiga mega mutated",
    "ice_plains": "ice_plains !mutated", "ice_plains_spikes": "ice_plains mutated", "swampland": "swamp !kaw_mist_moor",
    "savanna": "savanna !plateau !mutated !kaw_rock_gorges", "savanna_plateau": "savanna plateau", "savanna_mutated": "savanna mutated !plateau",
    "jungle": "jungle !edge !bamboo", "jungle_edge": "jungle edge", "bamboo_jungle": "jungle bamboo",
    "mesa": "mesa !mutated !plateau", "mesa_bryce": "mesa mutated !plateau", "mesa_plateau_stone": "mesa plateau",
    "extreme_hills": "extreme_hills !mutated !forest", "extreme_hills_mutated": "extreme_hills mutated !forest", "extreme_hills_plus_trees": "extreme_hills forest",
    "stony_peaks": "mountains !frozen !cold !meadow !cherry_grove !hills !mesa !extreme_hills",
    "river": "river !frozen", "frozen_river": "river frozen", "beach": "beach warm !kaw_coral_coast", "cold_beach": "beach cold", "stone_beach": "beach stone !kaw_storm_coast",
    "ocean": "ocean !deep !warm !lukewarm !cold !frozen", "cold_ocean": "ocean cold !deep", "warm_ocean": "ocean warm !deep !kaw_coral_coast", "lukewarm_ocean": "ocean lukewarm !deep",
    "frozen_ocean": "ocean frozen !deep", "deep_ocean": "ocean deep !warm !lukewarm !cold !frozen", "deep_cold_ocean": "ocean deep cold",
    "deep_lukewarm_ocean": "ocean deep lukewarm", "deep_frozen_ocean": "ocean deep frozen", "hell": "nether_wastes", "mushroom_island": "mooshroom_island",
}


def _test(tag: str) -> dict:
    return {"test": "has_biome_tag", "operator": "!=" if tag[0] == "!" else "==", "value": tag.lstrip("!")}


def where(*biomes) -> list:
    """Bedingung für minecraft:biome_filter: ein Merkmal von Java („#minecraft:is_mountain“), eine Welt („overworld“) oder einzelne Biome."""
    names = []
    for b in biomes:
        found = TAGS[b[1:]] if b.startswith("#") else [b]
        if isinstance(found, str):      # die ganze Welt
            return [_test(found)]
        names += found
    choices = [_test(b[1:]) for b in names if b.startswith("*")]
    for name in dict.fromkeys(bedrock_biome(b) for b in names if not b.startswith("*")):
        space, short = name.split(":")
        tests = [_test(t) for t in ([f"kaw_{short}"] if space == MOD else MARKS.get(short, short).split())]
        choices.append(tests[0] if len(tests) == 1 else {"all_of": tests})
    return choices if len(choices) == 1 else [{"any_of": choices}]


# ==================================================================================================================== Die eigenen Biome
def _own(name: str) -> str:
    return f"{MOD}:{name}"


def _patch(low: float, high: float, scale: float, heights=None, **materials) -> dict:
    """Ein Fleck im Boden: gilt, wo das Rauschen zwischen `low` und `high` liegt; kleines `scale` = große Flecken."""
    out = {"materials": {f"{k}_material": v for k, v in materials.items()}, "noise_frequency_scale": scale, "noise_range": [low, high]}
    if heights:
        out["height_range"] = list(heights)
    return out


_MC = "minecraft:"
#: Felsschluchten: Gesteinsbänder von oben nach unten und ihre Dicke (wie in Java)
STRATA = [("minecraft:tuff", 3), (_own("shale"), 2), ("minecraft:stone", 4), ("minecraft:calcite", 1), ("minecraft:andesite", 2), (_own("shale"), 3),
          ("minecraft:hardened_clay", 2), ("minecraft:tuff", 3), ("minecraft:dripstone_block", 1), ("minecraft:stone", 3), (_own("shale"), 2),
          ("minecraft:smooth_basalt", 1)]


def _strata() -> list:
    out, y, i = [], 300, 0
    while y > 60:
        block, thick = STRATA[i % len(STRATA)]
        if block != "minecraft:stone":
            out.append(_patch(-1.0, 1.0, 0.05, (y - thick, y), foundation=block, mid=block))
        y, i = y - thick, i + 1
    return out


def _rust() -> list:
    """Unter dem Drachenfriedhof liegt ab Höhe 48 Rostfels, von Bändern aus Tropfstein, Granit und braunem Ton durchzogen."""
    out = [_patch(-1.0, 1.0, 0.05, (48, 320), foundation=_own("rust_rock"))]
    for y, thick, block in ((52, 1, "brown_terracotta"), (57, 2, "dripstone_block"), (65, 1, "granite"), (70, 2, "dripstone_block"), (78, 1, "brown_terracotta"), (84, 2, "granite"),
                            (93, 1, "dripstone_block"), (100, 2, "granite"), (110, 1, "brown_terracotta"), (119, 3, "dripstone_block")):
        out.append(_patch(-1.0, 1.0, 0.05, (y, y + thick), foundation=f"minecraft:{block}"))
    return out


#: Name -> alles über das Biom. `replaces`: [(Biom in Java, Anteil)]; Farben: Himmel, Dunst, Wasser, Unterwasserdunst, Gras, Laub
BIOMES = {
    "ash_fields": {
        "climate": (2.0, 0.0), "replaces": [("desert", 0.34)], "scale": 0.6, "tags": ["kaw_wasteland"],
        "surface": {"top": _own("ash_block"), "mid": _own("cinder_soil"), "foundation": "minecraft:stone", "sea_floor": _own("cinder_soil")},
        "patches": [_patch(0.28, 1.0, 0.0625, top=_own("volcanic_rock"), mid=_own("volcanic_rock")), _patch(-0.06, 0.02, 0.0625, top=_own("cinder_soil")),
                    _patch(0.18, 0.28, 0.04, top=_own("cinder_soil"))],
        "steep": _own("volcanic_rock"),
        "colors": (0xA89484, 0xB49C88, 0x5C584F, 0x34302B, 0x8E7A50, 0x6E5A40), "air": {"white_ash": 0.6}, "music": "mesa"},
    "frost_peaks": {
        "climate": (-0.7, 0.9), "replaces": [("frozen_peaks", 1.0), ("snowy_slopes", 0.5)], "scale": 0.6, "tags": ["mountains", "frozen"],
        "surface": {"top": "minecraft:snow", "mid": "minecraft:snow", "foundation": "minecraft:stone", "sea_floor": _own("rime_stone")},
        "patches": [_patch(-0.5, 0.2, 0.0625, mid="minecraft:packed_ice"), _patch(0.0, 0.18, 0.0625, top="minecraft:packed_ice"),
                    _patch(0.0, 0.03, 0.5, top=_own("glacier_ice")), _patch(0.45, 1.0, 0.05, top=_own("frozen_soil"), mid=_own("frozen_soil")),
                    _patch(0.45, 0.58, 0.2, top="minecraft:powder_snow")],
        "steep": _own("rime_stone"),
        "colors": (0xB4CCE8, 0xDAE6F4, 0x3A6EA5, 0x2A4A7A, 0x86B69C, 0x66A486), "music": "frozen_peaks"},
    "storm_coast": {
        "climate": (0.4, 0.9), "replaces": [("stony_shore", 1.0)], "scale": 0.6, "tags": ["beach", "stone"],
        "surface": {"top": _own("stormstone"), "mid": _own("stormstone"), "foundation": "minecraft:stone", "sea_floor": _own("stormstone")},
        "patches": [_patch(0.12, 1.0, 0.0625, (70, 320), top="minecraft:grass_block", mid="minecraft:dirt"),
                    _patch(-0.05, 0.05, 0.03175, top="minecraft:gravel", mid="minecraft:gravel")],
        "steep": _own("stormstone"),
        "colors": (0x7A8AA4, 0x9AA8BC, 0x3A5A7A, 0x1E3448, 0x6E8A70, 0x5E7A62), "music": "stony_peaks"},
    "primeval_forest": {
        "climate": (0.7, 0.9), "replaces": [("forest", 0.15)], "scale": 0.6, "tags": ["animal", "kaw_woodland"],
        "surface": {"top": "minecraft:grass_block", "mid": "minecraft:dirt", "foundation": "minecraft:stone", "sea_floor": "minecraft:mud"},
        "patches": [_patch(0.22, 1.0, 0.0625, top="minecraft:podzol", mid="minecraft:dirt_with_roots"), _patch(0.3, 1.0, 0.04, top="minecraft:moss_block"),
                    _patch(-0.31, -0.27, 0.0625, top="minecraft:coarse_dirt"), _patch(0.62, 1.0, 0.5, top=_own("glowing_moss"))],
        "colors": (0x86B4D2, 0xA6C6A8, 0x2E7A5A, 0x1E4A3A, 0x4E8E34, 0x3E7E2C), "music": "mega_taiga"},
    "rock_gorges": {
        "climate": (1.6, 0.05), "replaces": [("savanna_plateau", 1.0), ("windswept_savanna", 1.0)], "scale": 0.6, "tags": ["animal", "savanna"],
        "surface": {"top": "minecraft:grass_block", "mid": "minecraft:dirt", "foundation": "minecraft:stone", "sea_floor": "minecraft:gravel"},
        "patches": [*_strata(), _patch(0.12, 0.3, 0.0625, top="minecraft:coarse_dirt"), _patch(0.3, 1.0, 0.0625, top=_own("rubble"), mid=_own("rubble"))],
        "steep": _own("shale"),
        "colors": (0xC0AA88, 0xCCB690, 0x4A6A6E, 0x2A3A38, 0xA89858, 0x958A50), "air": {"white_ash": 0.12}, "music": "stony_peaks"},
    # (in Java nur an warmen Stränden; hier trifft ein Anteil auch die kühlen, darum weniger Strand und dafür mehr lauwarmes Meer; Palmen siehe Landscape.warm)
    "coral_coast": {
        "climate": (0.95, 0.6), "replaces": [("beach", 0.22), ("lukewarm_ocean", 0.45)], "scale": 0.6, "tags": ["beach", "ocean", "warm"],
        "surface": {"top": "minecraft:sand", "mid": "minecraft:sand", "foundation": "minecraft:stone", "sea_floor": "minecraft:sand"},
        "patches": [], "colors": (0x7ACCF0, 0xC4ECF4, 0x2FD4C8, 0x0B5C66, 0x7ACC5A, 0x5ABC4A)},
    "royal_meadows": {
        "climate": (0.8, 0.5), "replaces": [("plains", 0.23)], "scale": 0.6, "tags": ["animal", "plains", "bee_habitat"],
        "surface": {"top": "minecraft:grass_block", "mid": "minecraft:dirt", "foundation": "minecraft:stone", "sea_floor": "minecraft:gravel"},
        "patches": [], "colors": (0x82B4FA, 0xC4DAFF, 0x3F76E4, 0x050533, 0x79C85A, 0x5FB848), "music": "meadow"},
    "mist_moor": {
        "climate": (0.6, 0.9), "replaces": [("swamp", 0.39)], "scale": 0.6, "tags": ["slime", "spawns_slimes_on_surface"], "builder": "swamp",
        "surface": {"top": "minecraft:grass_block", "mid": "minecraft:dirt", "foundation": "minecraft:stone", "sea_floor": "minecraft:mud"},
        "patches": [_patch(0.2, 1.0, 0.04, top=_own("peat"), mid=_own("peat")), _patch(0.3, 1.0, 0.0625, top="minecraft:mud"),
                    _patch(0.55, 1.0, 0.3, top="minecraft:moss_block"), _patch(-0.1, 0.2, 0.05, sea_floor=_own("peat"))],
        "colors": (0x707E86, 0x8C9A96, 0x4C5A3C, 0x1E2818, 0x6E7E4A, 0x5C6C3C), "fog": (6, 76), "murky": True, "music": "swampland"},
    # Die beiden nur in Bedrock (dazu_land.py, newlands.py)
    "dragon_graveyard": {
        "climate": (1.6, 0.0), "replaces": [("savanna", 0.2), ("desert", 0.18), ("badlands", 0.3), ("wooded_badlands", 0.3), ("eroded_badlands", 0.25)], "scale": 0.6,
        "tags": ["kaw_wasteland"],
        "surface": {"top": _own("red_earth"), "mid": _own("red_earth"), "foundation": "minecraft:stone", "sea_floor": _own("bone_sand")},
        "patches": [*_rust(), _patch(0.14, 0.42, 0.05, top=_own("cracked_red_earth")), _patch(-0.62, -0.36, 0.05, top=_own("bone_sand"), mid=_own("bone_sand")),
                    _patch(0.6, 1.0, 0.0625, top=_own("rust_rock"), mid=_own("rust_rock"))],
        "steep": _own("rust_rock"),
        "colors": (0xC29A86, 0xE3BC96, 0x6E5A4E, 0x3A2A24, 0xA8763F, 0x8F6238), "fog": (30, 176), "air": {"white_ash": 0.22, "red_spores": 0.03}, "music": "dripstone_caves"},
    "wisteria_vale": {
        "climate": (0.6, 0.7), "replaces": [("birch_forest", 0.25), ("flower_forest", 0.35), ("cherry_grove", 0.3), ("old_growth_birch_forest", 0.3)], "scale": 0.6,
        "tags": ["animal", "bee_habitat", "kaw_woodland"],
        "surface": {"top": "minecraft:grass_block", "mid": "minecraft:dirt", "foundation": "minecraft:stone", "sea_floor": "minecraft:clay"},
        "patches": [_patch(0.38, 0.62, 0.06, top="minecraft:moss_block")],
        "colors": (0xA6B6F6, 0xE4DAF8, 0x4FA8D8, 0x1E4A78, 0x7CC668, 0x6AB452), "haze": 0.62, "music": "cherry_grove"},
}


#: Das sattere Grün in den Landschaften von Minecraft (StandardBiomes.paint): Gras und Laub; dazu Wasser, Dunst und Musik, wie das Spiel sie dort hat –
#: ob ein Paket nur einzelne Angaben eines Bioms ersetzen kann, sagt die Doku nicht, darum steht alles dabei.
GREENS = [
    ("plains", 0x86C35C, 0x66B43C, 0x44AFF5), ("sunflower_plains", 0x86C35C, 0x66B43C, 0x44AFF5), ("meadow", 0x7EC064, 0x5CAE44, 0x44AFF5, "default", "meadow"),
    ("forest", 0x6BBA4E, 0x4CA62E, 0x1E97F2, None, "forest"), ("forest_hills", 0x6BBA4E, 0x4CA62E, 0x056BD1),
    ("flower_forest", 0x6BBA4E, 0x4CA62E, 0x20A3CC, None, "flower_forest"),
    ("birch_forest", 0x82C063, 0x64AE42, 0x0677CE, None, "birch_forest"), ("birch_forest_hills", 0x82C063, 0x64AE42, 0x0A74C4, None, "birch_forest_hills"),
    ("birch_forest_mutated", 0x82C063, 0x64AE42, 0x44AFF5, "default", "birch_forest_mutated"),
    ("birch_forest_hills_mutated", 0x82C063, 0x64AE42, 0x44AFF5, "default"),
    ("roofed_forest", None, 0x3F8A2A, 0x3B6CD1, None, "roofed_forest"), ("roofed_forest_mutated", None, 0x3F8A2A, 0x44AFF5, None, "roofed_forest_mutated"),
    ("taiga", 0x6FA56C, 0x508F52, 0x287082), ("taiga_hills", 0x6FA56C, 0x508F52, 0x236583), ("taiga_mutated", 0x6FA56C, 0x508F52, 0x1E6B82),
    ("mega_taiga", 0x6FA56C, 0x508F52, 0x2D6D77, None, "mega_taiga"), ("mega_taiga_hills", 0x6FA56C, 0x508F52, 0x286378),
    ("redwood_taiga_mutated", 0x6FA56C, 0x508F52, 0x44AFF5, "semi_humid", "redwood_taiga_mutated"),
    ("redwood_taiga_hills_mutated", 0x6FA56C, 0x508F52, 0x44AFF5, "semi_humid", "redwood_taiga_hills_mutated"),
    ("extreme_hills", 0x7EAE80, 0x5E9A62, 0x007BF7), ("extreme_hills_edge", 0x7EAE80, 0x5E9A62, 0x045CD5), ("extreme_hills_mutated", 0x7EAE80, 0x5E9A62, 0x0E63AB),
    ("extreme_hills_plus_trees", 0x7EAE80, 0x5E9A62, 0x0E63AB), ("extreme_hills_plus_trees_mutated", 0x7EAE80, 0x5E9A62, 0x0E63AB),
]


def _hex(value: int) -> str:
    return f"#{value:06x}"


def _greens(ctx) -> None:
    for name, grass, leaves, water, fog, music in ((*row, None, None)[:6] for row in GREENS):
        look = {"minecraft:grass_appearance": {"color": _hex(grass)} if grass else {"grass_is_shaded": True}, "minecraft:foliage_appearance": {"color": _hex(leaves)},
                "minecraft:water_appearance": {"surface_color": _hex(water)}, "minecraft:fog_appearance": {"fog_identifier": f"minecraft:fog_{fog or name}"},
                "minecraft:ambient_sounds": {"underwater_loop": "ambient.underwater.loop", "underwater_addition": {"asset": "ambient.underwater.additions", "chance": 0.01}}}
        if not grass:       # der dunkle Wald: dunkles Gras und braunes welkes Laub
            look["minecraft:dry_foliage_color"] = {"color": _hex(0x7B5334)}
        if music:
            look["minecraft:biome_music"] = {"music_definition": music}
        ctx.write("rp", f"biomes/{name}.client_biome.json", {"format_version": "1.21.120", "minecraft:client_biome": {
            "description": {"identifier": f"minecraft:{name}"}, "components": look}})


def write(ctx) -> None:
    """Schreibt die acht Biome: Boden und Klima (bp/biomes), Farben, Dunst, Musik (rp/biomes, rp/fogs)."""
    for name, b in BIOMES.items():
        full = f"{MOD}:{name}"
        warm, wet = b["climate"]
        builder = {"type": "minecraft:" + b.get("builder", "overworld"), "sea_floor_depth": 7, "sea_material": "minecraft:water",
                   **{f"{k}_material": v for k, v in b["surface"].items()}}
        if b.get("builder") == "swamp":
            builder["max_puddle_depth_below_sea_level"] = 1
        components = {
            "minecraft:climate": {"temperature": warm, "downfall": wet, "snow_accumulation": [0.125, 0.25] if warm < 0 else [0.0, 0.0]},
            "minecraft:replace_biomes": {"replacements": [{"dimension": "minecraft:overworld", "targets": [bedrock_biome(java)], "amount": share,
                                                           "noise_frequency_scale": b["scale"]} for java, share in b["replaces"]]},
            "minecraft:surface_builder": {"builder": builder},
            # (kaw_java: Wer dort umgeht, steht in der Java-Mod – spawns.py)
            "minecraft:tags": {"tags": ["overworld", "monster", f"kaw_{name}", *b["tags"], *(["kaw_java"] if name not in ("dragon_graveyard", "wisteria_vale") else [])]},
        }
        if b["patches"]:
            components["minecraft:surface_material_adjustments"] = {"adjustments": b["patches"]}
        if "steep" in b:
            components["minecraft:mountain_parameters"] = {"steep_material_adjustment": {"material": b["steep"], **dict.fromkeys(
                ("north_slopes", "south_slopes", "west_slopes", "east_slopes"), True)}}
        ctx.write("bp", f"biomes/{name}.json", {"format_version": "1.26.30", "minecraft:biome": {"description": {"identifier": full}, "components": components}})

        sky, haze, water, deep, grass, leaves = b["colors"]
        look = {"minecraft:sky_color": {"sky_color": _hex(sky)}, "minecraft:water_appearance": {"surface_color": _hex(water), "surface_opacity": 0.65},
                "minecraft:grass_appearance": {"color": _hex(grass)}, "minecraft:foliage_appearance": {"color": _hex(leaves)},
                "minecraft:dry_foliage_color": {"color": _hex(leaves)}, "minecraft:fog_appearance": {"fog_identifier": f"{MOD}:fog_{name}"}}
        if "air" in b:
            look["minecraft:precipitation"] = b["air"]
        if "music" in b:
            look["minecraft:biome_music"] = {"music_definition": b["music"]}
        ctx.write("rp", f"biomes/{name}.client_biome.json", {"format_version": "1.21.120", "minecraft:client_biome": {
            "description": {"identifier": full}, "components": look}})
        near, far = b.get("fog", (None, None))
        air = {"fog_start": near, "fog_end": far, "render_distance_type": "fixed"} if far else {"fog_start": b.get("haze", 0.92), "fog_end": 1.0, "render_distance_type": "render"}
        ctx.write("rp", f"fogs/{name}.json", {"format_version": "1.21.90", "minecraft:fog_settings": {"description": {"identifier": f"{MOD}:fog_{name}"}, "distance": {
            "air": {**air, "fog_color": _hex(haze)}, "weather": {"fog_start": near or 0.23, "fog_end": far or 0.7, "render_distance_type": air["render_distance_type"],
                                                                "fog_color": _hex(haze)},
            "water": {"fog_start": 0.0, "fog_end": 38 if b.get("murky") else 60, "fog_color": _hex(deep), "render_distance_type": "fixed"}}}})
    _greens(ctx)
    ctx.report(f"{len(BIOMES)} Biome")
