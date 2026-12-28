"""Was in den eigenen Welten wächst und steht: Bäume, Pilze, Felsen, Nadeln, Ruinen, Kristalle, Blumen, Tang und Korallen – je Gegend so viel wie in den
Biomen der Java-Mod.

In den eigenen Welten laufen keine Feature-Regeln (dort gibt es nur den leeren Erzeuger). Das Land setzt ein Script Scholle für Scholle, und
`bp/scripts/worlds/flora.js` bepflanzt sie danach. Hier entsteht, was es dazu braucht:

    structures/kaw/feature/<form>_<n>[_<k>].mcstructure   die Formen aus dem Export, große in waagerechte Scheiben von etwa 1 ms zerlegt
    scripts/data/flora.js                                 SHAPES (Maße der Formen), SOILS (worauf eine Pflanze hält), FLORA (Gegend -> was, wie oft)

Die Häufigkeiten kommen aus worldgen/placed_feature. Erze und die großen Bauwerke (Mondhain, Bühne, Steinbruch) setzt das Land selbst."""
from __future__ import annotations

import json
import math
import random
import re

import numpy as np

from .blockstates import LAND, TINTED, bedrock_state
from .common import MOD
from .landscape import _chorus_plant, _loose
from .mcstructure import Structure
from .structures import GROWTH, Mason, Source
from .vanillastates import translate
from .worlds import WORLDS

K = MOD + ":"
#: So viele Blöcke setzt eine Scheibe höchstens (gemessen: gut 3 µs je Block, zwischen zwei Schritten soll höchstens 1 ms liegen)
SLICE = 330
#: … und so viele im Wasser: Dort kostet jeder Block mehr, weil er das Wasser ringsum anstößt
WET_SLICE = 110
#: Muster im Export -> (Form, wie viele Spielarten). Mit Drehen und Spiegeln wird aus jeder achtmal etwas anderes.
SHAPES = {
    "fae/glimmer_trees": ("glimmer_tree", 6), "fae/glimmer_giants": ("glimmer_giant", 6), "fae/meadow_trees": ("rose_glimmer_tree", 5),
    "fae/weeping_glimmers": ("weeping_azure_glimmer", 5), "fae/weeping_glimmers_rare": ("weeping_glimmer", 5), "fae/giant_mushrooms": ("giant_mushroom", 6),
    "fae/giant_mushrooms_rare": ("giant_mushroom", 6), "fae/giant_mushroom_clusters": ("mushroom_cluster", 6), "fae/thorn_trees": ("thorn_tree", 6),
    "fae/ruins": ("fae_ruin", 8), "fae/boulders": ("fae_boulder", 5), "fae/mossy_boulders": ("mossy_fae_boulder", 5), "fae/shore_boulders": ("fae_shore_boulder", 4),
    "shadow/trees_forest": ("shadow_tree", 6), "shadow/trees_sparse": ("shadow_tree", 6), "abyss/shadow_trees": ("shadow_tree", 6), "shadow/tree_giant": ("shadow_giant", 6),
    "shadow/trees_marsh": ("marsh_tree", 6), "shadow/trees_isle": ("isle_tree", 6), "shadow/trees_bleached": ("bleached_tree", 6), "shadow/bone_arch": ("bone_arch", 5),
    "shadow/rock_spires_peaks": ("shadow_peak_spire", 5), "shadow/rock_spires_small": ("shadow_small_spire", 4), "shadow/rock_spires_wastes": ("shadow_waste_spire", 5),
    "void/crystal_trees": ("crystal_tree", 6), "void/crystal_trees_sparse": ("small_crystal_tree", 5), "void/crystal_tree_giant": ("crystal_giant", 5),
    "void/shard_spires": ("shard_spire", 5), "void/shard_spires_great": ("great_shard_spire", 5), "void/shard_spires_hanging": ("hanging_shard_spire", 5),
    "void/hanging_growth": ("void_hanging_growth", 7), "void/ruin": ("void_ruin", 9), "void/ruin_rare": ("void_ruin", 9), "void/stardust_crater": ("stardust_crater", 5),
    "void/floating_debris": ("void_debris", 6), "void/world_remnants": ("world_remnant", 11),
    **{f"abyss/shards_{kind}": (f"shard_{kind}", 5) for kind in ("ember", "lands", "seam", "shadow", "star")}, "abyss/shards_great": ("great_shard", 5),
    "abyss/chorus": ("chorus", 6), "abyss/crimson_fungi": ("crimson_giant", 4), "abyss/oaks": ("young_oak", 5),
    "urmeer/aquamarine_rocks": ("aquamarine_rock", 5), "overworld/coral_coast/nacre_rocks": ("coral_coast_nacre_rocks", 4), "overworld/coral_coast/palms": ("palm", 6),
    "overworld/storm_coast/boulders": ("storm_coast_boulders", 4), "overworld/storm_coast/sea_stacks": ("storm_coast_sea_stacks", 4),
    "overworld/storm_coast/windswept_trees": ("windswept_tree", 6), "overworld/standard/ocean/sea_stacks": ("ocean_sea_stacks", 4),
    "overworld/standard/ocean/warm_sea_stacks": ("ocean_warm_sea_stacks", 4), "overworld/standard/ocean/vent_fields": ("ocean_vent_fields", 4),
    "overworld/urmeer/kelpwood_tree": ("sea_kelpwood", 10), "overworld/urmeer/abysswood_tree": ("sea_abysswood", 9), "overworld/urmeer/coralwood_tree": ("coralwood_tree", 6),
    "overworld/urmeer/pearlwood_tree": ("pearlwood_tree", 6),
}
#: Formen, die sich ihre Spielarten aus mehreren Mustern holen
MORE = {"giant_mushroom": ("fae/giant_mushrooms", "fae/giant_mushrooms_rare"), "void_ruin": ("void/ruin",)}
#: Stein darf am Hang bis zum tiefsten Punkt seines Fußes einsinken, Bäume nicht
SINKS = re.compile(r"spire|boulder|rock|arch|remnant")
#: Schräge Splitter liegen fast auf: Für den Platz zählt nur, wo sie im Boden stecken
FOOT = {"shard_spire": 1, "great_shard_spire": 3, "hanging_shard_spire": 1, "coral": 1, "palm": 1, "marsh_tree": 3}
#: So viel Platz lassen ihnen die Nachbarn (ohne Angabe: so weit der Fuß reicht): Eine Gruppe aus zwei, drei Pilzen ist mehr Lücke als Fuß, und die Bäume der Schattenwelt stehen in
#: Java dicht an dicht, eine Wurzel neben der anderen
ROOM = {"mushroom_cluster": 3, "shadow_tree": 1, "marsh_tree": 1, "isle_tree": 1}
#: Muss ganz unter Wasser passen
DROWNED = re.compile(r"^(coralwood|pearlwood)_tree$|^sea_(kelp|abyss)wood$|^coral$|vent_fields")
#: Schwebt frei: Luft im Muster ist Luft, und Sand braucht auch am unteren Rand festen Stein
LOOSE = ("shard_", "great_shard", "void_debris")
#: Welche Spielarten des Exports es sein sollen (die Bruchlande sind Wiesen und Wälder „dazwischen Eis- und Wüstenstücke“, darunter auch kopfüber hängende)
#: Beim Riesenpilz würfelt Java aus dreien gleich oft: Violettglocke, Rosenschirmling, Himmelskuppe. (Nach dem ersten Muster geordnet blieben fünf blaue, ein rosafarbener und kein
#: violetter – der höchste und auffälligste – übrig.) Mustername statt Nummer: aus einem anderen Muster
PICKS = {"shard_lands": (7, 5, 9, 4, 8), "great_shard": (7, 3, 1, 4, 0),
         "giant_mushroom": (3, "fae/giant_mushrooms_rare_2", 0, "fae/giant_mushrooms_rare_3", "fae/giant_mushrooms_rare_5", 1)}
