"""Die Landschaften der Oberwelt und des Nethers unter eigenem Namen – damit Minecraft dort keine Standard-Bauwerke hinsetzt.

In der Java-Mod sind Minecrafts eigene Bauwerke abgeschaltet (leere Biom-Merkmale): Dörfer, Außenposten, Tempel, Villen, Monumente, Wracks, Ruinen, Kammern, Lager …
Bedrock kennt keinen Schalter dafür. Der Erzeuger fragt aber bei fast allen nach dem NAMEN des Bioms (gemessen auf dem Server 1.26.71 mit `/locate`): Steht an der
Stelle ein Biom mit anderem Namen, entsteht dort keins. Also bekommt jede Landschaft hier einen Zwilling „kingdomsatwar:mc_…“, der sie ganz ersetzt
(minecraft:replace_biomes, ohne Experiment) und sonst genau gleich ist: dasselbe Klima, derselbe Boden, dieselben Merkmale, nach denen Pflanzen, Erze und
Tiere fragen. Nachgemessen an 48 Gegenden: gleiche Höhen, gleiche Böden, gleich viele Bäume, gleiche Zeit. Es bleiben Portalruinen, Minen und Festungen mit Endportal: Nach
dem Biom fragt der Erzeuger bei ihnen nicht. Portalruinen räumt world/vanilla.js weg (auch im Nether), Minen world/mines.js (tools/kaw/mines.py), Festungen world/fort.js. Im Ende
lässt sich kein Biom ersetzen: Die Endstädte räumt world/cities.js (tools/kaw/cities.py).

Im Nether geht es genauso (die Ersetzung dort gibt es seit Format 1.26.0): Statt Minecrafts Festung ragt die Aschenesse aus der Lava, statt der Bastion steht die
Hortfeste, wie in der Java-Mod. Nachgemessen auf Samen 7 an zehn Gegenden von 128 × 128 Blöcken: `/locate` findet keine Festung und keine Bastion mehr, alles andere
liegt Block für Block, wie es war.

Alte Chunks behalten ihr Biom von Minecraft. Damit niemand zwei Namen kennen muss, übersetzt core/lands.js: Für jedes Script heißt die Ebene „minecraft:plains“.

Die Zahlen sind die des Spiels (Klima, Boden, Farben), hier knapp aufgeschrieben; was unsere acht Biome ohnehin ganz ersetzen (Frostgipfel,
Sturmküste, Felsschluchten), fehlt."""
from __future__ import annotations

from .common import MOD

