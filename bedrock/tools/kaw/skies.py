"""Himmel, Nebel und Luft der eigenen Biome, aus den Biomen und Welten der Java-Mod (worldgen/biome, dimension, dimension_type).

- `fog_id("ashlands")` -> „kingdomsatwar:fog_ashlands“: Den Nebel gibt es auch für Biome, die in Bedrock keine sind (die Länder um die Drachennester); dann
  setzt ihn ein Script mit `player.fogSettings.push(…)`, siehe ambience/biomes.js. Nur die Gegenden der eigenen Welten macht worlds.py selbst.
- Legt ein anderes Thema ein Biom an (bp/biomes/<name>.json), bekommt es hier von selbst seine Farben (rp/biomes/<name>.client_biome.json), sofern das Thema
  sie nicht selbst schreibt. Niemand muss dafür etwas eintragen; dieser Schritt läuft nach allen, die Biome anlegen.
- scripts/data/air.js: was in der Luft schwebt und Bedrock nicht von selbst kann (Feenfunken, Sporen, Glühwürmchen …); ambience/biomes.js lässt es schweben."""
import json
import re

from . import vanillasounds, vaultart
from .common import MOD
from .javacode import strip_comments
from .lands import PREFIX
from .worldbiomes import bedrock_biome

STEP = 64
#: Reicht der Dunst in Java weiter als so viele Blöcke, richtet er sich in Bedrock nach der Sichtweite – sonst sähe man auf dem Handy den Rand der Welt
WIDE = 200
#: Was als Niederschlag geht: Teilchen von Java -> Feld von Bedrock. Mojang rechnet Crimson 0,025 zu 0,25 und Basaltdelta 0,118 zu 2; dazwischen liegt:
NATIVE = {"ash": "ash", "white_ash": "white_ash", "crimson_spore": "red_spores", "warped_spore": "blue_spores"}
DENSITY = 14
#: … unter dem offenen Himmel der Oberwelt mehr (so stehen auch Aschenfelder und Felsschluchten in worldbiomes.py)
OPEN = 60
#: Wo ein Wechsel im Quelltext ambience/music.js die Musik auflegt, schweigt Minecraft
QUIET = ("shadow_world", "the_void", "fae_realm", "urmeer", "the_abyss")
#: Musikstück von Bedrock -> sein Name in music_definitions, wo beide verschieden heißen
MUSIC = {"nether_wastes": "hell", "swamp_music": "swampland", "old_growth_taiga": "mega_taiga"}
#: So viele Teilchen je zwei Sekunden höchstens – in Java sind es rund um den Spieler bis zu 300 in der Sekunde
MOST = 16


def fog_id(biome: str) -> str:
    return f"{MOD}:fog_{biome.split(':')[-1]}"


