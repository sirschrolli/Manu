#!/usr/bin/env python3
"""Kommt man an jeden Gegenstand wirklich heran, den ein Fortschritt oder Auftrag verlangt? herkunft.py ZIEL [--alles] [--zeig GEGENSTAND …]

erreichbar.py fragt, ob es etwas gibt und ob es jemand nennt. Das genügt nicht: Die „Tontafel“ stand in vielen Tabellen, aber jede Beute gab nur die sechs einzelnen
Tafeln her. Darum rechnet dieses Werkzeug am gebauten Paket nach, was sich wirklich erreichen lässt, bis nichts mehr dazukommt:
  Blöcke, die in der Welt stehen (Bauteile, Landschaft, Scripts), wenn ihr Abbau sie selbst hergibt; sonst nur ihre Beute
  Beutetabellen, die jemand benutzt (Wesen, Blöcke, Truhen in Bauteilen, Scripts, andere Tabellen)
  was Händler verkaufen, und jedes Rezept – auch Küche, Brauerei, Räucherofen, Schmelze –, sobald alle Zutaten zu haben sind
  was nur ein Script ausgibt (BY_SCRIPT: von Hand nachgesehen, mit der Stelle)
Gegenstände von Minecraft gelten als zu haben; --alles nennt die, die in einer Kette stecken und in Minecraft aus einem Bauwerk stammen, das es in neuem Land nicht gibt.
Endet mit 1, wenn etwas ohne Herkunft bleibt."""
from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from collections import defaultdict
from pathlib import Path

MOD = "kingdomsatwar"
#: Was nur ein Script ausgibt -> wo (am 26.12.2026 im Quelltext nachgesehen)
BY_SCRIPT = {
    "blood_moon_shard": "events/bloodmoon.js (Beute im Blutmond)", "blueprint": "town/architect.js, town/windows.js (Baumeister)", "blueprint_custom": "town/architect.js (selbst gezeichnet)","bronze_angler_trophy": "fishing/contest.js (Preis)",
    "silver_angler_trophy": "fishing/contest.js (Preis)", "gold_angler_trophy": "fishing/contest.js (Preis)", "candy_apple": "events/festival.js (Erntedankfest)",
    "captain_ring": "war/bounty/captive.js (Hauptmann der Bande)", "field_stew": "war/camp/kitchen.js (Feldküche)", "raw_meteoric_iron": "events/meteors.js (Meteorit)",
    "shadow_heart": "boss/dragons/nyxar.js", "tide_spear": "boss/welten/karkinos.js", "truffle": "companions/beasts/truffle_pig.js", "vinegar": "craft/brewery.js (gesäuert)",
    **{f"{e}_dragon_egg": "Drachennest (boss/lairs.js, companions/dragon)" for e in ("fire", "ice", "lightning", "nature", "earth", "water")},
}
#: Gibt es in Minecraft nur aus Bauwerken der Oberwelt, die in neuem Land nicht entstehen (world/vanilla.js)
LOST = set(("echo_shard disc_fragment_5 recovery_compass heart_of_the_sea sponge wet_sponge prismarine_shard prismarine_crystals totem_of_undying trial_key ominous_trial_key "
            "heavy_core breeze_rod mace sniffer_egg torchflower_seeds pitcher_pod enchanted_golden_apple reinforced_deepslate").split())


def load(path: Path):
    return json.loads(re.sub(r"^\s*//.*$", "", path.read_text("utf-8"), flags=re.M))


def full(name: str) -> str:
    return name if ":" in name else f"minecraft:{name}"


