"""Klangwelten der Biome: liest die Bauketten aus AmbienceProfiles.java (`put(BIOM, AmbienceProfile.builder().wind("wind_breeze", 0.2f)…)`) -> scripts/data/ambience.js,
gelesen von ambience/biomes.js."""
import json
import re

from .common import MOD
from .javacode import strip_comments
from .worldbiomes import bedrock_biome

STEP = 61
#: Biome von Minecraft, in denen es nicht regnet (die eigenen sagen es selbst)
DRY = ("desert", "savanna", "savanna_plateau", "windswept_savanna", "badlands", "wooded_badlands", "eroded_badlands", "the_end", "end_highlands", "end_midlands", "end_barrens", "small_end_islands", "deep_dark",
       "dripstone_caves", "lush_caves")
#: Nur Namen dieser Aufrufe gehören zur Kette
CALLS = ("wind", "outside", "day", "night", "everywhere", "bed", "spot", "sky", "close", "far")
#: Klangwelten der beiden Landschaften, die es nur in Bedrock gibt – so aufgebaut, wie run() sie ausgibt
_near, _far, _high = (3, 9, -2, 3, 0, 0.8, 1), (10, 30, -2, 8, 1, 1, 1), (15, 40, 12, 32, 1, 1, 1)
ONLY_HERE = {
    # trockener Wind, Sand und Kiesel; nachts flüstert es, und ganz fern ruft noch einmal ein Drache
    "dragon_graveyard": {"beds": [["wind_dry", 0.42, 0, 0.08, 1.2, 0.9], ["whispers", 0.05, 2, 0, 0.85, 0]],
                         "spots": [["sand_wind", 1.5, 0, *_far], ["pebbles", 0.9, 0, *_far], ["desert_brush", 0.8, 0, *_near], ["bird_crow", 0.7, 1, *_far], ["bird_buzzard", 0.5, 1, *_high],
                                   ["wood_creak", 0.4, 0, *_far], ["rock_grind", 0.25, 0, *_far], ["wolf_howl", 0.2, 2, *_far], ["dragon_far", 0.16, 3, 30, 60, 4, 30, 1, 0.7, 0.9]]},
    # ein leiser Hauch, Blätter, Bienen und Singvögel; nachts Nachtigall, Frösche, Glühwürmchen und ein feines Klingen
    "wisteria_vale": {"beds": [["wind_breeze", 0.18, 0, 0.08, 1.2, 0.9], ["magic_grove", 0.06, 2, 0, 0.85, 0]],
                      "spots": [["leaves_rustle", 2.0, 0, *_far], ["bees", 1.3, 1, *_near], ["bird_finch", 0.45, 1, *_far], ["bird_blackbird", 0.4, 1, *_far], ["bird_nightingale", 0.7, 2, *_far],
                                ["water_flow", 0.5, 0, *_near], ["frog", 0.5, 2, *_far], ["fireflies", 1.4, 2, *_near], ["crystal_chime", 0.3, 2, *_far], ["sparkle", 0.3, 2, *_near]]},
}
TIMES = {"ALWAYS": 0, "DAY": 1, "NIGHT": 2, "DUSK": 3}


def closing(text: str, start: int) -> int:
    """Stelle der Klammer, die die bei `start` schließt."""
    depth, quoted = 0, False
    for i in range(start, len(text)):
        c = text[i]
        if c == '"':
            quoted = not quoted
        elif not quoted:
            depth += (c in "({") - (c in ")}")
            if depth == 0:
                return i
    raise ValueError("Klammer schließt nicht")


def arguments(text: str) -> list:
    out, depth, quoted, last = [], 0, False, 0
    for i, c in enumerate(text):
        if c == '"':
            quoted = not quoted
        elif not quoted:
            depth += (c in "({") - (c in ")}")
            if c == "," and depth == 0:
                out.append(text[last:i].strip())
                last = i + 1
    return [*out, text[last:].strip()] if text.strip() else []


