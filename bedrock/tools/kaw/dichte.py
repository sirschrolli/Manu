"""Wie oft Bauwerke stehen: so oft wie in der Java-Mod wirklich.

In Java fällt aus, was zu steil steht, im Wasser läge oder einem anderen zu nahe kommt. Das Raster in den Datendateien sagt darum wenig; gezählt hat es
`SpacingGameTests` (mit `-Dkingdomsatwar.spacing=500`) auf je 256 km² mehrerer Startwerte. Hier steht, was daraus wird:

1. Die Summe je Welt und Schicht (oben, tief im Fels) ist die von Java.
2. Jede Art steht so oft wie dort – aber wenigstens einmal je zehn Quadratkilometer ihrer Landschaften, sonst fände man sie nie. (In Java scheitern Labyrinth,
   Karawanserei oder Schlangentempel fast immer am Gelände; das war nie so gemeint.) Gemischte Sätze (wonders_*) teilen sich nach ihren Gewichten.
3. Dörfer stehen nicht seltener als in 1.0.4.

    python3 tools/kaw/dichte.py PROTOKOLL …      fasst Javas Zählungen zusammen (dichte.json)
"""
from __future__ import annotations

import json
import math
import re
import sys
from collections import Counter, defaultdict
from itertools import permutations
from pathlib import Path

STORE = Path(__file__).with_name("dichte.json")
#: Größe eines Felds in Quadratkilometern; so oft je Quadratkilometer ihrer Landschaften steht jede Art wenigstens
FIELD, LEAST = 0.256 ** 2, 0.1


def summary(files: list) -> dict:
    """{Welt: {"km2", "saetze": {Satz: Zahl}, "arten_km2", "arten": {Art: Zahl}, "biome": {Biom: Anteil}, "ruinen": Zahl}} aus den Protokollen der Java-Läufe."""
    out: dict = defaultdict(lambda: {"km2": 0.0, "saetze": Counter(), "arten_km2": 0.0, "arten": Counter(), "biome": Counter(), "ruinen": 0})
    for file in files:
        text = Path(file).read_text(encoding="utf-8", errors="replace")
        world, km2 = None, 0.0
        half = re.search(r"-Dkingdomsatwar\.spacing=(\d+)", text)
        wide = int(half[1]) if half else 500 if re.search(r"gross|arten", Path(file).name) else 250
        for line in text.splitlines():
            if "[Abstände]" not in line:
                continue
            line = line.split("[Abstände] ", 1)[1]
            if m := re.match(r"(\S+): ohne Regel", line):
                world, km2 = m[1].removeprefix("minecraft:").replace("Oberwelt", "overworld"), ((2 * wide + 1) * 0.016) ** 2
                out[world]["km2"] += km2
            elif m := re.match(r"(nachher|Arten|Biome):\s*\{(.*)\}", line):
                into = {"nachher": "saetze", "Arten": "arten", "Biome": "biome"}[m[1]]
                for part in filter(None, m[2].split(", ")):
                    name, n = part.rsplit("=", 1)
                    out[world][into][name.replace("mc:", "minecraft:")] += int(n)
                if into == "arten":
                    out[world]["arten_km2"] += km2
            elif m := re.match(r"Burgruinen: .*davon eben (\d+)", line):
                out[world]["ruinen"] += int(m[1])
    for entry in out.values():
        total = sum(entry["biome"].values())
        entry["biome"] = {k: round(n / total, 5) for k, n in entry["biome"].most_common()}
        for key in ("saetze", "arten"):
            entry[key] = dict(entry[key].most_common())
        for key in ("km2", "arten_km2"):
            entry[key] = round(entry[key], 1)
    return dict(out)


#: Sätze Minecrafts, an deren Stelle die Mod eigene Bauwerke setzt: So heißen sie im Protokoll
INSTEAD = {"minecraft:nether_complexes": {"hortfeste": 3, "ash_forge": 2}, "minecraft:ruined_portals": {"lost_gate": 1}, "minecraft:nether_fossils": {"giant_bones": 1},
           "minecraft:end_cities": {"starwatch": 1}}
