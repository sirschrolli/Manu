"""Alle Rezepte der Java-Mod: Werkbank, Steinsäge, Öfen, Schmiedetisch und Braustand als bp/recipes, eigene Maschinen als Tabellen für Scripts
(siehe machines.py).

Was in Bedrock anders ist: Formlose Rezepte geben nichts zurück – stehen Eimer oder Flaschen darin, wird daraus ein geformtes Rezept, das sie
zurücklegt. Fremde Merkmale (Tags) kann man nicht erweitern – gibt es eines in Bedrock nicht, entsteht je Gegenstand ein Rezept. Erfahrung und
Brenndauer legt der Ofen fest. Gefärbt wird im Kessel (minecraft:dyeable) statt an der Werkbank."""
import itertools
import json
from collections import Counter

from . import homecooking, machines, potions, vanilla
from .common import MOD, short
from .items import RECIPE_TAGS, java_tags

FORMAT = "1.26.70"
#: Was von einer Zutat übrig bleibt
REST = {"minecraft:milk_bucket": "minecraft:bucket", "minecraft:water_bucket": "minecraft:bucket", "minecraft:lava_bucket": "minecraft:bucket",
        "minecraft:honey_bottle": "minecraft:glass_bottle", "minecraft:dragon_breath": "minecraft:glass_bottle", "kingdomsatwar:vinegar": "minecraft:glass_bottle"}
#: Muster, die es schon gibt (Vermessungsstab = Kupferspeer, Zifferblatt = Polierter Kalzit, Kometenarmreif = Sternenwanderer-Helm): eigene Anordnung
PATTERNS = {"surveyors_rod": ["S", "C", "S"], "clock_face": [" K ", "K K", " K "], "comet_bracelet": ["B B", "BGB"]}
#: Passen zwei Rezepte zugleich, gewinnt die kleinere Zahl (sonst 0): Zwei Gersten nebeneinander sind Brötchen, in jeder anderen Lage Mehl – wie in Java,
#: das der Kennung nach sucht
LATER = {"flour_from_barley": 1}
#: Was von Anfang an im Rezeptbuch steht: Das erste Ziel der Geschichte ist eine Siedlung, und niemand soll raten, was er dafür sammeln muss
ALWAYS = {"town_banner"}
#: Rezepte von Minecraft, die es in der Java-Mod nicht gibt (dort `data/minecraft/recipe` mit „never“), und welches von uns unter ihrer Kennung an ihre Stelle
#: tritt: Den Kompass ersetzt der Wegkompass.
INSTEAD = {"compass": "waystone_compass", "recovery_compass": "recovery_compass_from_waystone_compass", "map": "map_from_paper"}
#: Auf jeder Karte von Java sieht man, wo man ist; in Bedrock nur auf der, für die Minecraft einen Kompass verlangt. Neun Blatt Papier geben darum gleich diese.
LOCATOR = {"map_from_paper": {"item": "minecraft:empty_map", "data": 2}}
OVENS = {"smelting": ["furnace"], "blasting": ["blast_furnace"], "smoking": ["smoker"], "campfire_cooking": ["campfire", "soul_campfire"]}


