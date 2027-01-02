"""Welche Bauart zu welcher Landschaft gehört. In Java fragt jedes dieser Bauwerke beim Planen das Biom: Der Eingang eines Dungeons sagt, was darunter wartet, das
Köhlerlager steht aus dem Holz seines Waldes, die Ausgrabung zeigt den Boden ihrer Gegend.

    fits("dungeon", "dungeon_ice", "minecraft:desert")   ->  False        (Art, `info["sample"]` der Spielart, Biom mit dem Namen von Bedrock)
    looks(sites)   ->  trägt bei solchen Arten `looks` ein: {Biom: [Nummern der Spielarten, die dort passen]}; nimmt, wer in der Welt auswählt"""
from __future__ import annotations

from .siterules import _BADLANDS, _JUNGLE, _SAVANNA, _name


def _set(*names) -> set:
    return {_name(n) for n in names}


#: Der Reihe nach wie in DungeonSite.theme: Das erste, das passt, gilt; sonst die Gruft
THEMES = (
    ("ice", _set("snowy_plains", "ice_spikes", "snowy_taiga", "frozen_river", "snowy_beach", "frozen_peaks", "jagged_peaks", "snowy_slopes", "grove", "frozen_ocean",
                 "kaw:frost_peaks")),
    ("sunken", _set("beach", "kaw:coral_coast", "swamp", "mangrove_swamp")),
    ("tomb", _set("desert", *_BADLANDS)),
    ("nest", _set("dark_forest", "pale_garden", *_JUNGLE)),
    ("fungal", _set("mushroom_fields", "old_growth_pine_taiga", "old_growth_spruce_taiga")),
    ("clockwork", _set("stony_peaks", "meadow", "windswept_hills", "windswept_gravelly_hills", "windswept_forest")),
    ("forge", _set(*_SAVANNA, "kaw:ash_fields", "kaw:rock_gorges")),
)
#: CharcoalCamp: das Holz (0 Eiche, 1 Fichte, 2 Birke, 3 Schwarzeiche, 4 Tropenholz, 5 Akazie, 6 Kirsche, 7 Mangrove)
WOODS = {
    1: _set("taiga", "snowy_taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "windswept_forest"),
    2: _set("birch_forest", "old_growth_birch_forest"), 3: _set("dark_forest", "pale_garden"), 4: _set(*_JUNGLE), 5: _set(*_SAVANNA, *_BADLANDS), 6: _set("cherry_grove"),
    7: _set("swamp", "mangrove_swamp"),
}
COLD_SEA = _set("frozen_ocean", "ocean", "cold_ocean", "deep_frozen_ocean", "deep_cold_ocean", "deep_ocean")
#: Boden der Gegend, wenn es nicht die Wiese ist (die Muster dazu leitet pflege_boden.py ab): Art -> {Endung des Musters: Biome}
SAND, RED = _set("desert"), _set(*_BADLANDS)
GROUND = {
    "dig_site": {"sand": SAND, "red": RED},
    "bandit_camp": {"sand": SAND, "red": RED, "snow": _set("snowy_plains", "grove")},
    "error_zone": {"sand": SAND, "red": RED, "snow": _set("snowy_plains", "snowy_taiga", "grove")},
}


def fits(kind: str, sample: str, biome: str) -> bool:
    """Gehört diese Bauart in dieses Biom? (Arten, denen es gleich ist: immer.)"""
    if kind == "dungeon":
        return sample == "dungeon_" + next((name for name, biomes in THEMES if biome in biomes), "crypt")
    if kind == "charcoal_camp":
        wood = next((n for n, biomes in WOODS.items() if biome in biomes), 0)
        return sample == ("charcoal_camp" if wood == 1 else f"charcoal_camp_{wood}")
    if kind == "clam_field":
        return sample == ("clam_field_cold" if biome in COLD_SEA else "clam_field")
    if kind in GROUND:
        ground = next((end for end, biomes in GROUND[kind].items() if biome in biomes), None)
        return sample == (f"{kind}_{ground}" if ground else kind)
    return True


KINDS = ("dungeon", "charcoal_camp", "clam_field", *GROUND)


def looks(sites: dict, homes: dict) -> None:
    """`homes`: {Art: [Biome, in denen sie stehen darf]}."""
    for kind in KINDS:
        site = sites.get(kind)
        if site:
            site["looks"] = {biome: found for biome in homes.get(kind, ())
                             if (found := [i for i, v in enumerate(site["variants"]) if fits(kind, v["info"].get("sample", kind), biome)])}