_TREE = {"tags": ["dirt", "grass"], "names": [K + n for n in ("ender_moss", "shadow_sand", "fae_moss", "glimmer_moss")] + ["minecraft:sand"]}
_GREEN = {"names": ["minecraft:grass_block", "minecraft:dirt"]}
#: Form -> worauf sie nur steht
FOOTING = {
    **dict.fromkeys(("glimmer_tree", "glimmer_giant", "rose_glimmer_tree", "weeping_azure_glimmer", "weeping_glimmer", "giant_mushroom", "mushroom_cluster", "thorn_tree", "shadow_tree",
                     "shadow_giant", "marsh_tree", "isle_tree", "bleached_tree", "palm", "windswept_tree"), _TREE),
    "young_oak": _GREEN, "chorus": {"names": ["minecraft:end_stone"]}, "crimson_giant": {"names": ["minecraft:crimson_nylium"]},
    "stardust_crater": {"names": [K + "stardust"]}, "fae_ruin": {"tags": ["dirt", "grass"], "names": [K + "fae_moss"]},
    **dict.fromkeys(("crystal_tree", "small_crystal_tree", "crystal_giant"), {"names": [K + n for n in ("void_moss", "void_stone", "stardust")]}),
}
#: Worauf Pflanzen von Minecraft hier stehen
SOIL = {**dict.fromkeys(("short_grass", "poppy", "tall_grass", "fern", "dandelion", "melon", "cornflower", "oxeye_daisy", "azure_bluet"), _GREEN), "dead_bush": {"tags": ["sand"]},
        "crimson_roots": {"names": ["minecraft:crimson_nylium", "minecraft:grass_block"]}, "crimson_fungus": {"names": ["minecraft:crimson_nylium"]}}
#: Die Böden des Abgrunds, für das, was dort über Java hinaus steht (`Flora.extra`)
_NETHER, _END, _SHADE = {"names": ["minecraft:netherrack", "minecraft:blackstone"]}, {"names": ["minecraft:end_stone"]}, {"names": [K + "shadow_grass"]}
#: Das macht das Land selbst (bp/scripts/worlds); die Korallen stehen unten bei `extra`
ELSEWHERE = re.compile(r"/ore_|fae/(mondhain|mystik_stage|moonstone_quarry)$|/coral_gardens$")
#: Reihenfolge auf einer Scholle: erst, was den Boden ändert, dann Großes (von klein nach groß, damit der Riese ganz bleibt), dann Kleines
FIRST = {"fae_ruin": 0, "void_ruin": 0, "stardust_crater": 0, "bone_arch": 1, "ocean_vent_fields": 1}
ORDER = {"ring": 2, "bridge": 3, "thicket": 80, "crystals": 81, "vein": 82, "kelp": 83, "bed": 84, "reeds": 85, "patch": 86, "vines": 90}


