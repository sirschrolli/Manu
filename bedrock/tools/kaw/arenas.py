"""Kampfwelten der Bosse: eigene leere Welten (bp/dimensions) mit eigenem Himmel (Biom, Nebel) und die Bühnen darin.

Die Bühnen, die Java baut (die Arkane Sphäre in sechs Elementen, die Schöpfung in drei Gestalten, Thronwelt und Weltenschlund), kommen aus dem Export
(`export/bauwerke.tar.xz`, Gruppe „arena“) als Kacheln unter bp/structures/kaw/arena; die übrigen Kampfwelten sind Abbilder des Horts, die das Script
zur Zeit des Kampfs aus der Welt schneidet (boss/core/island.js). Verzeichnis für die Scripts: bp/scripts/data/arenas.js."""
import json

import numpy as np

from .common import MOD

#: Kennung -> Himmel, Dunst, wo der Dunst beginnt und endet, Höhe der Wolken, Höhe der Welt (unten, Schichten), Gras, Laub, Wasser und die Regeln aus
#: BossArenaKind: reach (so weit reicht alles), fall (so tief darf man stürzen), pull (so nah am Hort wird man mitgezogen, so weit darüber/darunter),
#: spawn (zwischen diesen Abständen erscheinen die Kämpfer), space (Abstand zweier Kämpfe), home (Welt des Horts)
#: air: Asche in der Luft, Wahrscheinlichkeit in Java mal 60 (skies.py, OPEN) – nur eine Art, mehr erlaubt Bedrock keinem Biom
WORLDS = {
    "arcane_sphere": {"sky": 0x120A26, "fog": 0x2A1A4C, "near": 28, "far": 150, "clouds": 58, "low": 0, "height": 256, "green": (0x8EB971, 0x71A74D, 0x6A4AC8), "music": "end",
                      "reach": 46, "fall": 14, "pull": (14, 8), "spawn": (12, 15), "space": 1024, "floor": 100},
    "moon_stage": {"sky": 0x2A1F5C, "fog": 0x6A4A9A, "near": 48, "far": 260, "clouds": 34, "low": 0, "height": 256, "green": (0xA6F0BE, 0xF6A6C8, 0x4FA8D8),
                   "reach": 34, "fall": 30, "pull": (22, 12), "spawn": (9, 15), "home": f"{MOD}:fae_realm"},
    "ember_forge": {"sky": 0x3A0A04, "fog": 0x7A2208, "near": 30, "far": 200, "clouds": 150, "low": 0, "height": 256, "green": (0xBFB755, 0xAEA42A, 0x3F76E4), "music": "crimson_forest",
                    "air": {"ash": 0.48}, "reach": 40, "fall": 60, "pull": (20, 12), "spawn": (3, 7), "home": "minecraft:nether"},
    "star_canopy": {"sky": 0x070B24, "fog": 0x1A2450, "near": 60, "far": 300, "clouds": 20, "low": 0, "height": 256, "green": (0x8EB971, 0x71A74D, 0x6A7AE0), "music": "end",
                    "reach": 40, "fall": 34, "pull": (22, 14), "spawn": (4, 9), "home": "minecraft:the_end"},
    "error_space": {"sky": 0x0C0014, "fog": 0x2A0A3A, "near": 40, "far": 220, "clouds": 40, "low": -64, "height": 384, "green": (0x91BD59, 0x77AB2F, 0x3F76E4),
                    "reach": 36, "fall": 28, "pull": (22, 14), "spawn": (5, 10), "home": "minecraft:overworld"},
    "throne_realm": {"sky": 0x0B0618, "fog": 0x2A1A40, "near": 40, "far": 260, "clouds": 512, "low": -64, "height": 384, "green": (0x8EB971, 0x71A74D, 0x6A4AC8), "music": "deep_dark",
                     "reach": 48, "fall": 40, "pull": (26, 16), "spawn": (6, 13), "home": f"{MOD}:the_void"},
    "world_maw": {"sky": 0x12060A, "fog": 0x3A1012, "near": 30, "far": 240, "clouds": 512, "low": -64, "height": 384, "green": (0x8EB971, 0x71A74D, 0x8A3A2A), "music": "soulsand_valley",
                  "air": {"ash": 0.3}, "reach": 92, "fall": 48, "pull": (34, 18), "spawn": (15, 24), "home": f"{MOD}:the_abyss"},
    "creation": {"sky": 0x2A1C64, "fog": 0xF0BE86, "near": 90, "far": 460, "clouds": 98, "low": -64, "height": 384, "green": (0x9AE07A, 0x7ACC5A, 0x5AC8FF),
                 "music": "kaw_creation", "reach": 132, "fall": 70, "pull": (16, 10), "spawn": (16, 30), "home": "minecraft:overworld", "floor": 150},
}
SPACE = 4096
#: Bühnen, deren Boden im Export nicht auf der Höhe der Mitte liegt (gemessen): So viele Blöcke kommen sie höher
LIFT = {"throne_realm/0": 22}


def color(value: int) -> str:
    return f"#{value:06x}"


