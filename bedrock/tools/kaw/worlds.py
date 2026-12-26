"""Die eigenen Welten: Feenreich, Schattenwelt, Leere, Abgrund und Urmeer als leere Welten (bp/dimensions) mit eigenem Himmel.

Bedrock erlaubt eigenen Welten ohne Experiment nur den Erzeuger „void“ und ein einziges Biom. Das Gelände setzt darum das Script (bp/scripts/worlds),
und jede Gegend (in Java ein Biom) hat ihren eigenen Dunst, den das Script dem Spieler zeigt, solange er dort ist: `kingdomsatwar:land_<gegend>`, für
schwache Geräte dichter `kingdomsatwar:land_<gegend>_nah`. Die Farben kommen aus den Biomen der Java-Mod."""
from __future__ import annotations

from .common import MOD

STEP = 46

#: Welt -> Biom, das ihr den Himmel gibt, unterste Schicht, Schichten, Höhe der Wolken, Musik, Teilchen in der Luft, Regen, Gegenden (Name des Bioms in Java).
#: `sea`, `green`: Gegend, aus der die Farbe des Wassers bzw. von Gras und Laub der Oberwelt kommt, wo es davon anderswo kaum etwas gibt (gezählt an 64 Schollen: 86 % des
#: Wassers der Schattenwelt liegen im Schattenmeer, alles Wasser des Feenreichs in den Mondseen, 94 % des grünen Grases im Abgrund auf den Zerbrochenen Landen)
WORLDS = {
    "fae_realm": {"biome": "fae_meadows", "sea": "moonlit_lakes", "low": 0, "height": 256, "clouds": 182, "music": "cherry_grove",
                  "lands": ("fae_meadows", "glimmerwood", "fae_mushroom_grove", "moonlit_lakes", "thornwild")},
    "shadow_world": {"biome": "shadow_forest", "sea": "abyssal_sea", "low": -64, "height": 384, "clouds": 300, "music": "deep_dark", "air": {"white_ash": 0.35},
                     "lands": ("shadow_forest", "soul_marsh", "glimmer_meadows", "crystal_chasms", "pale_wastes", "shadow_peaks", "shadow_depths", "abyssal_sea",
                               "floating_isles")},
    "the_void": {"biome": "void_expanse", "green": "void_world_remnants", "low": -64, "height": 384, "clouds": 512, "music": "end",
                 "lands": ("void_expanse", "void_crystal_forest", "void_stardust_fields", "void_ruins", "void_shard_cliffs", "void_world_remnants")},
    "the_abyss": {"biome": "abyss_seam", "sea": "abyss_fractured_lands", "green": "abyss_fractured_lands", "low": -64, "height": 384, "clouds": 512, "music": "basalt_deltas", "air": {"ash": 0.36},
                  "lands": ("abyss_seam", "abyss_ember_falls", "abyss_fractured_lands", "abyss_shadow_chasm", "abyss_star_wreck")},
    "urmeer": {"biome": "urmeer_deep", "low": -32, "height": 288, "clouds": 178, "music": "water", "rain": 0.5,
               "lands": ("urmeer_deep", "urmeer_trench", "urmeer_glow_depths", "urmeer_kelp_forest", "urmeer_pearl_grounds", "urmeer_reef", "urmeer_coral_garden",
                         "urmeer_isles")},
    # (das Reich hinter den alten Spiegeln: eine Insel je Spiegel, bp/scripts/worlds/mirror.js; man soll sie ganz sehen)
    "mirror_realm": {"biome": "mirror_realm", "low": 0, "height": 256, "clouds": 74, "music": "water", "far": 190, "lands": ("mirror_realm",)},
}
#: So weit sieht man höchstens (Blöcke): dahinter ist noch kein Gelände (bp/scripts/worlds/settle.js: REACH). Auf schwachen Geräten weniger.
FAR, NEAR_FAR = 144, 92
#: Dichterer Dunst, solange ringsum noch Land oder ein Bauwerk entsteht (bp/scripts/worlds/air.js: LEVELS)
MISTS = (68, 48, 32, 20)
#: Wie weit man unter Wasser sieht
WATER = {"urmeer_coral_garden": 60, "urmeer_reef": 56, "urmeer_isles": 56, "urmeer_pearl_grounds": 52, "urmeer_deep": 46, "urmeer_kelp_forest": 40, "urmeer_trench": 34,
         "urmeer_glow_depths": 32}