class Flora:
    def __init__(self, ctx, land):
        self.ctx, self.land = ctx, land
        self.placed, self.java = ctx.data("worldgen/placed_feature"), ctx.data("worldgen/feature")
        self.source = Source(GROWTH)
        self.shapes, self.soils, self.files = {}, [], 0
        #: Form mit Gras oder Laub in der Farbe der Gegend -> [Ende des Dateinamens, Vorlage]
        self.tinted = {}

    # ------------------------------------------------------------------------------------------------ Formen
    def shape(self, name: str, count: int, paths: tuple) -> dict:
        """Die Vorlagen einer Form (soweit nicht schon da) und ihre Maße."""
        if name in self.shapes:
            return self.shapes[name]
        ready = self.land.built.get(name)
        forms = ready or MAKERS.get(name, self.samples)(self, name, count, paths)
        entries, roofs, foot, reach, deep, size = [], [], 0, 0, 0, 0
        for n, (corner, cells, mason) in enumerate(forms[:count]):
            solid, structure = self.solid(cells, mason), mason.structure(tuple(corner), cells) if hasattr(mason, "structure") else None
            structure = structure or Mason(self.ctx, mason).structure(tuple(corner), cells)
            blocks = int((cells >= 0).sum())
            cuts = self.cuts(cells, WET_SLICE if DROWNED.search(name) else SLICE)
            for k, y in enumerate(cuts):
                top = cuts[k + 1] if k + 1 < len(cuts) else cells.shape[1]
                part, suffix = structure.cut(0, y, 0, cells.shape[0], top, cells.shape[2]), f"_{n}{f'_{k}' if len(cuts) > 1 else ''}"
                if len(cuts) > 1 or not ready:
                    part.write(self.ctx.bp / f"structures/kaw/feature/{name}{suffix}.mcstructure")
                    self.files += 1
                if any(LAND in dict(states) for _, states in part.palette):
                    self.tinted.setdefault(name, []).append((suffix, part))
            # der Fuß: feste Blöcke auf Bodenhöhe; wie weit sie vom Stamm wegstehen
            at = np.argwhere(solid) + corner
            base = at[(at[:, 1] >= 0) & (at[:, 1] <= 1)] if len(at) else at
            foot = max(foot, int(np.abs(base[:, [0, 2]]).max()) if len(base) else 0)
            deep = max(deep, -int(corner[1]))
            reach = max(reach, *(int(max(-corner[a], cells.shape[a] + corner[a] - 1)) for a in (0, 2)))
            size = max(size, blocks)
            roofs.append(self.roof(cells, mason, int(corner[1])))
            entries.append([int(corner[0]), int(corner[2]), int(cells.shape[0]), int(cells.shape[2]), int(cells.shape[1] + corner[1]), *(int(corner[1]) + y for y in cuts)])
        self.shapes[name] = {"foot": FOOT.get(name, min(foot, 8)), "reach": reach, "deep": deep, "shade": round(sum(roofs) / max(1, len(roofs)), 1), "forms": entries, "size": size, **({"room": ROOM[name]} if name in ROOM else {})}
        return self.shapes[name]

    @staticmethod
    def roof(cells, mason, low: int) -> float:
        """Wie weit ihr Dach reicht: der Halbmesser eines Kreises, so groß wie alle Säulen, in denen höher als einen Block über dem Boden etwas Festes oder Laub steht."""
        java = getattr(mason, "java", None) or mason.data["palette"]
        # (nur der Name zählt: „waterlogged=false“ steht auch am Laub – da warf keine Krone einen Schatten –, und „rose_glimmer_leaves“ ist keine Rose)
        thin = [i for i, state in enumerate(java) if re.search(r"air$|vine|sprout|fern|grass$|flower|water|rose$|bush|briar", state.split("[")[0])]
        high = cells[:, max(0, 1 - low):, :]
        return math.sqrt(int(((high >= 0) & ~np.isin(high, thin)).any(axis=1).sum()) / math.pi)

    @staticmethod
    def cuts(cells, most: int) -> list:
        """Wo eine Vorlage in Scheiben zerfällt (Schichten, gezählt von ihrer Unterkante)."""
        out, sum_ = [0], 0
        for y, n in enumerate((cells >= 0).sum(axis=(0, 2))):
            if sum_ and sum_ + n > most:
                out.append(y)
                sum_ = 0
            sum_ += int(n)
        return out

    @staticmethod
    def solid(cells, mason) -> np.ndarray:
        java = getattr(mason, "java", None) or mason.data["palette"]
        soft = [i for i, state in enumerate(java) if re.search(r"leaves|foliage|vine|sprout|fern|grass|flower|cluster|air|mushroom(\[|$)|rose|bell|hedge|briar|water|roots|bush", state)]
        return (cells >= 0) & ~np.isin(cells, soft)

    def samples(self, _self, name, count, paths) -> list:
        """Die schönsten Spielarten aus dem Export: zuerst, was in einem Stück gewachsen ist."""
        found = []
        for path in MORE.get(name, paths):
            for n in range(15):
                sample_id = f"feature/{path}_{n}"
                if sample_id not in self.source:
                    break
                sample = self.source.sample(sample_id)
                corner, cells = sample.merged()
                anchor = sample.info["anchors"].get("origin", [0, 0, 0])
                java = sample.data["palette"]
                if name.startswith(LOOSE):
                    cells = _aloft(java, cells)
                found.append((tuple(int(c - a) for c, a in zip(corner, anchor)), cells, sample))
        if name not in ("void_debris", "world_remnant") and not name.startswith(LOOSE):
            found.sort(key=lambda f: _loose(f[2], f[0], f[1]) if f[0][1] < 1 else 0)
        if name.startswith(("shard_", "great_shard")):      # die mittleren: weder Krümel noch Berge, die eine Scholle lahmlegen
            found.sort(key=lambda f: abs(int((f[1] >= 0).sum()) - (2100 if name.startswith("great") else 640)))
        if name in PICKS:                                    # wo sonst nur Wüste herauskäme: von jeder Landschaft etwas
            order = [f"feature/{n}" if isinstance(n, str) else f"feature/{MORE.get(name, paths)[0]}_{n}" for n in PICKS[name]]
            found.sort(key=lambda f: order.index(f[2].name) if f[2].name in order else len(order))
        return found

    # ------------------------------------------------------------------------------------------------ Böden und Blöcke
    def soil(self, rule: dict | None) -> int | None:
        if rule is None:
            return None
        rule = {k: v for k, v in rule.items() if v}
        if rule not in self.soils:
            self.soils.append(rule)
        return self.soils.index(rule)

    def plant_soil(self, full: str) -> int | None:
        """Worauf eine Pflanze hält: bei unseren sagt es ihr eigener Block (minecraft:placement_filter)."""
        name = full.split(":")[1]
        if not full.startswith(K):
            return self.soil(SOIL.get(name))
        block = json.loads((self.ctx.bp / f"blocks/{name}.json").read_text(encoding="utf-8"))["minecraft:block"]["components"]
        rule = {"tags": [], "names": []}
        for condition in block.get("minecraft:placement_filter", {}).get("conditions", []):
            for entry in condition.get("block_filter", []):
                if isinstance(entry, dict):
                    rule["tags"] += re.findall(r"'([\w:]+)'", entry.get("tags", ""))
                else:
                    rule["names"].append(entry)
        return self.soil(rule) if any(rule.values()) else None

    def block(self, state, **more) -> str:
        """Ein Java-Block -> „Kennung|zustand=wert“ (so liest es piece.js)."""
        if isinstance(state, str):
            state = {"id": state}
        props = {**state.get("properties", state.get("Properties", {})), **more}
        full = state.get("id") or state["Name"]
        if full.startswith(K):
            name, states = bedrock_state(self.ctx, full, {k: str(v).lower() if isinstance(v, bool) else str(v) for k, v in props.items()})
        else:
            found = translate(self.ctx, full + ("[" + ",".join(f"{k}={v}" for k, v in props.items()) + "]" if props else ""))
            name, states = found.name, found.states
        return "|".join([name, *(f"{k}={str(v).lower() if isinstance(v, bool) else v}" for k, v in states.items())])

    def plant(self, state) -> list:
        """[unten] oder [unten, oben] bei hohen Pflanzen."""
        full = state if isinstance(state, str) else state.get("id") or state["Name"]
        if full.split(":")[1] in ("moon_fern", "starlace", "reeds", "soul_reeds", "tall_grass", "tall_seagrass"):
            return [self.block(state, half="lower"), self.block(state, half="upper")]
        return [self.block(state)]

    # ------------------------------------------------------------------------------------------------ Aus den Platzierungen der Java-Mod
    @staticmethod
    def often(placement: list) -> dict:
        """Wie oft je Chunk, in welchem Raster, wie tief im Wasser."""
        out = {"n": 1}
        for p in placement:
            kind = p["type"].split(":")[-1]
            if kind == "in_square":
                break
            if kind == "rarity_filter":
                out["n"] = round(1 / p["chance"], 3)
            elif kind == "count":
                out["n"] = p["count"]
            elif kind == "noise_based_count":
                out["n"] = 3
            elif kind == "spaced":
                out["every"] = [p["spacing"], p["separation"], p["salt"]]
        for p in placement:
            if p["type"].endswith("surface_water_depth_filter"):
                out["wet"] = p["max_water_depth"]
            elif p["type"].endswith("heightmap") and "FLOOR" in p["heightmap"]:
                out.setdefault("wet", 999)
            elif p["type"].endswith("any_surface") and p.get("ceiling"):
                out["side"] = "under"
            elif p["type"].endswith("height_range"):
                height = p["height"]
                out["high"] = [height["min_inclusive"]["absolute"], height["max_inclusive"]["absolute"]]
        return out

    def entry(self, path: str) -> dict | None:
        placement, source = self.placed[path]["placement"], self.placed[path]["feature"]
        source = source.split(":")[1] if isinstance(source, str) else path
        java, often = self.java.get(source, {}), self.often(placement)
        kind = java.get("type", ":").split(":")[1]
        if path in SHAPES:
            name, count = SHAPES[path]
            shape = self.shape(name, count, (path,))
            entry = {"k": "shape", "of": name, **often, "soil": self.soil(FOOTING.get(name)), "o": FIRST.get(name, 10 + min(60, shape["size"] // 20))}
            if name == "crimson_giant":      # (Karmesinboden gibt es hier nur in Flecken)
                entry["n"] = 3
            if SINKS.search(name):
                entry["sink"] = 1
            if DROWNED.search(name):
                entry["fit"] = 1
            if kind == "abyss_world_shard":
                entry["side"] = "free"
            elif "high" in entry:
                del entry["high"]
            if name in ("ocean_sea_stacks", "ocean_warm_sea_stacks"):      # ihr Muster reicht zwanzig Blöcke unter den Wasserspiegel
                entry["side"] = "sea"
            return entry
        if kind == "simple_block":
            return self.patch(java, placement, often)
        if kind == "fae_thorn_tree":
            return {"k": "thicket", "n": often["n"], "of": [self.block(K + "thorn_hedge"), self.block(K + "thornbriar")], "soil": self.soil(_TREE)}
        if kind == "fae_fairy_ring":
            return {"k": "ring", "n": often["n"], "of": [self.block(K + n) for n in ("fae_moss", "lantern_mushroom", "moonbell", "mossy_faestone_bricks", "chiseled_moonstone")],
                    "soil": self.soil({"names": [K + "fae_grass"]})}
        if kind == "hanging_vines":
            under = path.endswith("_caves")      # (Höhlen gibt es hier keine: Die Ranken hängen unter den schwebenden Inseln)
            return {"k": "vines", "n": 1 if under else often["n"], "m": java["tries"], "long": java["max_length"], "of": [self.block(K + "glimmer_vines_plant"), self.block(K + "glimmer_vines", age=25)],
                    **({"side": "under"} if under else {})}
        if kind == "crystal_growth":
            low, high = often["high"]
            return {"k": "crystals", "share": round(often["n"] * java["tries"] / (256 * (high - low + 1)), 4), "to": 40 if low < -40 else 110,
                    "of": [self.block(K + "night_crystal"), self.block(K + "night_crystal_cluster")], "on": [K + "shadow_stone", K + "deep_shadow_stone"]}
        if kind == "rock_bridge":
            return {"k": "bridge", "n": often["n"], "of": [self.block(K + n) for n in ("shadow_grass", "shadow_stone", "deep_shadow_stone", "glimmer_vines_plant")] + [self.block(K + "glimmer_vines", age=25)]}
        if kind == "reed_bed":
            return {"k": "reeds", "n": often["n"], "m": java["tries"], "of": self.plant(java["block"]), "soil": self.plant_soil(java["block"])}
        if kind == "abyss_gravity_crystal":
            return {"k": "patch", "n": often["n"], "m": 1, "r": 0, "of": [[1, self.block(K + ("lift_crystal" if java["lift"] else "float_crystal"), facing="up")]]}
        if kind == "abyss_seam_vein":
            return {"k": "vein", "n": often["n"], "of": [self.block(K + "world_seam"), self.block(K + "chronit_ore")]}
        if kind == "kelp_forest":
            return {"k": "kelp", "n": often["n"], "m": 48, "r": 9, "giant": java["giant_share"]}
        if kind in BEDS:
            blocks, tries, reach, depth = BEDS[kind]
            return {"k": "bed", "n": often["n"], "m": tries, "r": reach, "deep": depth, "of": [[w, *self.plant(b)] for b, w in blocks] if blocks else
                    [[8, self.block(K + "purple_sea_anemone")], [8, self.block(K + "red_sea_anemone")], [8, self.block(K + "green_sea_anemone")], [8, self.block(K + "orange_sea_anemone")],
                     [3, self.block("minecraft:seagrass")], [1, self.block("minecraft:sea_pickle", pickles=3, waterlogged=True)]], **({"one": 4} if not blocks else {})}
        self.ctx.warn(f"Bewuchs: {path} ({kind or source}) fehlt noch")
        return None

    def patch(self, java: dict, placement: list, often: dict) -> dict:
        """Ein Grüppchen einzelner Pflanzen. Java würfelt auch die Höhe; auf ebenem Grund trifft nur ein Teil der Versuche den Boden – die übrigen spart sich das Script."""
        kinds = [p["type"].split(":")[-1] for p in placement]
        offset, tries = placement[kinds.index("offset")], [p["count"] for p in placement if p["type"].endswith(":count")][-1]
        provider = java["to_place"]
        weighted = [(e["data"], e["weight"]) for e in provider["entries"]] if provider.get("type", "").endswith("weighted") else [(provider.get("state", provider), 1)]
        full = lambda s: s if isinstance(s, str) else s.get("id") or s["Name"]  # noqa: E731
        up = offset["y"]["max"]
        out = {"k": "patch", "n": often["n"], "m": max(1, round(tries / (up + 1))), "r": offset["x"]["max"], "of": [[w, *self.plant(s)] for s, w in weighted]}
        # (Java misst von oben, und die Bäume stehen schon: Unter ihrem Laub beginnt kein Grüppchen)
        if any(p.get("heightmap") == "MOTION_BLOCKING" for p in placement):
            out["sky"] = 1
        if full(weighted[0][0]) == K + "moon_lily":
            return {**out, "where": "lily"}
        return {**out, "soil": self.plant_soil(full(weighted[0][0]))}

    # ------------------------------------------------------------------------------------------------ Alles zusammen
    def run(self) -> None:
        flora = {}
        for world in WORLDS.values():
            for land in world["lands"]:
                steps = self.ctx.data("worldgen/biome")[land]["features"]
                paths = [f.split(":")[1] for step in steps for f in ([step] if isinstance(step, str) else step) if f.startswith(MOD + ":")]
                entries = [self.entry(path) for path in paths if not ELSEWHERE.search(path)] + self.extra(land)
                # leere Angaben weglassen, gleiche Arten (Tangwald und kalter Tangwald …) bleiben nebeneinander
                kept = [{k: v for k, v in e.items() if v is not None} for e in entries if e]
                for e in kept:
                    e["o"] = e.get("o", ORDER.get(e["k"], 50))
                flora[land] = self.color(land, sorted(kept, key=lambda e: e["o"]))
        shapes = {name: {k: v for k, v in s.items() if k != "size"} for name, s in sorted(self.shapes.items())}
        line = lambda v: json.dumps(v, separators=(",", ":"), ensure_ascii=False)  # noqa: E731
        body = ",\n".join(f"  {land}: [\n" + ",\n".join(f"    {line(e)}" for e in entries) + "]" for land, entries in flora.items())
        self.ctx.write("bp", "scripts/data/flora.js", "// Erzeugt von tools/kaw/flora.py: was in den eigenen Welten wächst (gelesen von scripts/worlds/flora.js).\n"
                       "// SHAPES: Form -> Radius des Fußes, Reichweite, Tiefe unter dem Fuß, je Spielart [Ecke x, Ecke z, Breite, Länge, Höhe, Unterkante jeder Scheibe …]\n"
                       "export const SHAPES = {\n" + ",\n".join(f"  {n}: {line(s)}" for n, s in shapes.items()) + "\n};\n"
                       f"// SOILS: worauf etwas hält\nexport const SOILS = {line(self.soils)};\n"
                       "// FLORA: Gegend -> was (k, of), wie oft je Chunk (n), Versuche (m), Umkreis (r), Boden (soil), Wassertiefe (wet) …\n"
                       f"export const FLORA = {{\n{body}\n}};\n")
        self.ctx.report(f"{len(shapes)} Formen und {sum(len(e) for e in flora.values())} Einträge für {len(flora)} Gegenden eigener Welten ({self.files} Vorlagen dazu)")

    def color(self, land: str, entries: list) -> list:
        """Gras und Laub tragen die Nummer ihrer Gegend (blockstates.TINTED): Einzelnes als Zustand, Bäume als eigene Vorlage („shadow_tree_land2_0“)."""
        world = next(name for name, w in WORLDS.items() if land in w["lands"])
        names, number = [name for name, (home, _) in TINTED.items() if home == world], WORLDS[world]["lands"].index(land) + 1
        if not names:
            return entries
        entries = json.loads(re.sub(rf'({K}(?:{"|".join(names)})\|(?:[^"|]*\|)*{LAND}=)0', rf"\g<1>{number}", json.dumps(entries, ensure_ascii=False)))
        for e in entries:
            if e["k"] != "shape" or e["of"] not in self.tinted:
                continue
            own = f"{e['of']}_land{number}"
            if own not in self.shapes:
                for suffix, part in self.tinted[e["of"]]:
                    palette = [(name, tuple((k, number if k == LAND and name.split(":")[-1] in names else v) for k, v in dict(states).items())) for name, states in part.palette]
                    Structure(part.blocks, palette, part.water, part.block_entities, part.entities, part.ticks).write(self.ctx.bp / f"structures/kaw/feature/{own}{suffix}.mcstructure")
                    self.files += 1
                self.shapes[own] = self.shapes[e["of"]]
            e["of"] = own
        return entries

    def extra(self, land: str) -> list:
        """Was in Java Features von Minecraft beisteuern: Korallen, Seegras, Tang, Gras und Zuckerrohr."""
        grass = lambda n, tall: {"k": "bed", "n": n, "m": 8, "r": 6, "deep": 2, "of": [[100 - tall, self.block("minecraft:seagrass")], [tall, *self.plant("minecraft:tall_seagrass")]]}  # noqa: E731
        kelp = lambda n: {"k": "kelp", "n": n, "m": 10, "r": 6, "giant": 0.1}  # noqa: E731
        plants = lambda name, n, m: {"k": "patch", "n": n, "m": m, "r": 6, "of": [[1, *self.plant(K + name)]], "soil": self.plant_soil(K + name)}  # noqa: E731
        coral = lambda n: [{"k": "shape", "of": self.coral(), "n": n, "wet": 999, "fit": 1, "o": 12}, {**self.corals(), "n": 1.5}]  # noqa: E731
        also = self.also
        return {
            # Der Abgrund ist aus Stücken anderer Welten zusammengebrochen: Auf seinen weiten Platten steht mehr davon als in Java, damit sie nicht kahl sind
            "abyss_fractured_lands": lambda: [also("young_oak", 1, _GREEN), also("oak_tree", 0.5, _GREEN), also("birch_tree", 0.3, _GREEN), also("oak_bush", 0.8, _GREEN), also("young_birch", 0.3, _GREEN),
                                              also("forest_fallen_oaks", 0.12, _GREEN), also("forest_mossy_boulders", 0.2, _GREEN), also("world_remnant", 0.07, _GREEN),
                                              self.green("tall_grass", 1, 8), self.green("fern", 1, 6), self.green("dandelion", 0.5, 6), self.green("cornflower", 0.5, 6), self.green("oxeye_daisy", 0.4, 6)],
            "abyss_ember_falls": lambda: [also("ash_fields_spires", 0.25, _NETHER), also("ash_fields_vents", 0.12, _NETHER), also("bone_arch", 0.06, _NETHER),
                                          {"k": "patch", "n": 0.8, "m": 5, "r": 5, "of": [[1, self.block("minecraft:crimson_fungus")]], "soil": self.plant_soil("minecraft:crimson_fungus")}],
            "abyss_star_wreck": lambda: [also("chorus", 1.5, _END), also("shard_spire", 0.2, _END), also("void_ruin", 0.05, _END), also("world_remnant", 0.03, _END)],
            "abyss_shadow_chasm": lambda: [also("shadow_tree", 0.7, _SHADE), plants("moonflower", 0.7, 6), plants("star_blossom", 0.5, 5), plants("moon_fern", 0.4, 4)],
            "abyss_seam": lambda: [also("young_oak", 0.6, _GREEN), also("shadow_tree", 0.6, _SHADE), also("chorus", 0.6, _END), also("world_remnant", 0.05, _GREEN), self.green("poppy", 0.5, 5)],
            # Im Schattenmeer glimmen Algen am Grund, dazwischen steht Tang (in Java ist er leer)
            "abyssal_sea": lambda: [{"k": "bed", "n": 0.6, "m": 40, "r": 7, "deep": 5, "of": [[20, self.block(K + "glow_algae")], [2, self.block(K + "glow_coral")]]}, {**kelp(0.5), "giant": 0}],
            "urmeer_coral_garden": lambda: [*coral(3.5), grass(6, 30)], "urmeer_reef": lambda: [*coral(2.5), grass(5, 30)], "urmeer_deep": lambda: [grass(4, 70), kelp(0.8)],
            "urmeer_trench": lambda: [grass(2, 80)], "urmeer_glow_depths": lambda: [grass(2, 80)], "urmeer_pearl_grounds": lambda: [grass(5, 30)],
            "urmeer_kelp_forest": lambda: [grass(5, 70), kelp(2)],
            "urmeer_isles": lambda: [grass(3, 30), kelp(0.3), self.green("short_grass", 5, 12), self.green("fern", 1.5, 6), self.green("tall_grass", 0.8, 8), self.green("poppy", 0.3, 5),
                                     self.green("dandelion", 0.3, 5), self.green("melon", 0.02, 4),
                                     {"k": "reeds", "n": 1.2, "m": 10, "of": [self.block("minecraft:sugar_cane", age=0)], "stack": 3, "soil": self.soil({"tags": ["dirt", "grass", "sand"]})}],
        }.get(land, lambda: [])()

    def also(self, name, n, soil) -> dict | None:
        """Eine Form, die es schon gibt, auch in einer anderen Gegend: eine der Oberwelt (landscape.py) oder eine aus SHAPES."""
        found = [(path, count) for path, (own, count) in SHAPES.items() if own == name]
        if name not in self.land.built and not found:
            self.ctx.warn(f"Bewuchs: die Form {name} gibt es nicht")
            return None
        shape = self.shape(name, found[0][1] if found else len(self.land.built[name]), tuple(path for path, _ in found[:1]))
        return {"k": "shape", "of": name, "n": n, "soil": self.soil(soil), "o": FIRST.get(name, 10 + min(60, shape["size"] // 20)), **({"sink": 1} if SINKS.search(name) else {})}

    def green(self, name, n, m) -> dict:
        return {"k": "patch", "n": n, "m": m, "r": 6, "of": [[1, *self.plant("minecraft:" + name)]], "soil": self.plant_soil("minecraft:" + name)}

    def corals(self) -> dict:
        kinds = ("tube", "brain", "bubble", "fire", "horn")
        return {"k": "bed", "m": 14, "r": 6, "deep": 1, "of": [[4, self.block(f"minecraft:{k}_coral", waterlogged=True)] for k in kinds] + [[3, self.block(f"minecraft:{k}_coral_fan", waterlogged=True)] for k in kinds]
                + [[6, self.block("minecraft:sea_pickle", pickles=3, waterlogged=True)], [3, self.block(K + "glow_coral")]]}

    def coral(self) -> str:
        self.shape("coral", 15, ())
        return "coral"


#: Beete am Meeresgrund: Java-Art -> ([(Block, Gewicht)], Versuche, Umkreis, Mindesttiefe); leer: Anemonen, je Beet eine Farbe
BEDS = {
    "anemone_garden": ([], 52, 7, 2),
    "glow_field": ([(K + "glow_algae", 23), (K + "glow_coral", 1), ({"id": "minecraft:sea_pickle", "properties": {"pickles": 4, "waterlogged": True}}, 1)], 80, 8, 6),
    "shell_bed": ([({"id": K + kind, "properties": {"shells": n, "facing": side}}, w) for kind in ("cockle_shells", "scallop_shells", "whelk_shells") for n, side, w in
                   ((1, "north", 3), (1, "west", 3), (2, "east", 3), (3, "south", 1))], 18, 6, 1),
    "reef": ([(f"minecraft:{k}_coral", 7) for k in ("tube", "brain", "bubble", "fire", "horn")] + [(f"minecraft:{k}_coral_fan", 5) for k in ("tube", "brain", "bubble", "fire", "horn")]
             + [({"id": "minecraft:sea_pickle", "properties": {"pickles": 3, "waterlogged": True}}, 12), (K + "glow_coral", 12)], 28, 5, 1),
}


def _aloft(java: list, cells: np.ndarray) -> np.ndarray:
    """Für Schwebendes: Luft braucht nicht gesetzt zu werden, und loser Sand am Rand bekommt festen Stein."""
    cells = np.where(np.isin(cells, [i for i, s in enumerate(java) if s.startswith("minecraft:air")]), -1, cells)
    for i, state in enumerate(list(java)):
        if state not in ("minecraft:sand", "minecraft:red_sand", "minecraft:gravel"):
            continue
        firm = {"minecraft:sand": "minecraft:sandstone", "minecraft:red_sand": "minecraft:red_sandstone", "minecraft:gravel": "minecraft:andesite"}[state]
        if firm not in java:
            java.append(firm)
        below = np.full(cells.shape, -1, np.int32)
        below[:, 1:] = cells[:, :-1]
        cells = np.where((cells == i) & (below < 0), java.index(firm), cells)
    return cells


# ---------------------------------------------------------------------------------------------------- Eigene Formen, wo Java eine Form von Minecraft nimmt
class Drawn:
    """Eine von Hand gerechnete Form: {(x, y, z): Java-Zustand}."""

    def __init__(self, ctx, cells: dict):
        self.java = sorted(set(cells.values()))
        low = np.min(list(cells), axis=0)
        self.corner, field = tuple(int(v) for v in low), np.full(np.max(list(cells), axis=0) - low + 1, -1, np.int32)
        for at, state in cells.items():
            field[tuple(np.subtract(at, low))] = self.java.index(state)
        self.cells, self.blocks = field, [translate(ctx, s) for s in self.java]

    def structure(self, _corner, cells) -> Structure:
        wet = np.array([b.water for b in self.blocks] + [False])
        return Structure(cells, [b.key for b in self.blocks], wet[cells])


SIDES = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}


def _corals(flora, name, count, _paths) -> list:
    """Korallenstöcke: Bäumchen, Klauen und Kuppeln in fünf Farben, besetzt mit Zweigen, Fächern und Seegurken."""
    kinds, out = ("tube", "brain", "bubble", "fire", "horn"), []
    for n in range(count):
        dice, main = random.Random(f"coral {n}"), kinds[n % 5]
        cells, body = {}, set()
        if n % 3 == 0:        # ein Bäumchen: Stamm und zwei bis vier Arme, die sich nach oben biegen
            high = dice.randint(1, 3)
            body |= {(0, y, 0) for y in range(high)}
            for dx, dz in dice.sample(list(SIDES.values()), dice.randint(2, 4)):
                x, y, z = dx, high - 1, dz
                body.add((x, y, z))
                for step in range(dice.randint(2, 4)):
                    if step and dice.random() < 0.35:
                        x, z = x + dx, z + dz
                    else:
                        y += 1
                    body.add((x, y, z))
        elif n % 3 == 1:      # eine Klaue: liegende Arme, die an den Enden aufstehen
            body.add((0, 0, 0))
            first = dice.choice(list(SIDES))
            turn = {"north": ("west", "east"), "south": ("east", "west"), "west": ("south", "north"), "east": ("north", "south")}[first]
            for side in (first, *turn[: dice.randint(1, 2)]):
                (dx, dz), x, z = SIDES[side], 0, 0
                for _ in range(dice.randint(2, 3)):
                    x, z = x + dx, z + dz
                    body.add((x, 0, z))
                fx, fz = SIDES[first]
                for y in range(1, dice.randint(2, 4)):
                    body.add((x, y, z))
                    if dice.random() < 0.4:
                        x, z = x + fx, z + fz
                        body.add((x, y, z))
        else:                 # eine Kuppel mit Löchern
            rx, ry, rz = dice.uniform(1.6, 2.6), dice.uniform(1.8, 2.8), dice.uniform(1.6, 2.6)
            for x in range(-3, 4):
                for y in range(4):
                    for z in range(-3, 4):
                        d = (x / rx) ** 2 + (y / ry) ** 2 + (z / rz) ** 2
                        if 0.42 < d <= 1.05 and dice.random() > 0.08:
                            body.add((x, y, z))
        for at in body:
            cells[at] = f"minecraft:{main}_coral_block"
        for x, y, z in sorted(body):
            if (x, y + 1, z) not in body and dice.random() < 0.5:
                kind = dice.choice(kinds)
                cells[x, y + 1, z] = dice.choice([f"minecraft:{kind}_coral[waterlogged=true]", f"minecraft:{kind}_coral_fan[waterlogged=true]", "minecraft:sea_pickle[pickles=2,waterlogged=true]"])
            for side, (dx, dz) in SIDES.items():
                at = (x + dx, y, z + dz)
                if at not in body and at not in cells and dice.random() < 0.16:
                    cells[at] = f"minecraft:{dice.choice(kinds)}_coral_wall_fan[facing={side},waterlogged=true]"
        drawn = Drawn(flora.ctx, cells)
        out.append((drawn.corner, drawn.cells, drawn))
    return out


def _fungi(flora, name, count, _paths) -> list:
    """Riesige Karmesinpilze: ein hoher Stiel, eine Kappe aus Warzenblöcken mit Pilzlichtern, von der Ranken hängen."""
    out = []
    for n in range(count):
        dice = random.Random(f"crimson {n}")
        high, wide, cells = dice.randint(5, 10), dice.choice((2, 2, 3)), {}
        tall = dice.randint(3, 4)
        for k in range(tall):
            r, y = wide if k < tall - 1 else wide - 1, high - tall + 1 + k
            for x in range(-r, r + 1):
                for z in range(-r, r + 1):
                    rim = max(abs(x), abs(z)) == r
                    if rim and abs(x) == abs(z) == r and dice.random() < 0.7 or not rim and k < tall - 1 or dice.random() < 0.04:
                        continue
                    cells[x, y, z] = "minecraft:shroomlight" if dice.random() < 0.08 else "minecraft:nether_wart_block"
                    if k == 0 and rim and dice.random() < 0.3:
                        long = dice.randint(1, max(1, min(4, y - 1)))
                        for d in range(1, long + 1):
                            cells[x, y - d, z] = "minecraft:weeping_vines[age=22]" if d == long else "minecraft:weeping_vines_plant"
        for y in range(high + 1):
            cells[0, y, 0] = "minecraft:crimson_stem[axis=y]" if y < high else "minecraft:nether_wart_block"
        drawn = Drawn(flora.ctx, cells)
        out.append((drawn.corner, drawn.cells, drawn))
    return out


def _chorus(flora, name, count, _paths) -> list:
    """Der Chorus des End (landscape.py baut ihn mit denselben Würfen)."""
    out = []
    for n in range(count):
        blocks, palette = _chorus_plant(random.Random(f"chorus {n}"))
        holder = type("Chorus", (), {"java": [p[0] for p in palette], "structure": lambda self, _corner, cells, palette=palette: Structure(cells, palette)})()
        out.append(((-(blocks.shape[0] // 2), 0, -(blocks.shape[2] // 2)), blocks, holder))
    return out


def _shorter(flora, name, count, paths) -> list:
    """Hohe Meeresbäume auch für flacheres Wasser: zu jedem ein kürzerer, dem in der Mitte ein Stück Stamm fehlt (nur, wo der Stamm danach wieder zusammenpasst)."""
    out = flora.samples(flora, name, count, paths)[:6]
    for corner, cells, sample in list(out):
        trunk = Flora.solid(cells, sample)
        for gap in (6, 5, 4, 3):
            spots = [a for a in range(2, cells.shape[1] - gap - 4) if (trunk[:, a] & trunk[:, a + gap]).any() and trunk[:, a - 1].any()]
            if spots:
                a = spots[0]
                out.append((corner, np.concatenate([cells[:, :a], cells[:, a + gap:]], axis=1), sample))
                break
    return out[:count]


MAKERS = {"coral": _corals, "crimson_giant": _fungi, "chorus": _chorus, "sea_kelpwood": _shorter, "sea_abysswood": _shorter}


def write(ctx, land) -> None:
    Flora(ctx, land).run()