class Skies:
    def __init__(self, ctx):
        self.ctx, self.biomes = ctx, ctx.data("worldgen/biome")
        self.kinds, self.world = ctx.data("dimension_type"), {}
        for name, d in ctx.data("dimension").items():
            source = d["generator"].get("biome_source", d["generator"].get("settings", {}))
            for biome in [b["biome"] for b in source.get("biomes", [])] + ([source["biome"]] if "biome" in source else []):
                self.world[biome.split(":")[1]] = name

    def value(self, name: str, key: str):
        """Eine Angabe des Bioms, sonst die seiner Welt."""
        own = self.biomes[name].get("attributes", {})
        kind = self.kinds.get(self.world.get(name), {}).get("attributes", {})
        return own.get(f"minecraft:{key}", kind.get(f"minecraft:{key}"))

    def air(self, name: str) -> list:
        return [(p["particle"]["type"].split(":")[1], p["probability"]) for p in self.value(name, "visual/ambient_particles") or []]

    def fog(self, name: str) -> dict:
        color, near, far = (self.value(name, f"visual/fog_{k}") for k in ("color", "start_distance", "end_distance"))
        color = color or "#0b080c"                                    # die Biome des Ends sagen es nicht: wie dort
        if far is None:
            air = {"fog_start": 0.92, "fog_end": 1.0, "render_distance_type": "render"}
        elif far >= WIDE:
            air = {"fog_start": round(max(0.45, min(0.8, 1.5 * near / far + 0.25)), 2), "fog_end": 1.0, "render_distance_type": "render"}
        else:
            air = {"fog_start": near, "fog_end": far, "render_distance_type": "fixed"}
        deep = self.value(name, "visual/water_fog_color") or "#050533"
        murky = self.value(name, "visual/water_fog_end_distance")
        limit = 38 if isinstance(murky, dict) or murky and murky < 60 else 60
        water = {"fog_start": 0.0, "fog_end": limit, "fog_color": deep, "render_distance_type": "fixed", "transition_fog": {
            "init_fog": {"fog_start": 0.0, "fog_end": 0.01, "fog_color": deep, "render_distance_type": "fixed"}, "min_percent": 0.25, "mid_seconds": 5, "mid_percent": 0.6, "max_seconds": 30}}
        return {"format_version": "1.21.90", "minecraft:fog_settings": {"description": {"identifier": fog_id(name)},
                                                                        "distance": {"air": {**air, "fog_color": color}, "weather": {**air, "fog_color": color}, "water": water}}}

    def look(self, name: str) -> dict:
        """Farben, Luft und Musik eines Bioms (rp/biomes)."""
        effects, parts = self.biomes[name].get("effects", {}), {"minecraft:fog_appearance": {"fog_identifier": fog_id(name)}}
        sky = self.value(name, "visual/sky_color")
        if sky:
            parts["minecraft:sky_color"] = {"sky_color": sky}
        if "water_color" in effects:
            parts["minecraft:water_appearance"] = {"surface_color": effects["water_color"], "surface_opacity": 0.65}
        for key, component in (("grass_color", "minecraft:grass_appearance"), ("foliage_color", "minecraft:foliage_appearance"), ("dry_foliage_color", "minecraft:dry_foliage_color")):
            if key in effects:
                parts[component] = {"color": effects[key]}
        falling = {NATIVE[p]: round(chance * DENSITY, 3) for p, chance in self.air(name) if p in NATIVE}
        if falling:
            parts["minecraft:precipitation"] = falling
        if self.world.get(name) in QUIET:
            parts["minecraft:biome_music"] = {"music_definition": ""}
        else:
            sound = (self.value(name, "audio/background_music") or {}).get("default", {}).get("sound")
            piece = vanillasounds.bedrock(sound.split(":", 1)[1]) if isinstance(sound, str) and sound.startswith("minecraft:music.") else None
            if piece:
                last = piece.rsplit(".", 1)[-1]
                parts["minecraft:biome_music"] = {"music_definition": MUSIC.get(last, last)}
        return {"format_version": "1.21.120", "minecraft:client_biome": {"description": {"identifier": f"{MOD}:{name}"}, "components": parts}}


#: Gemalte Himmel: Quelltext, Eintrag dort, Bild und wie viele Felder es je Zeile hat
VAULTS = {"abyss": ("client/abyss/AbyssSkyRenderer.java", "Rift", "abyss_rifts", 2), "creation": ("client/creator/CreationSkyRenderer.java", "Element", "creation_sky", 4)}


def vaults(ctx) -> int:
    """Die Bilder am Himmel des Abgrunds und der Schöpfung, wie sie im Java-Quelltext stehen (gezeigt von ambience/vault.js)."""
    tables = {}
    for name, (source, entry, picture, columns) in VAULTS.items():
        text = strip_comments((ctx.main.parent / "java/io/github/sirschrolli/kingdomsatwar" / source).read_text(encoding="utf-8"))
        rows = [[json.loads(re.sub(r"(?<=\d)f$", "", v.strip())) for v in m.group(1).split(",")] for m in re.finditer(rf"new {entry}\(([^()]*)\)", text)]
        if not rows:
            ctx.warn(f"kein Himmel in {source}")
        ctx.copy_texture(f"environment/{picture}", f"particle/vault_{name}")
        tables[name] = {"columns": columns, "pictures": rows}
    tables |= vaultart.run(ctx)
    ctx.write("bp", "scripts/data/vaults.js", "// Erzeugt von tools/kaw/skies.py aus AbyssSkyRenderer und CreationSkyRenderer: [Gier, Winkel vom Zenit, Drehung, halbe Breite, halbe Höhe (bei\n"
              "// Abstand 100), Feld im Bild, Helligkeit, …]; Abgrund: …, Phase, Takt, Abstand der Flammenstöße]; Schöpfung: …, Drehung je Sekunde, Takt, erst Wahre Gestalt?, erst\n"
              "// Allmächtiger?]; Feenreich, Schattenwelt, Leere (vaultart.py): …, Funkeln, Takt, Phase, Farbe].\n"
              f"export const VAULTS = {json.dumps(tables, separators=(',', ':'))};\n")
    return sum(len(t["pictures"]) for t in tables.values())