class Reader:
    def __init__(self, java):
        self.java = java
        text = strip_comments((java.base / "world/ambience/AmbienceProfiles.java").read_text(encoding="utf-8"))
        self.methods = {}
        for m in re.finditer(r"private static void (\w+)\(([^)]*)\)\s*\{", text):
            end = closing(text, m.end() - 1)
            names = [p.split()[-1] for p in arguments(m.group(2))]
            self.methods[m.group(1)] = (names, text[m.end():end])
        self.profiles, self.fallbacks, self.ids = {}, {}, {}

    # ------------------------------------------------------------------------------------------------------------------------- einzelne Ausdrücke
    def number(self, text: str, known: dict) -> float:
        result = 1.0
        for part in text.split("*"):
            part = part.strip()
            result *= known[part] if part in known else float(part.rstrip("fFdD"))
        return round(result, 4)

    def biome(self, text: str) -> str:
        """„Biomes.PLAINS“, „VoidBiomes.EXPANSE“, „….DungeonTheme.CRYPT.biome()“ -> Kennung der Java-Fassung."""
        parts = text.replace(".biome()", "").split(".")
        owner, name = parts[-2], parts[-1]
        if owner == "Biomes":
            return "minecraft:" + name.lower()
        key = (owner, name)
        if key not in self.ids:
            source = next(self.java.base.rglob(f"{owner}.java")).read_text(encoding="utf-8")
            found = re.search(rf"\b{name}\s*=\s*(?:key|ResourceKey\.create)\([^\"]*\"(\w+)\"", source) or re.search(rf"\b{name}\(\s*\"(\w+)\"", source)
            if not found:
                raise ValueError(f"Biom {text} nicht gefunden")
            path = found.group(1)
            self.ids[key] = f"{MOD}:dungeon_{path}" if owner == "DungeonTheme" and not path.startswith("dungeon_") else f"{MOD}:{path}"
        return self.ids[key]

    # ------------------------------------------------------------------------------------------------------------------------------------ Bauketten
    def chain(self, text: str, known: dict) -> list:
        """Alle Aufrufe einer Kette der Reihe nach; Aufrufe von Bausteinen (`woodland(b, 1.0f)`) werden eingesetzt."""
        out = []
        for m in re.finditer(r"(?<![\w.])(\w+)\(|\.(\w+)\(|AmbienceProfiles::(\w+)", text):
            helper, call, reference = m.groups()
            if reference:
                names, body = self.methods[reference]
                out += self.chain(body, {})
            elif helper in self.methods:
                names, body = self.methods[helper]
                values = arguments(text[m.end():closing(text, m.end() - 1)])
                out += self.chain(body, {n: self.number(v, known) for n, v in zip(names[1:], values[1:])})
            elif call in CALLS:
                out.append(self.call(call, arguments(text[m.end():closing(text, m.end() - 1)]), known))
        return out

    def call(self, name: str, args: list, known: dict):
        """Ein Aufruf -> ("bed", [Klang, Lautstärke, Zeit, drinnen, Regen, Höhe]) oder ("spot", [Klang, je Minute, Zeit, nah, fern, tief, hoch, draußen, Lautstärke, Tonhöhe])."""
        number = lambda i: self.number(args[i], known)      # noqa: E731
        if name == "bed":
            args = arguments(re.search(r"Bed\((.*)\)$", args[0], re.S).group(1))
            return "bed", [args[0].strip('"'), number(1), TIMES[args[2].split(".")[-1]], number(3), number(4), number(5)]
        sound = args[0].strip('"')
        if name in ("wind", "outside", "day", "night"):
            time, indoor, rain, high = {"wind": (0, 0.08, 1.2, 0.9), "outside": (0, 0, 0.85, 0), "day": (1, 0, 0.15, 0), "night": (2, 0, 0.3, 0)}[name]
            return "bed", [sound, number(1), time, indoor, rain, high]
        if name == "everywhere":
            return "bed", [sound, number(1), 0, number(2), 1, 0]
        time = TIMES[args[2].split(".")[-1]]
        if name == "spot" and len(args) > 3:
            return "spot", [sound, number(1), time, number(3), number(4), number(5), number(6), int(args[7] == "true"), number(8), number(9)]
        near, far, low, high, outdoors, volume = {"spot": (10, 30, -2, 8, 1, 1), "sky": (15, 40, 12, 32, 1, 1), "close": (3, 9, -2, 3, 0, 0.8), "far": (30, 60, -6, 20, 0, 1)}[name]
        return "spot", [sound, number(1), time, near, far, low, high, outdoors, volume, 1]

    def profile(self, calls: list) -> dict:
        return {"beds": [c for kind, c in calls if kind == "bed"], "spots": [c for kind, c in calls if kind == "spot"]}

    def read(self):
        for name, (_, body) in self.methods.items():
            variables = {}
            for m in re.finditer(r"AmbienceProfile\.Builder (\w+) = AmbienceProfile\.builder\(\);|(?<![\w.])(\w+)\((\w+),([^;()]*)\);|(?<![\w.])(put|putAll)\(", body):
                fresh, helper, target, rest, put = m.groups()
                if fresh:
                    variables[fresh] = []
                elif helper and target in variables:
                    variables[target] += self.chain(f"{helper}(b,{rest})", {})
                elif put:
                    first, second = arguments(body[m.end():closing(body, m.end() - 1)])[:2]
                    start = re.match(r"(\w+)\.", second)
                    calls = [*variables.get(start.group(1), []), *self.chain(second, {})] if start else self.chain(second, {})
                    biomes = arguments(first[first.index("(") + 1:first.rindex(")")]) if first.startswith("List.of(") else [first]
                    for biome in biomes:
                        self.profiles[self.biome(biome)] = self.profile(calls)
            for key, value in re.findall(r"FALLBACKS\.put\(\"(\w+)\", (.*?)\);\n", body):
                other = re.match(r"PROFILES\.get\((.*)\)$", value)
                self.fallbacks[key] = self.profiles[self.biome(other.group(1))] if other else self.profile(self.chain(value, {}))
        return self