#: Welten im Protokoll -> bei uns
WORLDS = {"overworld": "overworld", "the_nether": "nether", "the_end": "end", "shadow_world": "shadow", "fae_realm": "fae", "the_void": "void", "the_abyss": "abyss", "urmeer": "urmeer"}
#: Diese Sätze zählen nach Arten, nicht nach Gewichten: Dort kam es in Java nicht aufs Gelände an
COUNTED = ("minecraft:nether_complexes",)
#: Schwebt so hoch über allem, dass es zu keiner Landschaft am Boden gehört: Es darf in seiner Welt überall stehen
ALOFT = {"sky_hermitage": "shadow"}
#: So verteilen sich die Landschaften in unseren eigenen Welten (aus ihrem Gelände gerechnet, acht Startwerte, je 15 × 15 km): etwas anders als in Java, dessen
#: Rauschen feiner ist. Hier zählt, was bei uns liegt, sonst käme manche Art zu oft und manche zu selten.
OURS = {
    "shadow": {"glimmer_meadows": 0.327, "abyssal_sea": 0.244, "shadow_forest": 0.207, "soul_marsh": 0.069, "pale_wastes": 0.059, "crystal_chasms": 0.055,
               "shadow_peaks": 0.04},
    "fae": {"fae_meadows": 0.435, "glimmerwood": 0.205, "moonlit_lakes": 0.204, "fae_mushroom_grove": 0.124, "thornwild": 0.031},
    "void": {"void_crystal_forest": 0.245, "void_ruins": 0.222, "void_expanse": 0.192, "void_stardust_fields": 0.158, "void_shard_cliffs": 0.143,
             "void_world_remnants": 0.04},
    "abyss": {"abyss_seam": 0.349, "abyss_shadow_chasm": 0.165, "abyss_star_wreck": 0.163, "abyss_ember_falls": 0.162, "abyss_fractured_lands": 0.161},
    "urmeer": {"urmeer_deep": 0.402, "urmeer_kelp_forest": 0.145, "urmeer_reef": 0.134, "urmeer_pearl_grounds": 0.121, "urmeer_coral_garden": 0.099,
               "urmeer_trench": 0.041, "urmeer_glow_depths": 0.03, "urmeer_isles": 0.027},
}
#: Anteil des Tiefen Dunkels in der Tiefe, in der dort etwas steht (gemessen auf 1.26.71: zehn Stille Kathedralen auf 3.364 Feldern); Java zählte die Landschaften nur oben
DARK = {"minecraft:deep_dark": 0.056}
#: Liegt eine Landschaft in keiner gezählten Welt, sagt nur das Raster, wie oft dort etwas stünde – und so viel davon bleibt in Java im Mittel stehen
LEFT = 0.35
#: So viele der ausgelosten Dörfer finden wirklich Platz (die baut der Bauhof; gemessen auf zwei Startwerten: 51 von 72)
TOWNS = 0.7