class Recipes:
    def __init__(self, ctx):
        self.ctx = ctx
        self.tags = {name: [v if isinstance(v, str) else v["id"] for v in tag["values"]] for name, tag in java_tags(ctx).items()}
        self.done = Counter()
        self.written = {}

    # ---------------------------------------------------------------- Zutaten
    def members(self, tag: str) -> list:
        """Die Gegenstände eines Merkmals der Mod, Verweise aufgelöst."""
        found = []
        for value in self.tags[tag]:
            found += self.members(value[1:]) if value.startswith("#") else [vanilla.name(value)]
        return list(dict.fromkeys(found))

    def choices(self, ref) -> list:
        """Womit man eine Zutat erfüllen kann: Kennungen und {"tag": …}. Mehr als eine heißt: je Wahl ein eigenes Rezept."""
        if isinstance(ref, list):
            return [c for one in ref for c in self.choices(one)]
        if not ref.startswith("#"):
            return [vanilla.name(ref)]
        tag = ref[1:]
        if tag in vanilla.TAGS:
            known = vanilla.TAGS[tag]
            own = [m for m in self.members(tag) if m.startswith(MOD)] if tag in self.tags else []
            return [{"tag": known}] if isinstance(known, str) else known + own
        members = self.members(tag)
        blocks = any(self.ctx.items.get(m, {}).get("block") == m for m in members)
        return [{"tag": tag}] if RECIPE_TAGS.search(tag) and not blocks or tag == f"{MOD}:fish" else members

    def variants(self, refs: list):
        """Alle Kombinationen der Zutaten (gleiche Zutaten bekommen überall dieselbe Wahl)."""
        distinct = {json.dumps(r): r for r in refs}
        for picked in itertools.product(*(self.choices(r) for r in distinct.values())):
            table = dict(zip(distinct, picked))
            yield [table[json.dumps(r)] for r in refs]

    # ---------------------------------------------------------------- Schreiben
    def put(self, name: str, kind: str, tags: list, body: dict) -> None:
        self.written[name] = {"format_version": FORMAT, f"minecraft:{kind}": {"description": {"identifier": f"{MOD}:{name}"}, "tags": tags, **body}}
        self.ctx.write("bp", f"recipes/{short(name, 66)}.json", self.written[name])
        self.done[tags[0]] += 1

    def result(self, value: dict):
        item, count = vanilla.name(value["id"]), value.get("count", 1)
        return {"item": item, "count": count} if count > 1 else item

    @staticmethod
    def unlock(picked: list, wanted: list) -> list:
        """Womit das Rezept im Buch erscheint: wie in Java, sonst mit der ersten Zutat."""
        found = [p for p in picked if p in wanted] or picked[:1]
        return [p if isinstance(p, dict) else {"item": p} for p in list(dict.fromkeys(json.dumps(f) for f in found)) for p in [json.loads(p)]]

    def number(self, name: str, i: int) -> str:
        return name if i == 0 else f"{name}_{i + 1}"

    def shaped(self, name, java, wanted) -> None:
        keys = list(java["key"])
        for i, picked in enumerate(self.variants([java["key"][k] for k in keys])):
            table = dict(zip(keys, picked))
            unlock = {"context": "AlwaysUnlocked"} if name in ALWAYS else self.unlock(picked, wanted)
            self.shape(self.number(name, i), PATTERNS.get(name, java["pattern"]), table, java["result"], unlock)

    def shape(self, name, pattern, table, result, unlock) -> None:
        used = Counter("".join(pattern))
        rest = Counter()
        for key, item in table.items():
            if isinstance(item, str) and item in REST:
                rest[REST[item]] += used[key]
        out = LOCATOR.get(name) or self.result(result)
        if rest:
            out = [out] + [{"item": item, "count": n} if n > 1 else item for item, n in rest.items()]
        self.put(name, "recipe_shaped", ["crafting_table"], {"pattern": pattern, "key": table, "unlock": unlock, "result": out})

    def shapeless(self, name, java, wanted) -> None:
        for i, picked in enumerate(self.variants(java["ingredients"])):
            unlock = self.unlock(picked, wanted)
            if any(isinstance(p, str) and p in REST for p in picked):
                # der Reihe nach ins Gitter, damit Eimer und Flaschen zurückkommen
                wide = 2 if len(picked) <= 4 else 3
                keys = {json.dumps(p): "ABCDEFGHI"[n] for n, p in enumerate(dict.fromkeys(json.dumps(p) for p in picked).keys()) for p in [json.loads(p)]}
                text = "".join(keys[json.dumps(p)] for p in picked).ljust(-(-len(picked) // wide) * wide)
                table = {keys[json.dumps(p)]: p for p in picked}
                self.shape(self.number(name, i), [text[n:n + wide] for n in range(0, len(text), wide)], table, java["result"], unlock)
            else:
                order = {"priority": LATER[name]} if name in LATER else {}
                self.put(self.number(name, i), "recipe_shapeless", ["crafting_table"], {**order, "ingredients": picked, "unlock": unlock, "result": self.result(java["result"])})

    def sawn(self, name, java, wanted) -> None:
        for i, picked in enumerate(self.choices(java["ingredient"])):
            self.put(self.number(name, i), "recipe_shapeless", ["stonecutter"], {"priority": 0, "ingredients": [picked], "unlock": self.unlock([picked], wanted),
                                                                                 "result": self.result(java["result"])})

    def ovens(self, found: dict, wanted: dict) -> None:
        """Ein Rezept je Zutat und Ergebnis für alle Öfen, die es können."""
        merged = {}
        for name, java in found.items():
            for picked in self.choices(java["ingredient"]):
                key = json.dumps([picked, java["result"]])
                merged.setdefault(key, [name, picked, java["result"], [], wanted.get(name, [])])[3].extend(OVENS[java["type"].split(":")[1]])
        used = set()
        for name, picked, result, tags, unlock in merged.values():
            plain = result["id"].split(":")[1]
            source = (picked["tag"] if isinstance(picked, dict) else picked).split(":")[1]
            new = f"{plain}_from_{source}"
            assert new not in used, new
            used.add(new)
            count = result.get("count", 1)
            out = vanilla.name(result["id"])
            self.put(new, "recipe_furnace", list(dict.fromkeys(tags)), {"unlock": self.unlock([picked], unlock), "input": picked,
                                                                       "output": {"item": out, "count": count} if count > 1 else out})

    def smithing(self, name, java) -> None:
        self.put(name, "recipe_smithing_transform", ["smithing_table"], {k: vanilla.name(java[k]) for k in ("template", "base", "addition")}
                 | {"result": vanilla.name(java["result"]["id"])})


def unlocks(ctx) -> dict:
    """Rezept -> die Zutaten, mit denen es in Java im Rezeptbuch erscheint."""
    found = {}
    for value in ctx.data("advancement/recipes").values():
        items = [entry["items"] for c in value["criteria"].values() if c["trigger"] == "minecraft:inventory_changed" for entry in c["conditions"]["items"]]
        for recipe in value.get("rewards", {}).get("recipes", []):
            found[recipe.split(":")[1]] = items
    return found


def run(ctx) -> None:
    recipes, wanted = Recipes(ctx), unlocks(ctx)
    ovens, skipped = {}, Counter()
    cooked = homecooking.run(ctx, recipes.tags)                      # Essen gibt es nur noch an den Kochstellen
    for name, java in ctx.data("recipe").items():
        if name in cooked:
            continue
        kind = java["type"].split(":")[1]
        want = [c for ref in wanted.get(name, []) for c in recipes.choices(ref)]
        if kind == "crafting_shaped":
            recipes.shaped(name, java, want)
        elif kind == "crafting_shapeless":
            recipes.shapeless(name, java, want)
        elif kind == "stonecutting":
            recipes.sawn(name, java, want)
        elif kind in OVENS:
            ovens[name] = java
        elif kind == "smithing_transform":
            recipes.smithing(name, java)
        elif kind not in ("brewing", "crafting_dye", "crafting_copying"):          # Tränke: potions.py; Färben: Kessel; Reparatur abschreiben: scripts/craft/copying.js
            skipped[kind] += 1
    recipes.ovens(ovens, {n: [c for ref in wanted.get(n, []) for c in recipes.choices(ref)] for n in ovens})
    for sand in recipes.members("minecraft:smelts_to_glass"):       # Schattensand und Abgrundsand: Java nennt sie in einem Merkmal, das Bedrock nicht kennt
        if sand.startswith(MOD):
            recipes.put("glass_from_" + sand.split(":")[1], "recipe_furnace", ["furnace"], {"unlock": [{"item": sand}], "input": sand, "output": "minecraft:glass"})
    for name, body, kind in potions.recipes(ctx):
        recipes.put(name, kind, ["brewing_stand"], body)
    for name, body, kind in potions.dipping(ctx):
        recipes.put(name, kind, ["crafting_table"], body)
    for vanilla_name, own in INSTEAD.items():
        body = recipes.written[own]
        ctx.write("bp", f"recipes/minecraft_{vanilla_name}.json", {**body, "minecraft:recipe_shaped": {**body["minecraft:recipe_shaped"], "description": {"identifier": f"minecraft:{vanilla_name}"}}})
    machines.run(ctx)
    for kind, n in skipped.items():
        ctx.warn(f"Rezepte ohne Entsprechung: {n} × {kind}")
    ctx.report(f"{sum(recipes.done.values())} Rezepte (" + ", ".join(f"{k} {n}" for k, n in recipes.done.most_common()) + ")")
