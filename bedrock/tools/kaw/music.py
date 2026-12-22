"""Musik: welche Welt und welcher Boss welches Stück hat, wie lang jedes dauert und was Minecraft an derselben Stelle spielen würde -> scripts/data/music.js
(gelesen von ambience/music.js); dazu rp/sounds/music_definitions.json.

Quelle sind WorldMusicThemes.java, BattleThemes.java und die Biome und Welten der Java-Mod."""
import json
import re

from . import vanillasounds
from .audio import native_rate
from .common import MOD

#: Name eines Bosses in BattleThemes.java -> sein Wesen, wo beide verschieden heißen
BOSSES = {**{e: f"{e}_dragon_boss" for e in ("fire", "ice", "lightning", "nature", "earth", "water", "shadow")}, **{f"mage_{e}": f"{e}_mage" for e in ("fire", "ice", "lightning", "nature", "earth", "water")},
          "mystic": "miss_mystik", "star": "asteria", "reef": "reef_colossus", "moth": "moth_queen", "keeper": "stone_keeper", "anni": "anni_troll", "anni2": "anni_troll", "void": "shattered_king",
          "forge": "glutschmied"}
WORLDS = {"Level.OVERWORLD": "minecraft:overworld", "Level.NETHER": "minecraft:nether", "Level.END": "minecraft:the_end"}


def seconds(data: bytes) -> float:
    """Dauer einer Vorbis-Datei: Die letzte Seite nennt ihre Stelle in Abtastwerten."""
    last = data.rindex(b"OggS")
    return int.from_bytes(data[last + 6:last + 14], "little") / native_rate(data)


def world_ids(java) -> dict:
    """„ShadowGate.SHADOW_WORLD“ -> „kingdomsatwar:shadow_world“."""
    found = dict(WORLDS)
    for file in java.base.rglob("*.java"):
        for name, path in re.findall(r"ResourceKey<Level> (\w+) = ResourceKey\.create\(Registries\.DIMENSION, KingdomsAtWar\.id\(\"(\w+)\"\)\)", file.read_text(encoding="utf-8")):
            found[f"{file.stem}.{name}"] = f"{MOD}:{path}"
    return found


def piece_of(attributes: dict) -> str | None:
    """Das Stück von Minecraft in einem Biom oder einer Welt, als Kennung von Bedrock."""
    sound = attributes.get("minecraft:audio/background_music", {}).get("default", {}).get("sound")
    if not isinstance(sound, str) or not sound.startswith("minecraft:"):
        return None
    return vanillasounds.bedrock(sound.split(":", 1)[1])


def run(ctx, java, ranges):
    lengths = {}
    source = json.loads(ctx.source(f"assets/{MOD}/sounds.json").read_text(encoding="utf-8"))
    for event in ranges:
        if event.startswith(("music.", "intro.")):
            first = source[event]["sounds"][0]
            path = (first if isinstance(first, str) else first["name"]).split(":", 1)[1]
            lengths[event] = round(seconds(ctx.source(f"assets/{MOD}/sounds/{path}.ogg").read_bytes()), 1)

    ids = world_ids(java)
    themes = (java.base / "world/music/WorldMusicThemes.java").read_text(encoding="utf-8")
    worlds, pauses = {}, set()
    for key, day, night, every, dry in re.findall(r"themes\.put\(([\w.]+), new Theme\(\"([\w.]+)\", (?:\"([\w.]+)\"|null), (\d+), (true|false)\)\)", themes):
        own = ids[key]
        world = {"day": day, **({"night": night} if night else {}), "every": int(every), **({"dry": True} if dry == "true" else {})}
        if own.startswith(MOD):
            world["others"] = piece_of(ctx.data("dimension_type")[own.split(":")[1]].get("attributes", {})) or "music.game"
        worlds[own] = world
    biomes = {}
    for name, biome in ctx.data("worldgen/biome").items():
        attributes = biome.get("attributes", {})
        piece = piece_of(attributes)
        if piece:
            biomes[f"{MOD}:{name}"] = piece
            default = attributes["minecraft:audio/background_music"]["default"]
            pauses.add((default["min_delay"], default["max_delay"]))
    if len(pauses) != 1:
        ctx.warn(f"Musik: verschiedene Pausen {sorted(pauses)}")

    battles = (java.base / "world/music/BattleThemes.java").read_text(encoding="utf-8")
    bosses = {}
    for theme, names in re.findall(r"put\((?:MINI_)?BOSSES, \"(\w+)\", ([^)]*)\)", battles):
        for name in re.findall(r"\"(\w+)\"", names):
            entity = BOSSES.get(name, name)
            if f"{MOD}:{entity}" not in ctx.entities:
                ctx.warn(f"Musik: Boss {name} ohne Wesen")
            bosses[entity] = theme
    bosses["realm_lord"] = "warrior"                                 # „Herrscher eines Reichs“ trägt in Java eine eigene Leiste

    needed = {w[k] for w in worlds.values() for k in ("day", "night") if k in w} | {f"music.battle_{t}_{n}" for t in bosses.values() for n in (1, 2)} | {"music.victory"}
    for piece in sorted(needed - set(lengths)):
        ctx.warn(f"Musik: Stück {piece} fehlt")
    line = lambda d: json.dumps(d, separators=(",", ":"))      # noqa: E731
    ctx.write("bp", "scripts/data/music.js", "// Erzeugt von tools/kaw/music.py. PIECES: eigene Stücke und ihre Dauer in Sekunden; WORLDS: Stück jeder Welt (every: jedes wievielte ist ein\n"
              "// eigenes, dry: nicht unter Wasser, others: das von Minecraft dort); BIOME_MUSIC: das von Minecraft je Biom; BOSSES: Kampfthema je Wesen; PAUSE in Ticks.\n"
              f"export const PIECES = {line(lengths)};\nexport const WORLDS = {line(worlds)};\nexport const BIOME_MUSIC = {line(biomes)};\nexport const BOSSES = {line(bosses)};\n"
              f"export const PAUSE = {line(list(min(pauses, default=(12000, 24000))))};\n")
    # In der Schöpfung (Kampf gegen Schrolli) spielt ihre stille Musik fast ohne Pause
    ctx.write("rp", "sounds/music_definitions.json", {"kaw_creation": {"event_name": "kaw.music.creation", "min_delay": 10, "max_delay": 30}})
    ctx.report(f"{len(lengths)} Musikstücke")