class Density:
    """Wie oft jede Art je Feld ihrer Landschaften stehen soll."""

    def __init__(self, rules):
        from .siterules import _name
        self.rules, self.name = rules, _name
        self.java = json.loads(STORE.read_text(encoding="utf-8"))

    def shares(self, world: str, layer: str = "land") -> dict:
        """Anteil jeder Landschaft an ihrer Welt, mit Namen von Bedrock"""
        out: dict = Counter()
        for biome, share in (OURS.get(WORLDS[world]) or self.java[world]["biome"]).items():
            out[self.name(biome if ":" in biome else f"kaw:{biome}")] += share
        if world == "overworld" and layer == "deep":
            out.update({b: share - out[b] for b, share in DARK.items()})
        return out

    def members(self) -> dict:
        """{Satz im Protokoll: {Art: (Gewicht, [Landschaften])}}"""
        from . import siterules
        rules, out = self.rules, {}
        home = lambda kind: rules.biomes(rules.structures[kind]["biomes"])  # noqa: E731
        for name, entry in rules.sets.items():
            if name not in siterules.ALONE:
                out[name] = {k: (s["weight"], home(k)) for s in entry["structures"] if (k := s["structure"].split(":")[1]) in rules.sites}
        for name, kinds in INSTEAD.items():
            out[name] = {k: (w, home(k)) for k, w in kinds.items() if k in rules.sites}
        for kind in siterules.CLEARINGS:
            if kind in rules.sites:
                out[kind] = {kind: (1, [f"{siterules.MOD}:{b}" for b, j in rules.ctx.data("worldgen/biome").items() if f"{siterules.MOD}:fae/{kind}" in str(j.get("features"))])}
        for kind, (_, biomes) in siterules.RUINS.items():
            if kind in rules.sites:
                out[kind] = {kind: (1, rules.biomes(biomes))}
        return out

    def counted(self, world: str, name: str, kinds: dict) -> dict:
        """{Art: Zahl je km², über die ganze Welt gemittelt} – so, wie Java sie zählte"""
        java = self.java[world]
        if name in ("castle_ruin",):
            return {name: java["ruinen"] / java["arten_km2"]}
        each = java["saetze"].get(name, 0) / java["km2"]
        if len(kinds) == 1:
            return {next(iter(kinds)): each}
        own = {k: java["arten"].get(k, 0) for k in kinds}
        return {k: each * n / max(1, sum(own.values())) for k, n in own.items()}

    def wanted(self, ours: str, layer: str = "land") -> tuple[dict, float]:
        """({Landschaft: {Art: Zahl je km² dieser Landschaft}}, Summe je km² der ganzen Welt) – `layer`: „land“ oder „deep“."""
        from .siterules import DEEP, SHORE
        world = next(w for w, n in WORLDS.items() if n == ours)
        shares, out, total = self.shares(world, layer), defaultdict(dict), 0.0
        everywhere = list(shares)
        for name, kinds in self.members().items():
            here = {k: (w, everywhere + biomes if ALOFT.get(k) == ours else [b for b in biomes if self.belongs(k, b, ours)]) for k, (w, biomes) in kinds.items()
                    if (k in DEEP) == (layer == "deep") and (k in SHORE) == (layer == "shore")}
            here = {k: v for k, v in here.items() if v[1]}
            if not here:
                continue
            found = self.counted(world, name, kinds)
            each = sum(n for k, n in found.items() if k in here)
            total += each
            if len(here) == 1 or name in COUNTED:
                for k, (_, biomes) in here.items():
                    area = sum(shares.get(b, 0) for b in self.dry(k, biomes))
                    for b in self.dry(k, biomes):
                        # (nur ein kleiner Fleck gezählt, und nichts darauf: zu wenig, um etwas daraus zu schließen)
                        out[b][k] = found[k] / area if found[k] * self.java[world]["km2"] >= 8 or area * self.java[world]["km2"] > 20 else self.raw(name) * LEFT
                continue
            # gemischte Sätze: überall gleich dicht, verteilt nach den Gewichten derer, die in diese Landschaft gehören
            union = {b for k, (_, biomes) in here.items() for b in self.dry(k, biomes)}
            area = sum(shares.get(b, 0) for b in union)
            for b in union:
                fits = {k: w for k, (w, biomes) in here.items() if b in self.dry(k, biomes)}
                for k, w in fits.items():
                    out[b][k] = each / area * w / sum(fits.values()) / (TOWNS if k.startswith("village_") else 1) if area else 0.0
        return out, total

    def dry(self, kind: str, biomes: list) -> list:
        """Ohne die Landschaften, in denen es im Wasser stünde (puzzle.py: `lots`)"""
        from .puzzle import WET
        from .siterules import DEEP
        site = self.rules.sites[kind]
        if site["world"] == "overworld" and site["ground"] in ("land", "rock") and kind not in DEEP:
            return [b for b in biomes if not any(w in b for w in WET)]
        return biomes

    def belongs(self, kind: str, biome: str, ours: str) -> bool:
        """(Muschelfeld, Korallenpalast und Gebeine des Seedrachen liegen in den Meeren der Oberwelt und im Urmeer)"""
        return ours == ("urmeer" if ":urmeer_" in biome else self.rules.sites[kind]["world"])

    def raw(self, name: str) -> float:
        """Lose je km² nach dem Raster des Satzes"""
        place = self.rules.sets[name]["placement"] if name in self.rules.sets else {}
        return place.get("frequency", 1) / (place["spacing"] * 0.016) ** 2 if "spacing" in place else 0.0

    def balanced(self, ours: str, layer: str = "land", least=lambda kind, biome: LEAST, most: float = 0.92) -> dict:
        """{Landschaft: {Art: Wahrscheinlichkeit je Feld}}: Javas Zahlen, keine Art seltener als `least` (je km² ihrer Landschaften), und was darüber liegt, wird so weit
        gestaucht, bis die Summe der Welt stimmt. Mehr als ein Bauwerk passt nicht in ein Feld (`most`): Wo Java öfter etwas setzt, bleibt es bei diesem einen, und alles
        Übrige kommt dafür bis zu einem Zehntel öfter."""
        world = next(w for w, n in WORLDS.items() if n == ours)
        each, total = self.wanted(ours, layer)
        shares = self.shares(world, layer)

        def at(scale: float) -> dict:
            out = {}
            for b, kinds in each.items():
                row = {k: max(least(k, b), d * scale) * FIELD for k, d in kinds.items()}
                full = sum(row.values())
                out[b] = {k: p * min(1, most / full) for k, p in row.items()}
            return out
        aim, a, b = total * FIELD, 0.0, 1.1
        for _ in range(60):
            m = (a + b) / 2
            if sum(shares.get(biome, 0) * sum(row.values()) for biome, row in at(m).items()) < aim:
                a = m
            else:
                b = m
        self.scale = (a + b) / 2
        return at(self.scale)

    # ---------------------------------------------------------------- Wo das Script baut: Nether, Ende, eigene Welten
    def chances(self, ours: str) -> dict:
        """{Landschaft: [Wahrscheinlichkeit, [Art, Gewicht, …]]} für `dice.order`: Der Bauhof versucht je Feld höchstens TRIES Arten, und nicht jede findet Platz (FITS).
        In den eigenen Welten (worlds/sites.js) steht dahinter eine 1, wo ein einziger Versuch genügt: Findet der keinen Platz, bleibt das Feld leer. Die Zweite träfe dort meist
        auf dasselbe Hindernis – ist hier keine Kante, passt weder die Himmelstreppe noch das Leuchtfeuer –, und wie oft das vorkommt, lässt sich nicht vorausrechnen."""
        rows = {b: row for b, row in self.balanced(ours).items() if row}
        return {b: (ours in OURS and once(row)) or solve(row) for b, row in rows.items()}

    def apart(self, ours: str) -> dict:
        """{Art: Blöcke} – so weit hält sie sich von ihresgleichen fern: gut ein Drittel des mittleren Abstands, wie auf Javas Rastern, höchstens 800"""
        shares, sums = self.shares(next(w for w, n in WORLDS.items() if n == ours)), Counter()
        for b, row in self.balanced(ours).items():
            for k, p in row.items():
                sums[k] += p / FIELD * shares.get(b, 0)
        return {k: min(800, round(400 / math.sqrt(d) / 16) * 16) for k, d in sums.items() if d > 0}

    # ---------------------------------------------------------------- Wo der Weltgenerator setzt: die Lose der Oberwelt
    def weights(self, layer: str, lots: list, nothing: int, least) -> list:
        """Gewicht je Los ([(Art, [Landschaften])]). Der Generator zieht so lange, bis etwas in die Landschaft passt oder „nichts“ kommt: Mit w / (Summe aller, die hierher passen, +
        nichts) entsteht dieses eine. Gesucht sind Gewichte, bei denen jede Art im Mittel über ihre Landschaften so oft kommt, wie sie soll."""
        aims, shares = self.balanced("overworld", layer, least), self.shares("overworld", layer)
        lots = [(k, [b for b in here if k in aims.get(b, {})]) for k, here in lots]      # (ohne die Meere des Urmeers)
        area, out = lambda b: shares.get(b, 0) + 1e-4, [1.0] * len(lots)  # noqa: E731
        want = [sum(area(b) * aims[b][k] for b in here) for k, here in lots]
        for _ in range(400):
            full = Counter()
            for w, (_, here) in zip(out, lots):
                for b in here:
                    full[b] += w
            out = [w * aim / sum(area(b) * w / (full[b] + nothing) for b in here) for w, aim, (_, here) in zip(out, want, lots)]
        return out