def often(chance: float) -> int:
    """Je zwei Sekunden so viele, wie in Java rund um den Kopf entstehen (26.680 Versuche je Sekunde, ein Zwanzigstel davon in Sichtnähe), höchstens MOST."""
    return max(1, min(MOST, round(26680 * chance * 2 / 20)))


def standard(ctx) -> dict:
    """Was in den Landschaften von Minecraft schwebt (StandardBiomes.air): Glühwürmchen im dunklen Wald und im Sumpf, Sporen über Wiese und Blumenwald,
    Schneeflocken an den Hängen – das macht das Script. Die weiße Asche der Tafelländer kann das Spiel selbst: Sie kommt in die Farben des Bioms."""
    text = strip_comments((ctx.main.parent / "java/io/github/sirschrolli/kingdomsatwar/worldgen/overworld/StandardBiomes.java").read_text(encoding="utf-8"))
    floating = {}
    for names, kind, chance in re.findall(r"\bair\(List\.of\(([^)]*)\),\s*new AmbientParticle\(ParticleTypes\.(\w+), ([\d.]+)f\)\)", text):
        kind, chance = kind.lower(), float(chance)
        for biome in (bedrock_biome(java.lower()) for java in re.findall(r"Biomes\.(\w+)", names)):
            if kind not in NATIVE:
                floating.setdefault(biome, []).append([kind, often(chance)])
                continue
            path = f"biomes/{PREFIX}{biome.split(':')[1]}.client_biome.json"
            look = json.loads((ctx.rp / path).read_text(encoding="utf-8"))
            look["minecraft:client_biome"]["components"].setdefault("minecraft:precipitation", {})[NATIVE[kind]] = round(chance * OPEN, 3)
            ctx.rewrite("rp", path, look)
    if not floating:
        ctx.warn("StandardBiomes.java: nichts, was in der Luft schwebt")
    return floating


def run(ctx):
    skies = Skies(ctx)
    fogs = looks = 0
    for name in skies.biomes:
        # wer sein Biom selbst einfärbt (Oberwelt, Kampfwelten), schreibt auch seinen Nebel; die Gegenden der eigenen Welten macht worlds.py (land_…)
        if (ctx.rp / f"fogs/{name}.json").exists() or (ctx.rp / f"fogs/land_{name}.json").exists():
            continue
        ctx.write("rp", f"fogs/{name}.json", skies.fog(name))
        fogs += 1
    for name in skies.biomes:
        if (ctx.bp / f"biomes/{name}.json").exists() and not (ctx.rp / f"biomes/{name}.client_biome.json").exists():
            ctx.write("rp", f"biomes/{name}.client_biome.json", skies.look(name))
            looks += 1
    floating = standard(ctx)
    for name in skies.biomes:
        rows = [[p, often(chance)] for p, chance in skies.air(name) if p not in NATIVE and chance > 0.0001]
        if rows:
            floating[f"{MOD}:{name}"] = rows
    ctx.write("bp", "scripts/data/air.js", "// Erzeugt von tools/kaw/skies.py: was in der Luft eines Bioms schwebt – [Teilchen, Zahl je zwei Sekunden rund um den Spieler].\n"
              f"export const AIR = {json.dumps(floating, separators=(',', ':'))};\n")
    ctx.report(f"{fogs} Nebel, {looks} Biome eingefärbt, {len(floating)} mit Teilchen in der Luft, {vaults(ctx)} Bilder am Himmel")