STEP = 26
#: Vor dem Namen von Minecraft; core/lands.js kennt ihn auch
PREFIX = "mc_"
GRASS = ("grass_block", "dirt", "gravel", 7)
#: Name in Bedrock: (Temperatur, Niederschlag, Merkmale, Wasserfarbe, Boden und Form, Aussehen auf dem Gerät)
#:   Merkmale: „monster“ und „overworld“ hat fast jedes; „!monster“ = dieses nicht. Anders als im Spiel tragen Eisebene, Fluss und gefrorener Fluss „monster“ (in der
#:   Java-Fassung gehen dort nachts dieselben Monster um wie überall) und der Alte Birkenwald „overworld“ (sonst fehlten dort unsere Erze, Kobolde, Mimik und die Fledermäuse)
#:   ground   oben, darunter, Meeresgrund, Tiefe des Meeresgrunds        builder  Bauart des Bodens, wenn nicht die gewöhnliche
#:   patches  Flecken im Boden: (von, bis, Größe des Rauschens, {Schicht: Block})        steep  Block an steilen Nord- und Osthängen
#:   slide    ob oben Schnee abrutscht        snow  Schneehöhe (None: keine Angabe)        spawns  wie oft Tiere kommen
#: Aussehen: fog (sonst der des Bioms), music, atmosphere/color/lighting (Vibrant Visuals), dazu Farben von Gras und Laub
#: Schwefelhöhlen: Bänder im Fels nach einem eigenen Rauschen – (von, bis, Block)
SULFUR = ("minecraft:sulfur_cave_gradient", -5, (1.0, 0.0, 1.0), ((-0.4, -0.1, "cinnabar"), (0.0, 0.4, "sulfur"), (0.4, 1.0, "cinnabar")))
LANDS = {
    "plains": (0.8, 0.4, "animal plains bee_habitat", 0x44AFF5, {}, {}),
    "sunflower_plains": (0.8, 0.4, "animal mutated plains bee_habitat", 0x44AFF5, {}, {}),
    "ice_plains": (0.0, 0.5, "frozen ice ice_plains spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_snow_foxes spawns_white_rabbits", 0x14559B,
        {"snow": (0.25, 1.0), "spawns": 0.07}, {"color": "cold"}),
    "ice_plains_spikes": (0.0, 1.0, "frozen ice_plains mutated spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_white_rabbits", 0x14559B,
        {"snow": (0.5, 1.5), "ground": ("snow", "dirt", "gravel", 7), "spawns": 0.07},
        {"atmosphere": "ice_plains_spikes", "color": "ice_plains_spikes", "lighting": "ice_plains_spikes"}),
    "desert": (2.0, 0.0, "desert spawns_gold_rabbits spawns_warm_variant_farm_animals spawns_warm_variant_frogs", 0x32A598,
        {"ground": ("sand", "sand", "gravel", 7)}, {"music": "desert", "atmosphere": "desert", "color": "desert", "lighting": "desert"}),
    "swampland": (0.8, 0.9, "animal swamp spawns_slimes_on_surface slime swamp_water_huge_mushroom", 0x617B64,
        {"builder": {"type": "swamp", "max_puddle_depth_below_sea_level": 1}, "tint": ("noise", "#6a7039")},
        {"opacity": 0.65, "music": "swampland", "atmosphere": "swampland", "color": "swampland", "lighting": "swampland",
         "grass_appearance": {"color": {"color_map": "swamp_grass"}}, "foliage_appearance": {"color": {"color_map": "swamp_foliage"}},
         "dry_foliage_color": {"color": "#7B5334"}}),
    "mangrove_swamp": (0.8, 0.9, "mangrove_swamp spawns_slimes_on_surface spawns_warm_variant_farm_animals spawns_warm_variant_frogs slime", 0x3A7A6A,
        {"ground": ("mud", "mud", "mud", 7), "builder": {"type": "swamp", "max_puddle_depth_below_sea_level": 3}},
        {"music": "mangrove_swamp", "atmosphere": "mangrove_swamp", "color": "mangrove_swamp", "lighting": "mangrove_swamp",
         "grass_appearance": {"color": {"color_map": "swamp_grass"}}, "foliage_appearance": {"color": {"color_map": "mangrove_swamp_foliage"}},
         "dry_foliage_color": {"color": "#7B5334"}}),
    "forest": (0.7, 0.8, "animal forest bee_habitat oak_forest", 0x1E97F2, {}, {"music": "forest"}),
    "flower_forest": (0.7, 0.8, "animal flower_forest mutated bee_habitat", 0x20A3CC, {}, {"music": "flower_forest"}),
    "birch_forest": (0.6, 0.6, "animal birch forest bee_habitat", 0x0677CE, {}, {"music": "birch_forest"}),
    "birch_forest_mutated": (0.6, 0.6, "animal birch forest mutated bee_habitat overworld_generation", 0x44AFF5, {}, {"fog": "default", "music": "birch_forest_mutated"}),
    "roofed_forest": (0.7, 0.8, "animal forest no_legacy_worldgen roofed", 0x3B6CD1,
        {"humid": True},
        {"music": "roofed_forest", "atmosphere": "roofed_forest", "color": "roofed_forest", "lighting": "roofed_forest",
         "grass_appearance": {"grass_is_shaded": True}, "dry_foliage_color": {"color": "#7B5334"}}),
    "pale_garden": (0.7, 0.8, "pale_garden", 0x76889D,
        {"tint": ("#778272", "#878d76")},
        {"volume": 0, "atmosphere": "pale_garden", "color": "coolish", "lighting": "pale_garden", "grass_appearance": {"color": "#778272"},
         "foliage_appearance": {"color": "#878d76"}, "dry_foliage_color": {"color": "#A0A69C"}, "sky_color": {"sky_color": "#b9b9b9"}}),
    "dappled_forest": (0.6, 0.6, "animal dappled_forest forest spawns_cold_variant_farm_animals", 0x375154,
        {"patches": [(0.3, 1.0, 0.22, {"top": "coarse_dirt"})]},
        {"grass_appearance": {"color": "#df6827"}, "foliage_appearance": {"color": "#e68e30"}, "dry_foliage_color": {"color": "#8c3a04"},
         "sky_color": {"sky_color": "#7ca3ff"}}),
    "taiga": (0.25, 0.8, "animal forest taiga spawns_cold_variant_farm_animals", 0x287082, {"snow": (0.0, 0.25)}, {"color": "coolish"}),
    "cold_taiga": (-0.5, 0.4, "animal cold forest taiga spawns_cold_variant_farm_animals spawns_cold_variant_frogs", 0x205E83, {"snow": (0.125, 0.5)}, {"color": "cold"}),
    "mega_taiga": (0.3, 0.8, "animal forest mega rare taiga spawns_cold_variant_farm_animals", 0x2D6D77,
        {"patches": [(0.212, 1.0, 0.0625, {"top": "coarse_dirt"}), (-0.115, 0.212, 0.0625, {"top": "podzol"})]}, {"music": "mega_taiga", "color": "coolish"}),
    "redwood_taiga_mutated": (0.25, 0.8, "animal forest mega mutated taiga spawns_cold_variant_farm_animals", 0x44AFF5,
        {"patches": [(0.212, 1.0, 0.0625, {"top": "coarse_dirt"}), (-0.115, 0.212, 0.0625, {"top": "podzol"})]},
        {"fog": "semi_humid", "music": "redwood_taiga_mutated", "color": "coolish"}),
    "savanna": (1.2, 0.0, "animal savanna spawns_savanna_mobs spawns_warm_variant_farm_animals", 0x2C8B9C,
        {}, {"atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "extreme_hills": (0.2, 0.3, "animal extreme_hills spawns_cold_variant_farm_animals", 0x007BF7,
        {"snow": (0.0, 0.25), "patches": [(0.121, 1.0, 0.0625, {"mid": "stone", "top": "stone"})]}, {"color": "coolish"}),
    "extreme_hills_mutated": (0.2, 0.3, "animal extreme_hills mutated spawns_cold_variant_farm_animals", 0x0E63AB,
        {"patches": [(-1.0, -0.012, 0.0625, {"mid": "gravel", "top": "gravel"}), (0.024, 1.0, 0.0625, {"mid": "gravel", "top": "gravel"})]}, {"color": "coolish"}),
    "extreme_hills_plus_trees": (0.2, 0.3, "animal extreme_hills forest mountain spawns_cold_variant_farm_animals spawns_cold_variant_frogs", 0x0E63AB,
        {}, {"color": "coolish"}),
    "jungle": (0.95, 0.9, "animal jungle rare spawns_jungle_mobs spawns_warm_variant_farm_animals", 0x14A2C5,
        {}, {"music": "jungle", "atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "jungle_edge": (0.95, 0.8, "animal edge jungle spawns_jungle_mobs spawns_warm_variant_farm_animals", 0x0D8AE3,
        {}, {"music": "jungle_edge", "atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "bamboo_jungle": (0.95, 0.9, "animal bamboo jungle spawns_jungle_mobs spawns_warm_variant_farm_animals", 0x14A2C5,
        {}, {"music": "bamboo_jungle", "atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "mesa": (2.0, 0.0, "animal mesa spawns_mesa_mobs spawns_warm_variant_farm_animals surface_mineshaft", 0x4E7F81,
        {"ground": ("red_sand", "hardened_clay", "gravel", 7), "builder": {"type": "mesa", "bryce_pillars": False, "clay_material": "white_terracotta",
         "hard_clay_material": "hardened_clay", "has_forest": False}, "tint": ("#aea42a", "#90814d"), "spawns": 0.03},
        {"music": "mesa", "atmosphere": "mesa", "color": "mesa", "lighting": "mesa", "grass_appearance": {"color": "#90814d"},
         "foliage_appearance": {"color": "#aea42a"}}),
    "mesa_bryce": (2.0, 0.0, "animal mesa mutated spawns_mesa_mobs spawns_warm_variant_farm_animals surface_mineshaft", 0x497F99,
        {"ground": ("red_sand", "hardened_clay", "gravel", 7), "builder": {"type": "mesa", "bryce_pillars": True, "clay_material": "white_terracotta",
         "hard_clay_material": "hardened_clay", "has_forest": False}, "tint": ("#aea42a", "#90814d"), "spawns": 0.03},
        {"atmosphere": "mesa", "color": "mesa", "lighting": "mesa", "grass_appearance": {"color": "#90814d"}, "foliage_appearance": {"color": "#aea42a"}}),
    "mesa_plateau_stone": (2.0, 0.0, "animal mesa plateau rare stone spawns_mesa_mobs spawns_warm_variant_farm_animals surface_mineshaft", 0x55809E,
        {"ground": ("red_sand", "hardened_clay", "gravel", 7), "builder": {"type": "mesa", "bryce_pillars": False, "clay_material": "white_terracotta",
         "hard_clay_material": "hardened_clay", "has_forest": True}, "tint": ("#aea42a", "#90814d"), "spawns": 0.04},
        {"atmosphere": "mesa", "color": "mesa", "lighting": "mesa", "grass_appearance": {"color": "#90814d"}, "foliage_appearance": {"color": "#aea42a"}}),
    "meadow": (0.3, 0.8, "mountains meadow bee_habitat", 0x44AFF5, {"snow": None, "slide": False}, {"fog": "default", "music": "meadow"}),
    "cherry_grove": (0.3, 0.8, "mountains cherry_grove bee_habitat", 0x5DB7EF,
        {"snow": None, "slide": False, "tint": ("#b6db61", "#b6db61")},
        {"music": "cherry_grove", "grass_appearance": {"color": "#b6db61"}, "foliage_appearance": {"color": "#b6db61"}}),
    "grove": (-0.2, 0.8, "mountains cold grove spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_snow_foxes spawns_white_rabbits", 0x44AFF5,
        {"snow": (0.125, 0.25), "ground": ("snow", "dirt", "gravel", 7), "patches": [(0.35, 0.6, 0.1, {"top": "powder_snow"}),
         (0.45, 0.58, 0.1, {"mid": "powder_snow"})], "slide": False},
        {"fog": "default", "music": "grove", "color": "coolish"}),
    "snowy_slopes": (-0.3, 0.9, "frozen mountains spawns_cold_variant_frogs spawns_snow_foxes spawns_white_rabbits snowy_slopes spawns_cold_variant_farm_animals", 0x44AFF5,
        {"snow": (0.125, 0.5), "ground": ("snow", "snow", "gravel", 7), "patches": [(0.35, 0.6, 0.1, {"top": "powder_snow"}),
         (0.45, 0.58, 0.1, {"mid": "powder_snow"})], "slide": False, "steep": "stone"},
        {"fog": "default", "music": "snowy_slopes", "color": "coolish"}),
    "jagged_peaks": (-0.7, 0.9, "mountains frozen jagged_peaks spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_snow_foxes spawns_white_rabbits", 0x44AFF5,
        {"snow": (0.125, 0.25), "ground": ("snow", "stone", "stone", 7), "slide": False, "steep": "stone"}, {"fog": "dry", "music": "jagged_peaks", "color": "coolish"}),
    "stony_peaks": (1.0, 0.3, "mountains spawns_cold_variant_farm_animals spawns_cold_variant_frogs", 0x44AFF5,
        {"snow": None, "ground": ("stone", "stone", "gravel", 7), "patches": [(-0.0125, 0.0125, 0.015, {"mid": "calcite", "top": "calcite"})], "slide": False,
         "steep": "stone"},
        {"fog": "default", "music": "stony_peaks", "atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "river": (0.5, 0.5, "spawns_more_frequent_drowned spawns_reduced_water_ambient_mobs spawns_river_mobs river", 0x0084FF, {}, {"sea_music": True}),
    "frozen_river": (0.0, 0.5, "frozen river spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_river_mobs spawns_snow_foxes spawns_white_rabbits", 0x185390,
        {"snow": (0.125, 0.25)}, {"sea_music": True, "color": "cold"}),
    "beach": (0.8, 0.4, "beach warm", 0x157CAB, {"ground": ("sand", "sand", "gravel", 7)}, {}),
    "cold_beach": (0.05, 0.3, "beach cold spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_snow_foxes spawns_white_rabbits", 0x1463A5,
        {"snow": (0.125, 0.25), "ground": ("sand", "sand", "gravel", 7)}, {"color": "cold"}),
    "mushroom_island": (0.9, 1.0, "mooshroom_island spawns_without_patrols !monster", 0x8A8997,
        {"ground": ("mycelium", "dirt", "gravel", 7)}, {"atmosphere": "mushroom_island", "color": "mushroom_island", "lighting": "mushroom_island"}),
    "ocean": (0.5, 0.5, "ocean fast_fishing high_seas", 0x1787D4, {}, {"sea_music": True}),
    "deep_ocean": (0.5, 0.5, "deep ocean spawns_warm_variant_farm_animals fast_fishing high_seas", 0x1787D4, {}, {"sea_music": True}),
    "cold_ocean": (0.5, 0.5, "cold ocean spawns_cold_variant_farm_animals spawns_cold_variant_frogs fast_fishing high_seas", 0x2080C9,
        {}, {"sea_music": True, "color": "coolish"}),
    "deep_cold_ocean": (0.5, 0.5, "cold deep ocean spawns_cold_variant_farm_animals spawns_cold_variant_frogs fast_fishing high_seas", 0x2080C9,
        {}, {"sea_music": True, "color": "coolish"}),
    "lukewarm_ocean": (0.5, 0.5, "lukewarm ocean spawns_warm_variant_farm_animals fast_fishing high_seas temperate_ocean", 0x0D96DB,
        {"ground": ("grass_block", "dirt", "sand", 3)}, {"sea_music": True, "atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "deep_lukewarm_ocean": (0.5, 0.5, "deep lukewarm ocean spawns_warm_variant_farm_animals fast_fishing high_seas temperate_ocean", 0x0D96DB,
        {"ground": ("grass_block", "dirt", "sand", 7)}, {"sea_music": True, "atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "warm_ocean": (0.5, 0.5, "ocean warm spawns_warm_variant_farm_animals spawns_warm_variant_frogs fast_fishing high_seas temperate_ocean", 0x02B0E5,
        {"ground": ("grass_block", "dirt", "sand", 3)}, {"opacity": 0.55, "sea_music": True, "atmosphere": "warmish", "color": "warmish", "lighting": "warmish"}),
    "frozen_ocean": (0.0, 0.5, "frozen ocean spawns_polar_bears_on_alternate_blocks spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_snow_foxes spawns_white_rabbits fast_fishing high_seas", 0x2570B5,
        {"snow": (0.125, 0.25), "builder": {"type": "frozen_ocean"}, "patchy": True}, {"sea_music": True, "color": "cold"}),
    "deep_frozen_ocean": (0.5, 0.5, "deep frozen ocean spawns_cold_variant_farm_animals spawns_cold_variant_frogs spawns_polar_bears_on_alternate_blocks fast_fishing high_seas", 0x2570B5,
        {"snow": (0.125, 0.25), "builder": {"type": "frozen_ocean"}, "patchy": True}, {"sea_music": True, "color": "cold"}),
    # Höhlen: Hier entstünden sonst Prüfungskammern und die Antike Stadt
    "lush_caves": (0.9, 0.0, "caves lush_caves spawns_tropical_fish_at_any_height", 0x44AFF5, {"snow": None}, {"music": "lush_caves", "color": "warmish"}),
    "dripstone_caves": (0.2, 0.0, "caves dripstone_caves", 0x44AFF5, {"snow": None, "ground": ("stone", "dirt", "gravel", 7)}, {"fog": "default", "music": "dripstone_caves"}),
    "deep_dark": (0.8, 0.4, "caves deep_dark spawns_cold_variant_farm_animals spawns_cold_variant_frogs !monster", 0x44AFF5, {"snow": None}, {"fog": "default", "music": "deep_dark"}),
    "sulfur_caves": (0.8, 0.4, "caves sulfur_caves", 0x34BF89, {"snow": None, "veins": SULFUR}, {"music": "sulfur_caves", "color": "warmish", "grass_appearance": {"color": "#ABA64F"}}),
}


#: Der Nether. Name: (Merkmale, Boden – oben, darunter, Seegrund, Tiefe, oder Boden und Decke „capped“ mit Strand –, Flecken wie oben, dazu ob nur am Ufer, was in der
#: Luft schwebt, Wasserfarbe, Musik)
SHORE = ["variable.sea_level - 3", "variable.sea_level + 2"]
NETHER = {
    "hell": ("nether_wastes spawn_endermen spawn_few_piglins spawn_ghast spawn_magma_cubes spawns_nether_mobs spawn_zombified_piglin", ("netherrack", "netherrack", "netherrack", 7),
             [(-1.0, -0.4, 0.03125, True, "top sea_floor", "gravel"), (0.4, 1.0, 0.03125, True, "top mid sea_floor", "soul_sand")], {}, 0x905957, "hell"),
    "soulsand_valley": ("soulsand_valley spawn_ghast spawn_endermen", (("soul_sand", "soul_soil"), ("soul_sand", "soul_soil"), "gravel"), [], {"ash": 0.05}, 0x905957, "soulsand_valley"),
    "crimson_forest": ("netherwart_forest crimson_forest spawn_few_zombified_piglins spawn_piglin", ("crimson_nylium", "netherrack", "crimson_nylium", 1),
                       [(0.4, 1.0, 0.1, False, "top sea_floor", "netherrack"), (-0.75, -0.5, None, False, "top sea_floor", "nether_wart_block")],
                       {"red_spores": 0.25}, 0x905957, "crimson_forest"),
    "warped_forest": ("netherwart_forest warped_forest spawn_endermen", ("warped_nylium", "netherrack", "warped_nylium", 1), [(0.4, 1.0, 0.1, False, "top sea_floor", "netherrack")],
                      {"blue_spores": 0.25}, 0x905957, ""),
    "basalt_deltas": ("basalt_deltas spawn_many_magma_cubes spawn_ghast", (("basalt", "blackstone"), ("basalt",), None), [], {"white_ash": 2.0}, 0x3F76E4, "basalt_deltas"),
}


def block(name: str):
    return {"name": "minecraft:dirt", "states": {"dirt_type": "coarse"}} if name == "coarse_dirt" else f"minecraft:{name}"


def components(name: str) -> dict:
    """Alles über den Zwilling dieses Bioms, was der Server wissen muss."""
    warm, wet, tags, _, form, _ = LANDS[name]
    climate = {"downfall": wet, "temperature": warm}
    snow = form.get("snow", (0.0, 0.125))
    if snow:
        climate["snow_accumulation"] = list(snow)
    top, mid, bed, depth = form.get("ground", GRASS)
    special = dict(form.get("builder", {}))
    builder = {"type": "minecraft:" + special.pop("type", "overworld"), "sea_floor_depth": depth, "sea_floor_material": block(bed), "foundation_material": "minecraft:stone",
               "mid_material": block(mid), "top_material": block(top), "sea_material": "minecraft:water",
               **{key: block(value) if isinstance(value, str) else value for key, value in special.items()}}
    out = {
        "minecraft:climate": climate,
        "minecraft:replace_biomes": {"replacements": [{"dimension": "minecraft:overworld", "targets": [f"minecraft:{name}"], "amount": 1.0, "noise_frequency_scale": 1.0}]},
        "minecraft:surface_builder": {"builder": builder},
        "minecraft:tags": {"tags": [tag for tag in ("monster", "overworld", *tags.split()) if tag[0] != "!" and f"!{tag}" not in tags]},
    }
    if "patches" in form:
        out["minecraft:surface_material_adjustments"] = {"adjustments": [
            {"materials": {f"{layer}_material": block(b) for layer, b in layers.items()}, "noise_frequency_scale": scale, "noise_range": [low, high]}
            for low, high, scale, layers in form["patches"]]}
    slopes = {}
    if "steep" in form:
        slopes["steep_material_adjustment"] = {"material": block(form["steep"]), "north_slopes": True, "east_slopes": True}
    if not form.get("slide", True):
        slopes["top_slide"] = {"enabled": False}
    if slopes:
        out["minecraft:mountain_parameters"] = slopes
    if "tint" in form:
        grass, leaves = form["tint"]
        out["minecraft:map_tints"] = {"grass": {"type": "noise"} if grass == "noise" else {"type": "tint", "tint": grass}, "foliage": leaves}
    if "spawns" in form:
        out["minecraft:creature_spawn_probability"] = {"probability": form["spawns"]}
    if "veins" in form:                                    # derselbe Aufbau für die Oberfläche und darunter
        noise, octave, amplitudes, bands = form["veins"]
        out["minecraft:subsurface_builder"] = out["minecraft:surface_builder"] = {"builder": {
            "type": "minecraft:noise_gradient", "noise_descriptor": {"name": noise, "first_octave": octave, "amplitudes": list(amplitudes)},
            "non_replaceable_blocks": ["minecraft:bedrock"],
            "noise_block_specifiers": [{"range": {"min": low, "max": high}, "block": block(b)} for low, high, b in bands]}}
    if form.get("patchy"):
        out["minecraft:partially_frozen"] = {}
    if form.get("humid"):
        out["minecraft:humidity"] = {"is_humid": True}
    return out


def _hex(value: int) -> str:
    return f"#{value:06x}"


def look(name: str) -> dict:
    """… und was der Client malt und spielt. Unser satteres Grün (worldbiomes.GREENS) gilt auch für den Zwilling."""
    from .worldbiomes import GREENS
    *_, water, _, own = LANDS[name]
    green = next((row for row in GREENS if row[0] == name), None)
    out = {"minecraft:water_appearance": {"surface_color": _hex(green[3] if green else water), **({"surface_opacity": own["opacity"]} if "opacity" in own else {})},
           "minecraft:fog_appearance": {"fog_identifier": f"minecraft:fog_{own.get('fog', name)}"},
           "minecraft:water_identifier": {"water_identifier": "minecraft:default_water"},
           "minecraft:ambient_sounds": {"underwater_loop": "ambient.underwater.loop", "underwater_addition": {"asset": "ambient.underwater.additions", "chance": 0.01}}}
    for part, key, tail in (("atmosphere", "atmosphere_identifier", "atmospherics"), ("color", "color_grading_identifier", "color_grading"), ("lighting", "lighting_identifier", "lighting")):
        out[f"minecraft:{key}"] = {key: f"minecraft:{own.get(part) or 'default'}_{tail}"}
    music = {"music_definition": own["music"]} if "music" in own else {}
    if own.get("sea_music"):
        music["underwater_music"] = True
    if "volume" in own:
        music["volume_multiplier"] = own["volume"]
    if music:
        out["minecraft:biome_music"] = music
    for key in ("grass_appearance", "foliage_appearance", "dry_foliage_color", "sky_color"):
        if key in own:
            out[f"minecraft:{key}"] = own[key]
    if green:
        if green[1]:
            out["minecraft:grass_appearance"] = {"color": _hex(green[1])}
        out["minecraft:foliage_appearance"] = {"color": _hex(green[2])}
    return out


def below(name: str) -> dict:
    """Der Zwilling einer Landschaft des Nethers, für den Server."""
    tags, ground, patches, *_ = NETHER[name]
    if isinstance(ground[0], tuple):
        floor, ceiling, shore = ground
        builder = {"type": "minecraft:capped", "floor_materials": [block(b) for b in floor], "ceiling_materials": [block(b) for b in ceiling], "sea_material": "minecraft:lava",
                   "foundation_material": "minecraft:netherrack", **({"beach_material": block(shore)} if shore else {})}
    else:
        top, mid, bed, depth = ground
        builder = {"type": "minecraft:overworld", "sea_floor_depth": depth, "sea_floor_material": block(bed), "foundation_material": "minecraft:netherrack", "mid_material": block(mid),
                   "top_material": block(top), "sea_material": "minecraft:lava"}
    out = {
        "minecraft:climate": {"downfall": 0.0, "temperature": 2.0, "snow_accumulation": [0.0, 0.125]},
        "minecraft:replace_biomes": {"replacements": [{"dimension": "minecraft:nether", "targets": [f"minecraft:{name}"], "amount": 1.0, "noise_frequency_scale": 1.0}]},
        "minecraft:surface_builder": {"builder": builder},
        "minecraft:tags": {"tags": ["nether", *tags.split(), "spawns_warm_variant_farm_animals"]},
    }
    if patches:
        out["minecraft:surface_material_adjustments"] = {"adjustments": [
            {"materials": {f"{layer}_material": block(what) for layer in layers.split()}, "noise_range": [low, high],
             **({"noise_frequency_scale": scale} if scale else {}), **({"height_range": SHORE} if ashore else {})}
            for low, high, scale, ashore, layers, what in patches]}
    return out


def glow(name: str) -> dict:
    """… und für den Client."""
    *_, air, water, music = NETHER[name]
    sound = "ambient." + ("nether_wastes" if name == "hell" else name)
    return {"minecraft:fog_appearance": {"fog_identifier": f"minecraft:fog_{name}"}, "minecraft:water_appearance": {"surface_color": _hex(water)},
            "minecraft:ambient_sounds": {"addition": {"asset": f"{sound}.additions", "chance": 0.0111}, "loop": f"{sound}.loop", "mood": f"{sound}.mood",
                                         "underwater_loop": "ambient.underwater.loop", "underwater_addition": {"asset": "ambient.underwater.additions", "chance": 0.01}},
            "minecraft:atmosphere_identifier": {"atmosphere_identifier": f"minecraft:{name}_atmospherics"},
            "minecraft:color_grading_identifier": {"color_grading_identifier": "minecraft:default_color_grading"},
            "minecraft:lighting_identifier": {"lighting_identifier": "minecraft:nether_lighting"}, "minecraft:water_identifier": {"water_identifier": "minecraft:default_water"},
            "minecraft:biome_music": {"music_definition": music}, **({"minecraft:precipitation": air} if air else {})}


def run(ctx) -> None:
    twins = {name: (components(name), look(name)) for name in LANDS} | {name: (below(name), glow(name)) for name in NETHER}
    for name, (server, client) in twins.items():
        full = f"{MOD}:{PREFIX}{name}"
        ctx.write("bp", f"biomes/{PREFIX}{name}.json", {"format_version": "1.26.30", "minecraft:biome": {"description": {"identifier": full}, "components": server}})
        ctx.write("rp", f"biomes/{PREFIX}{name}.client_biome.json", {"format_version": "1.21.120", "minecraft:client_biome": {
            "description": {"identifier": full}, "components": client}})
    # Die Gerippe in den Seelensandtälern (Netherfossilien) sind in Bedrock kein Bauwerk, `/locate` kennt sie nicht: Eine Regel des Weltgenerators verstreut sie. Hier steht eine mit
    # demselben Namen, die nirgends gilt, und die gewinnt (gemessen: 71 Gerippe in fünf Tälern, danach keins; das Feature selbst zu ersetzen hilft nicht). Dort liegen unsere Riesengebeine.
    ctx.write("bp", "feature_rules/soulsand_valley_fossil_surface_feature.json", {"format_version": "1.13.0", "minecraft:feature_rules": {
        "description": {"identifier": "minecraft:soulsand_valley_fossil_surface_feature", "places_feature": "minecraft:nether_fossil_feature"},
        "conditions": {"placement_pass": "surface_pass", "minecraft:biome_filter": [{"test": "has_biome_tag", "operator": "==", "value": "kaw_nirgends"}]},
        "distribution": {"iterations": 0, "x": 0, "y": 0, "z": 0}}})
    ctx.report(f"{len(LANDS)} Landschaften der Oberwelt und {len(NETHER)} des Nethers ohne Standard-Bauwerke")