def run(ctx):
    from .javacode import JavaCode
    java = JavaCode(ctx.main.parents[2])
    reader = Reader(java).read()
    known = set(json.loads(ctx.source(f"assets/{MOD}/sounds.json").read_text(encoding="utf-8")))
    profiles, numbers = [], {}

    def number(profile):
        key = json.dumps(profile)
        if key not in numbers:
            numbers[key] = len(profiles)
            profiles.append(profile)
            for kind in ("beds", "spots"):
                for sound in profile[kind]:
                    if f"ambient.{kind[:-1]}.{sound[0]}" not in known:
                        ctx.warn(f"Klangwelt: ambient.{kind[:-1]}.{sound[0]} gibt es nicht")
        return numbers[key]

    java_biomes = ctx.data("worldgen/biome")
    biomes, dry = {}, set()
    for java_id, profile in reader.profiles.items():
        own = bedrock_biome(java_id)
        biomes.setdefault(own, number(profile))
        name = java_id.split(":")[1]
        if name in DRY if java_id.startswith("minecraft:") else not java_biomes.get(name, {}).get("has_precipitation", True):
            dry.add(own)
    for name, profile in ONLY_HERE.items():
        biomes[f"{MOD}:{name}"] = number(profile)
        if not java_biomes[name].get("has_precipitation", True):
            dry.add(f"{MOD}:{name}")
    fallbacks = {k: number(v) for k, v in reader.fallbacks.items()}
    # Welten ohne Tageslauf: so hell ist es dort immer (0 Nacht, 1 Tag), wie BiomeAmbience es rechnet
    light = {}
    for name, kind in ctx.data("dimension_type").items():
        level = kind.get("attributes", {}).get("minecraft:gameplay/sky_light_level")
        if level is not None:
            light[f"{MOD}:{name}"] = round(max(0.0, min(1.0, (level - 5) / 9)), 2)
    # Eigene Welten haben in Bedrock ein einziges Biom, das so heißt wie die Welt: Dort gilt die Hauptgegend, bis das Weltenthema eine nennt (ambience/land.js)
    from .worlds import WORLDS
    homes = {f"{MOD}:{name}": w["biome"] for name, w in WORLDS.items()}
    for home in homes.values():
        if f"{MOD}:{home}" not in biomes:
            ctx.warn(f"Klangwelt: {home} hat keine")
    line = lambda d: json.dumps(d, separators=(",", ":"))      # noqa: E731
    ctx.write("bp", "scripts/data/ambience.js", "// Erzeugt von tools/kaw/ambience.py: Klangwelten. beds: [Teppich, Lautstärke, Zeit, Anteil drinnen, Faktor bei Regen, Zuwachs in der Höhe];\n"
              "// spots: [Klang, je Minute, Zeit, nächste und weiteste Entfernung, tiefste und größte Höhe über den Augen, nur draußen, Lautstärke, Tonhöhe];\n"
              "// Zeit: 0 immer, 1 Tag, 2 Nacht, 3 Dämmerung und Nacht. BIOMES, FALLBACKS (nach Merkmalen): Nummer der Klangwelt; DRY: hier regnet es nie; LIGHT: Welten ohne Tageslauf;\n"
              "// HOMES: Biom einer eigenen Welt -> ihre Hauptgegend.\n"
              f"export const PROFILES = [\n{(','+chr(10)).join(line(p) for p in profiles)}\n];\nexport const BIOMES = {line(biomes)};\nexport const FALLBACKS = {line(fallbacks)};\n"
              f"export const DRY = {line(sorted(dry))};\nexport const LIGHT = {line(light)};\nexport const HOMES = {line(homes)};\n")
    ctx.report(f"{len(reader.profiles)} Klangwelten ({len(profiles)} verschiedene) für {len(biomes)} Biome")