class Origins:
    def __init__(self, root: Path):
        self.bp = root / "bp"
        self.why: dict = {}
        self.used: dict = {}
        self.read()
        self.sources()
        self.close()

    # ------------------------------------------------------------------------------------------------ Das Paket lesen
    def read(self):
        scripts = {str(f.relative_to(self.bp / "scripts")): f.read_text("utf-8") for f in (self.bp / "scripts").rglob("*.js") if "tests" not in f.parts}
        self.programs = {n: re.sub(r"^\s*(//|\*|/\*).*$", "", t, flags=re.M) for n, t in scripts.items() if not n.startswith("data/")}
        names = {"brew": "recipes_brewery", "kitchen": "recipes_kitchen", "home": "recipes_home","trade": "town_trades", "magic": "magic", "story": "story"}
        code = "const D = process.argv[1], out = {}; for (const [k, f] of Object.entries(" + json.dumps(names) + ")) out[k] = { ...(await import(D + f + '.js')) }; console.log(JSON.stringify(out));"
        self.data = json.loads(subprocess.run(["node", "--input-type=module", "-e", code, f"{self.bp}/scripts/data/"], capture_output=True, text=True, check=True).stdout)
        text = scripts["data/progress.js"]
        self.rows = [(f"{tab['id']}/{row.split('|')[0]}", row.split("|")[3]) for tab in json.loads(text[text.index("{"):text.rindex("}") + 1])["tabs"] for group in tab["rows"] for row in group.split("\n")]
        self.blocks, self.items, self.entities, self.tags = {}, set(), {}, defaultdict(set)
        for f in (self.bp / "items").rglob("*.json"):
            item = load(f)["minecraft:item"]
            self.items.add(item["description"]["identifier"])
            for tag in item.get("components", {}).get("minecraft:tags", {}).get("tags", []):
                self.tags[tag].add(item["description"]["identifier"])
        for f in (self.bp / "blocks").rglob("*.json"):
            block = load(f)["minecraft:block"]
            self.blocks[block["description"]["identifier"]] = block
        for f in (self.bp / "entities").rglob("*.json"):
            text = f.read_text("utf-8")
            self.entities[re.search(r'"identifier":\s*"([^"]+)"', text)[1]] = text
        self.tables = {str(f.relative_to(self.bp)): load(f) for f in (self.bp / "loot_tables").rglob("*.json")}
        world, self.chests = set(), set()
        for f in (self.bp / "structures").rglob("*.mcstructure"):
            raw = f.read_bytes()
            world |= {x.decode() for x in re.findall(rb"kingdomsatwar:[a-z0-9_]+", raw)}
            self.chests |= {x.decode() for x in re.findall(rb"loot_tables/[\w/.-]+?\.json", raw)}
        for part in ("features", "feature_rules", "biomes"):
            for f in (self.bp / part).rglob("*.json"):
                world |= set(re.findall(r"kingdomsatwar:[a-z0-9_]+", f.read_text("utf-8")))
        for name, text in scripts.items():
            if name.startswith(("world/", "dungeon/", "worlds/", "craft/", "town/", "war/", "data/ground", "data/craft_nature", "data/town_plans", "data/flora")):
                world |= set(re.findall(r"kingdomsatwar:[a-z0-9_]+", text))
            if name.startswith(("craft/wild", "worlds/", "world/", "dungeon/", "events/", "companions/", "boss/")):
                world |= {f"{MOD}:{x}" for x in re.findall(r"""["'`]([a-z0-9_]+)["'`]""", text)}
        self.standing = {b for b in self.blocks if b in world}

    # ------------------------------------------------------------------------------------------------ Woher etwas kommt
    def have(self, name: str, reason: str) -> bool:
        name = full(name.split("|")[0])
        return name not in self.why and self.why.setdefault(name, reason) is reason

    def drops(self, path: str) -> set:
        found = set()

        def walk(node):
            if isinstance(node, dict):
                if node.get("type") == "item" and isinstance(node.get("name"), str):
                    found.add(full(node["name"]))
                for value in node.values():
                    walk(value)
            elif isinstance(node, list):
                for value in node:
                    walk(value)
        walk(self.tables[path])
        return found

    def use(self, path: str, reason: str) -> bool:
        path = path if path.startswith("loot_tables/") else f"loot_tables/{path}"
        path = path if path.endswith(".json") else f"{path}.json"
        if path not in self.tables or path in self.used:
            return False
        self.used[path] = reason
        for other in re.findall(r'"name":\s*"(loot_tables/[^"]+)"', json.dumps(self.tables[path])):
            self.use(other, path)
        for item in self.drops(path):
            self.have(item, f"Beute {path[12:-5]} ({reason})")
        return True

    @staticmethod
    def loot_of(block: dict) -> list:
        return re.findall(r"loot_tables/[\w/.-]+?\.json", json.dumps(block))

    def sources(self):
        for name, where in BY_SCRIPT.items():
            self.have(f"{MOD}:{name}", f"Script: {where}")
        for name, text in self.entities.items():
            for path in re.findall(r"loot_tables/[\w/.-]+?\.json", text):
                self.use(path, f"Wesen {name}")
        for path in self.chests:
            self.use(path, "Bauwerk")
        code = "\n".join(self.programs.values())
        for word in set(re.findall(r"""["'`]([\w/.-]+/[\w/.-]+)["'`]""", code)) | set(re.findall(r"loot_tables/[\w/.-]+", code)):
            self.use(word, "Script")
        patterns = [(t, re.compile("^" + re.sub(r"\\\$\\\{.*?\\\}", "[^/]+", re.escape(t.removeprefix("loot_tables/").removesuffix(".json"))) + "$")) for t in set(re.findall(r"`([^`\n]*\$\{[^`\n]*)`", code)) if "/" in t and len(t) < 120]
        for path in self.tables:
            for text, pattern in patterns:
                if path not in self.used and len(re.sub(r"\$\{.*?\}", "", text)) >= 5 and pattern.match(path[12:-5]):
                    self.use(path, f"Script-Muster {text}")
        for name in self.standing:
            block = self.blocks[name]
            if block.get("components", {}).get("minecraft:destructible_by_mining", True) is False:
                continue
            paths = [p for p in self.loot_of(block) if p in self.tables]
            for path in paths:
                self.use(path, f"Block {name}")
            if not paths or any(name in self.drops(path) for path in paths):
                self.have(name, "steht in der Welt")
        for offer in self.data["trade"]["OFFERS"]:
            if isinstance(offer[2], list):
                self.have(offer[2][0], "Händler")

    def ingredient(self, node) -> list:
        if isinstance(node, str):
            return [full(node.split("|")[0])]
        if isinstance(node, list):
            return [x for part in node for x in self.ingredient(part)]
        return ["#" + node["tag"]] if "tag" in node else [full(node["item"].split("|")[0])]

    def recipes(self):
        for f in (self.bp / "recipes").rglob("*.json"):
            for kind, body in load(f).items():
                if kind == "format_version" or "deprecated" in body.get("tags", ()):               # abgeschaltet: Essen gibt es nur noch an den Kochstellen (kaw/homecooking.py)
                    continue
                made = body.get("result", body.get("output"))
                made = [full((x if isinstance(x, str) else x.get("item", "")).split("|")[0]) for x in (made if isinstance(made, list) else [made]) if x]
                if kind == "minecraft:recipe_shaped":
                    need = [self.ingredient(v) for v in body["key"].values()]
                elif kind == "minecraft:recipe_shapeless":
                    need = [self.ingredient(v) for v in body["ingredients"]]
                else:
                    need = [self.ingredient(body[k]) for k in ("input", "reagent", "template", "base", "addition") if k in body]
                yield made, need, f"Rezept {f.stem}"
        for dish in self.data["kitchen"]["DISHES"]:
            yield [f"{MOD}:{dish['id']}"], [[full(x) for x in n["items"]] for n in dish["needs"] if "items" in n], f"Küche {dish['id']}"
        for dish in self.data["home"]["HOME"]:
            yield [dish["item"]], [n["items"] for n in dish["needs"] if n["items"]], "einfache Küche"
        for brew in self.data["brew"]["BREWS"]:
            yield [brew["drink"]], [[x] for x in brew["needs"]], "Braukessel"
            yield [brew["spirit"]], [[brew["drink"]]], "Brennblase"
        for table, where in ((self.data["brew"]["SMOKED"], "Räucherofen"), (self.data["magic"]["SMELT"], "Ofen")):
            for raw, done in table.items():
                yield [done], [[raw]], where

    def got(self, name: str) -> bool:
        if name.startswith("#"):
            return name.startswith("#minecraft:") or any(i in self.why for i in self.tags.get(name[1:], ()))
        return name.startswith("minecraft:") or name in self.why

    def close(self):
        recipes, more = list(self.recipes()), True
        while more:
            more = False
            for made, need, where in recipes:
                if all(any(self.got(x) for x in choice) for choice in need):
                    parts = sorted({next(x for x in choice if self.got(x)).split(":")[-1] for choice in need})
                    more |= any([self.have(item, f"{where} <- {' + '.join(parts)}") for item in made])
            # was man hat, kann man setzen: Pflanzen, Öfen, Setzlinge – ihre Beute zählt dann auch
            for name, block in self.blocks.items():
                if name in self.why:
                    more |= any([self.use(path, f"Block {name}") for path in self.loot_of(block)])

    # ------------------------------------------------------------------------------------------------ Was gebraucht wird
    def wanted(self) -> dict:
        found = defaultdict(list)
        for name, goal in self.rows:
            kind, _, rest = goal.partition(":")
            if kind.lower() in ("h", "w", "u"):
                values = [f"minecraft:{v[1:]}" if v.startswith("~") else f"{MOD}:{v}" for v in rest.split(":")[0].split(",")]
                # klein: eines genügt; groß und ganze Rüstungssätze: alle
                if kind.isupper() or kind == "w" or not any(self.got(v) for v in values):
                    for value in values:
                        found[value].append(name)
                else:
                    found[next(v for v in values if self.got(v))].append(name)
        quests = self.data["story"]["STORY"]["quests"]
        for quest in quests["templates"]:
            if quest[2]:
                found[quest[2]].append(f"Auftrag {quest[0]}")
        for chain in quests["chains"]:
            for step in chain["steps"]:
                if step.get("item") and step["item"] != f"{MOD}:caravan_casket":                # (die Schatulle liegt beim Hauptmann: story/chains.js)
                    found[step["item"]].append(f"Questreihe {chain['id']}")
        return found


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("ziel", type=Path)
    parser.add_argument("--alles", action="store_true")
    parser.add_argument("--zeig", nargs="*", default=[])
    args = parser.parse_args()
    origins = Origins(args.ziel)
    for name in args.zeig:
        print(f"{name}: {origins.why.get(name if ':' in name else f'{MOD}:{name}', 'keine Herkunft')}")
    wanted = origins.wanted()
    missing = {name: who for name, who in wanted.items() if not origins.got(name)}
    print(f"{len(wanted)} verlangte Gegenstände, {len(missing)} ohne Herkunft; {len(origins.used)} von {len(origins.tables)} Beutetabellen benutzt")
    for name, who in sorted(missing.items()):
        print(f"  fehlt {name}: {', '.join(who[:4])}")
    if args.alles:
        for name, reason in sorted(origins.why.items()):
            lost = [x for x in LOST if re.search(rf"(^| ){x}( |$)", reason.partition("<- ")[2])]
            if lost and name in wanted:
                print(f"  braucht {', '.join(lost)} (gibt es in neuem Land nicht von Minecraft; bei uns: {'; '.join(origins.why.get('minecraft:' + x, 'nirgends') for x in lost)}): {name}")
    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main())