def world(ctx, name: str, w: dict) -> None:
    """Die leere Welt: Höhe, Biom, Himmel, Dunst."""
    own = f"{MOD}:{name}"
    ctx.write("bp", f"dimensions/{name}.json", {"format_version": "1.26.50", "minecraft:dimension": {"description": {"identifier": own}, "components": {
        "minecraft:generation": {"generator_type": "void"}, "minecraft:dimension_height": {"min_y": w["low"], "height_range": w["height"]},
        "minecraft:clouds": {"height": w["clouds"]}, "minecraft:default_biome": {"biome": own}}}})
    ctx.write("bp", f"biomes/{name}.json", {"format_version": "1.26.30", "minecraft:biome": {"description": {"identifier": own}, "components": {
        "minecraft:climate": {"temperature": 0.8, "downfall": 0.0, "snow_accumulation": [0.0, 0.0]}, "minecraft:tags": {"tags": [f"kaw_{name}", "kaw_arena"]}}}})
    grass, leaves, water = w["green"]
    air = {f"minecraft:precipitation": {k: v for k, v in w["air"].items()}} if w.get("air") else {}
    ctx.write("rp", f"biomes/{name}.client_biome.json", {"format_version": "1.21.120", "minecraft:client_biome": {"description": {"identifier": own}, "components": {
        "minecraft:sky_color": {"sky_color": color(w["sky"])}, "minecraft:fog_appearance": {"fog_identifier": f"{MOD}:fog_{name}"},
        "minecraft:water_appearance": {"surface_color": color(water)}, "minecraft:grass_appearance": {"color": color(grass)},
        "minecraft:foliage_appearance": {"color": color(leaves)}, "minecraft:dry_foliage_color": {"color": color(leaves)},
        **air, **({"minecraft:biome_music": {"music_definition": w["music"]}} if w.get("music") else {})}}})
    far = {"fog_start": w["near"], "fog_end": w["far"], "render_distance_type": "fixed", "fog_color": color(w["fog"])}
    ctx.write("rp", f"fogs/{name}.json", {"format_version": "1.21.90", "minecraft:fog_settings": {"description": {"identifier": f"{MOD}:fog_{name}"},
                                                                                                 "distance": {"air": far, "weather": far}}})


def rosette(sample, origin, cells) -> None:
    """Im Boden der Sphäre liegt in Java ein Sechsstern im Ring. Ein Stern aus zwei Dreiecken ist auch ein religiöses Zeichen, darum steht hier eine
    Blüte mit sechs Blättern und ein innerer Ring – aus denselben Steinen, mit denselben Lichtern."""
    y = -origin[1]
    size = cells.shape
    x, z = np.meshgrid(np.arange(size[0]) + origin[0], np.arange(size[2]) + origin[2], indexing="ij")
    d = np.hypot(x, z)
    layer = cells[:, y, :]
    inner = (d > 1.6) & (d < 9.9) & (layer >= 0)
    names = [s.partition("[")[0] for s in sample.data["palette"]]
    lit = np.array([any(w in n for w in ("lamp", "lantern", "glow", "shroom", "light")) for n in names])
    trim = int(np.bincount(layer[(np.abs(d - 10.4) < 0.45) & (layer >= 0)]).argmax())
    others = layer[inner & (layer != trim)]
    floor = int(np.bincount(others[~lit[others]]).argmax())
    layer[inner & (layer == trim)] = floor
    petals = 7.2 + 1.7 * np.cos(6 * (np.arctan2(z, x) - np.radians(30)))
    line = (np.abs(d - petals) < 0.55) | (np.abs(d - 3.9) < 0.5)
    layer[inner & line & ~lit[layer]] = trim


def run(ctx) -> None:
    for name, w in WORLDS.items():
        world(ctx, name, w)
    from . import structures
    source = structures.Source()
    builder = structures.Builder(ctx)
    stages = {}
    for full in source.names():
        group, _, rest = full.partition("/")
        if group != "arena" or rest.startswith("mirror_realm"):
            continue
        sample = source.sample(full)
        mason = structures.Mason(ctx, sample)
        origin, cells = sample.merged()
        origin = [origin[0], origin[1] + LIFT.get(rest, 0), origin[2]]
        if rest.startswith("arcane_sphere"):
            rosette(sample, origin, cells)
        name = "arena/" + rest.replace("/", "_")
        entry = {"box": [*origin, *(int(o + s - 1) for o, s in zip(origin, cells.shape))], "tiles": builder.tiles(name, origin, mason.structure(origin, cells))}
        marks = mason.marks(origin, cells)[2]
        if marks:
            entry["marks"] = marks
        stages[rest] = entry
    rules = {name: {k: w[k] for k in ("reach", "fall", "pull", "spawn", "home", "floor") if k in w} | {"space": w.get("space", SPACE)} for name, w in WORLDS.items()}
    ctx.write("bp", "scripts/data/arenas.js", "// Erzeugt von tools/kaw/arenas.py: die Kampfwelten (Regeln wie BossArenaKind) und ihre gebauten Bühnen (Ecken der Kacheln, vom Boden der Mitte aus).\n"
              f"export const ARENAS = {json.dumps(rules, separators=(',', ':'))};\nexport const STAGES = {json.dumps(stages, separators=(',', ':'))};\n")
    ctx.report(f"{len(WORLDS)} Kampfwelten, {len(stages)} Bühnen, {builder.files} Kacheln, {builder.bytes / 1e6:.1f} MB")