#: So viele Arten versucht der Bauhof je Feld, und so oft findet eine Platz (gemessen: tests/lang/dichte_bauhof.js und dichte_welten.js; was fehlt: fast immer)
TRIES, STANDARD = 3, 0.99
FITS = {"wart_brewery": 0.45, "giant_bones": 0.98, "lost_gate": 0.76, "strider_ranch": 0.73, "flame_sanctuary": 0.7, "gold_mine": 0.52, "ash_forge": 0.7, "broken_bridge": 0.44,
        "ember_dungeon": 0.46, "hortfeste": 0.45, "soul_chapel": 0.21, "airship_wreck": 0.35, "dragon_grave": 0.2, "chorus_garden": 0.33, "starwatch": 0.83, "void_angler": 0.76,
        "phase_sanctuary": 0.92, "end_quarry": 0.24, "purpur_watchtower": 0.44, "lake_pavilion": 0.6, "moonstone_quarry": 0.96, "mondhain": 0.97, "mystik_stage": 0.97,
        "void_beacon": 0.66, "sky_stairs": 0.67, "star_fountain": 0.55, "world_archive": 0.55, "stranded_camp": 0.52, "tide_pillars": 0.88, "clam_field": 0.96}


def built(weights: dict, chance: float) -> dict:
    """{Art: so oft steht sie danach je Feld} – jede mögliche Reihenfolge der ersten TRIES"""
    out, total = dict.fromkeys(weights, 0.0), sum(weights.values())
    for order in permutations(weights, min(TRIES, len(weights))):
        p, left = chance, total
        for k in order:
            p *= weights[k] / left
            left = max(1e-9, left - weights[k])
        for k in order:
            fit = FITS.get(k, STANDARD)
            out[k] += p * fit
            p *= 1 - fit
    return out