def _look(ctx, name: str) -> dict:
    """Farben einer Gegend: Himmel, Dunst (Farbe, Anfang, Ende), Wasser, Gras, Laub."""
    biome = ctx.data("worldgen/biome")[name]
    look = {k.removeprefix("minecraft:visual/"): v for k, v in biome["attributes"].items() if k.startswith("minecraft:visual/")}
    colors = biome["effects"]
    return {"sky": look["sky_color"], "fog": look["fog_color"], "start": look.get("fog_start_distance"), "end": look.get("fog_end_distance"),
            "below": look.get("water_fog_color", look["fog_color"]), "water": colors["water_color"], "grass": colors.get("grass_color", "#8eb971"),
            "leaves": colors.get("foliage_color", "#71a74d")}


def _fog(ctx, name: str, land: str, look: dict, far: int) -> None:
    end = min(look["end"] or 340, far)
    # der Dunst beginnt so früh wie in Java, gemessen an der Sichtweite
    start = round(end * min(0.55, (look["start"] or 72) / (look["end"] or 340) + 0.08))
    air = {"fog_start": start, "fog_end": end, "render_distance_type": "fixed", "fog_color": look["fog"]}
    deep = {"fog_start": 2, "fog_end": WATER.get(land, 30), "render_distance_type": "fixed", "fog_color": look["below"]}
    ctx.write("rp", f"fogs/{name}.json", {"format_version": "1.21.90", "minecraft:fog_settings": {
        "description": {"identifier": f"{MOD}:{name}"}, "distance": {"air": air, "weather": air, "water": deep}}})


#: Anfänge von Textschlüsseln, die die Scripts aus Teilen zusammensetzen (worlds/gates.js, worlds/mirror.js): Der Bau findet sie dort nicht von selbst
TEXTS = tuple(f"{key}." for key in ("item.kingdomsatwar.rift_key", "item.kingdomsatwar.shadow_heart", "message.kingdomsatwar.mirror", "message.kingdomsatwar.abyss",
                                    "message.kingdomsatwar.void"))


def run(ctx) -> None:
    for key in ctx.java_lang["de_DE"]:
        if key.startswith(TEXTS):
            ctx.text_from(key, key)
    for name, w in WORLDS.items():
        own, look = f"{MOD}:{name}", _look(ctx, w["biome"])
        sea, green = (_look(ctx, w.get(key, w["biome"])) for key in ("sea", "green"))
        ctx.write("bp", f"dimensions/{name}.json", {"format_version": "1.26.50", "minecraft:dimension": {"description": {"identifier": own}, "components": {
            "minecraft:generation": {"generator_type": "void"}, "minecraft:dimension_height": {"min_y": w["low"], "height_range": w["height"]},
            "minecraft:clouds": {"height": w["clouds"]}, "minecraft:default_biome": {"biome": own}}}})
        ctx.write("bp", f"biomes/{name}.json", {"format_version": "1.26.30", "minecraft:biome": {"description": {"identifier": own}, "components": {
            "minecraft:climate": {"temperature": 0.7, "downfall": w.get("rain", 0.0), "snow_accumulation": [0.0, 0.0]},
            "minecraft:tags": {"tags": [f"kaw_{name}", "kaw_own_world"]}}}})
        air = {"minecraft:precipitation": w["air"]} if "air" in w else {}
        ctx.write("rp", f"biomes/{name}.client_biome.json", {"format_version": "1.21.120", "minecraft:client_biome": {"description": {"identifier": own}, "components": {
            "minecraft:sky_color": {"sky_color": look["sky"]}, "minecraft:fog_appearance": {"fog_identifier": f"{MOD}:fog_{name}"},
            "minecraft:water_appearance": {"surface_color": sea["water"]}, "minecraft:grass_appearance": {"color": green["grass"]},
            "minecraft:foliage_appearance": {"color": green["leaves"]}, "minecraft:dry_foliage_color": {"color": green["leaves"]},
            **air, "minecraft:biome_music": {"music_definition": w["music"]}}}})
        _fog(ctx, f"fog_{name}", w["biome"], look, w.get("far", FAR))
        for land in w["lands"]:
            for far, end in ((w.get("far", FAR), ""), (NEAR_FAR, "_nah"), *(((m, f"_{m}") for m in MISTS) if name != "mirror_realm" else ())):
                _fog(ctx, f"land_{land}{end}", land, _look(ctx, land), far)
    ctx.report(f"{len(WORLDS)} eigene Welten, {sum(len(w['lands']) for w in WORLDS.values())} Gegenden")