def lots(weights: dict) -> list:
    return [x for k, w in sorted(weights.items(), key=lambda e: -e[1]) for x in (k, max(1, round(w * 1000)))]


def once(aims: dict) -> list | None:
    """[Wahrscheinlichkeit, [Art, Gewicht, …], 1]: mit einem einzigen Versuch je Feld. Nichts, wenn dafür nicht genug Felder da sind."""
    need = {k: a / FITS.get(k, STANDARD) for k, a in aims.items()}
    total = sum(need.values())
    return [round(total, 3), lots({k: n / total for k, n in need.items()}), 1] if total <= 1 else None


def solve(aims: dict) -> list:
    """[Wahrscheinlichkeit, [Art, Gewicht, …]], damit jede Art so oft entsteht wie in `aims`"""
    weights, chance = {k: a / FITS.get(k, STANDARD) for k, a in aims.items()}, 0.5
    for _ in range(120):
        now = built(weights, chance)
        chance = min(1.0, chance * sum(aims.values()) / sum(now.values()))
        weights = {k: w * (aims[k] / now[k]) ** 0.7 for k, w in weights.items()}
        total = sum(weights.values())
        # (nie unter ein Tausendstel, so wird gerundet: Eine Art, die schon als zweite zu oft kommt, triebe sonst alles andere hoch)
        weights = {k: max(w / total, 0.001) for k, w in weights.items()}
    return [round(chance, 3), lots(weights)]


if __name__ == "__main__":
    found = summary(sys.argv[1:])
    STORE.write_text(json.dumps(found, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    for world, entry in found.items():
        print(world, entry["km2"], "km2,", sum(entry["saetze"].values()), "Bauwerke")
