"""Prüft jedes Rezept eines gebauten Pakets – Werkbank, Öfen, Braustand, Schmiedetisch und die Maschinen der Mod (Küche, Brauerei, Räucherkammer,
Schmiedeamboss, Glasbläser):

    pruefe_rezepte.py ZIEL [--woher kennung,kennung] [--ungenutzt]

1. Gibt es jede Zutat und jedes Ergebnis (im Paket oder bei Minecraft)?
2. Kommt man an jede Zutat heran? Herkunft: Welt (Blöcke in Bauwerken, Features, Biomen, von Scripts gesetzt), Beute (Tabellen, auf die etwas verweist),
   Handel, Geschenk (ein Script gibt es) – oder ein anderes Rezept, dessen Zutaten man bekommt.

--woher nennt alle Quellen eines Gegenstands (auch, wo er nur erwähnt wird), --ungenutzt Beutetabellen, auf die nichts verweist. Rückgabewert 1, wenn
etwas fehlt."""
import json
import os
import re
import sys
from collections import defaultdict
from pathlib import Path

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples"))
MOD = "kingdomsatwar:"
#: Bekommt bei Minecraft niemand ohne Befehl oder Kreativmodus
NEVER = {f"minecraft:{n}" for n in ("bedrock", "barrier", "command_block", "chain_command_block", "repeating_command_block", "command_block_minecart", "structure_block", "structure_void", "jigsaw",
                                    "end_portal_frame", "spawner", "mob_spawner", "trial_spawner", "vault", "budding_amethyst", "reinforced_deepslate", "farmland", "frosted_ice", "allow", "deny",
                                    "border_block", "light_block", "debug_stick", "farmland", "grass_path", "invisible_bedrock")}
#: Zeilen, in denen ein Script einen Gegenstand hergibt oder einen Block in die Welt setzt
GIVES = re.compile(r"new ItemStack\(|spawnItem|\b(give|hand|leave|drop|gift|reward|loot)\w*\(|\bspoils\b|\brewards?\b")
SETS = re.compile(r"setType|setPermutation|BlockPermutation\.resolve|fillBlocks|setblock|\b(put|place|set)\(|setBlock")
#: In diesen Ordnern bauen Scripts die Welt: Jeder Blockname in Anführungszeichen ist dort zu finden
LANDS = re.compile(r"scripts/(worlds/|craft/wild\.js|data/flora\.js)")


def load(file):
    return json.loads(file.read_text(encoding="utf-8"))


def listed(value):
    return [] if value is None else value if isinstance(value, list) else [value]


def js_const(file, name):
    """Eine Konstante aus einer erzeugten Datentabelle (`export const NAME = <JSON>;`)."""
    text = file.read_text(encoding="utf-8")
    start = text.index(f"export const {name} = ") + len(f"export const {name} = ")
    return json.JSONDecoder().raw_decode(text[start:])[0]


def borrowed(node: dict) -> str | None:
    """Die Tabelle von Minecraft, für die ein Zettel in einer unserer Truhen steht: ein unsichtbarer Stempel „kaw:loot:…“ in der ersten Zeile (tools/kaw/loot.py)."""
    line = next((str(f["lore"][0]) for f in node.get("functions", []) if f.get("function") == "set_lore" and f.get("lore")), "")
    if not re.fullmatch(r"(?:§[0-9a-f]){2,}", line):
        return None
    text = bytes.fromhex(line.replace("§", "")).decode()
    return text.removeprefix("kaw:loot:") if text.startswith("kaw:loot:") else None


class Pack:
    def __init__(self, out):
        self.bp = Path(out) / "bp"
        self.items, self.blocks, self.tags = {}, {}, defaultdict(set)
        for file in (self.bp / "items").glob("*.json"):
            item = load(file)["minecraft:item"]
            self.items[item["description"]["identifier"]] = item
            for tag in listed(item.get("components", {}).get("minecraft:tags", {}).get("tags")):
                self.tags[tag].add(item["description"]["identifier"])
        for file in (self.bp / "blocks").glob("*.json"):
            block = load(file)["minecraft:block"]
            self.blocks[block["description"]["identifier"]] = block
        self.vanilla = self.known("items") | self.known("blocks")
        self.sources = defaultdict(set)         # Kennung -> {(Art, Näheres)}
        self.recipes = []                       # (Name, [[Zutat oder Ersatz, …], …], Ergebnis)
        self.used = set()
        self.scripts = {f.relative_to(self.bp).as_posix(): f.read_text(encoding="utf-8") for f in (self.bp / "scripts").rglob("*.js")}

    @staticmethod
    def known(kind):
        file = SAMPLES / f"metadata/vanilladata_modules/mojang-{kind}.json"
        if not file.is_file():
            return set()
        data = load(file)
        return {e["name"] for e in data["data_items"]} | {e.get("command_name", e["name"]) for e in data["data_items"]}

    def exists(self, name):
        return name in self.items or name in self.blocks or name in self.vanilla or not self.vanilla and name.startswith("minecraft:")

    # ------------------------------------------------------------------------------------------ Rezepte
    def options(self, part):
        """Womit eine Zutat erfüllt ist: Liste von Kennungen – oder ["#tag"], wenn Minecraft den Tag selbst kennt."""
        if isinstance(part, str):               # „minecraft:splash_potion:4“: Die Zahl sagt, was in der Flasche ist
            return [re.sub(r"^(\w+:\w+):\d+$", r"\1", part)]
        if "tags" in part:                      # eine Frage wie in minecraft:repairable
            return [o for tag in re.findall(r"'([^']+)'", part["tags"]) for o in self.options({"tag": tag})]
        if "tag" in part:
            return sorted(self.tags[part["tag"]]) or ["#" + part["tag"]]
        return [part["item"]]

    def crafting(self):
        for file in sorted((self.bp / "recipes").glob("*.json")):
            data = load(file)
            kind = next(k for k in data if k.startswith("minecraft:recipe_"))
            r = data[kind]
            if "deprecated" in listed(r.get("tags")):               # abgeschaltet: Essen, das es nur noch an den Kochstellen gibt (kaw/homecooking.py)
                continue
            parts = listed(r.get("ingredients")) + list(r.get("key", {}).values()) + [r[k] for k in ("input", "reagent", "template", "base", "addition") if k in r]
            results = listed(r.get("result")) + listed(r.get("output"))
            names = [x if isinstance(x, str) else x.get("item") for x in results]
            self.recipes.append((f"{kind[17:]} {file.stem}", [self.options(p) for p in parts if not (isinstance(p, str) and "potion_type" in p)], names[:1] if names else [], names[1:]))

    def machines(self):
        data = self.bp / "scripts/data"
        fish = {i for i in self.items if re.match(MOD + "fish_", i)} | {"minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish"}
        for dish in js_const(data / "recipes_kitchen.js", "DISHES"):
            self.recipes.append((f"Küche {dish['id']}", [sorted(fish) if "fish" in n else n["items"] for n in dish["needs"]], [MOD + dish["id"]], []))
        for dish in js_const(data / "recipes_home.js", "HOME"):
            self.recipes.append((f"einfache Küche {dish['id']}", [n["items"] + (sorted(fish) if "fish" in n else []) for n in dish["needs"]], [dish["item"]], []))
        brews = js_const(data / "recipes_brewery.js", "BREWS")
        for brew in brews:
            must = f"{MOD}brew_must_{brew['id']}"
            self.recipes.append((f"Kessel {brew['id']}", [[n] for n in brew["needs"]] + [["minecraft:glass_bottle"]], [must], []))
            self.recipes.append((f"Gärfass {brew['id']}", [[must]], [brew["drink"]], []))
            self.recipes.append((f"Brennblase {brew['spirit']}", [[b["drink"] for b in brews if b["family"] == brew["family"]]], [brew["spirit"]], []))
        self.recipes.append(("Gärfass Essig", [[f"{MOD}brew_must_spoiled"]], [MOD + "vinegar"], []))
        self.recipes.append(("Kessel gepanscht", [["minecraft:glass_bottle"]], [f"{MOD}brew_must_spoiled"], []))
        for raw, smoked in js_const(data / "recipes_brewery.js", "SMOKED").items():
            self.recipes.append((f"Räucherkammer {raw}", [[raw]], [smoked], []))
        for piece, materials in js_const(data / "recipes_forge.js", "MATERIALS").items():
            self.recipes.append((f"Schmiede {piece}", [[piece], [o for m in materials for o in self.options(m)]], [piece], []))
        for name, block in self.blocks.items():                   # mit der Axt entrindet (blocks/hands.js)
            bare = name.replace(MOD, MOD + "stripped_")
            if "kingdomsatwar:trunk" in block.get("components", {}) and bare in self.blocks:
                self.recipes.append((f"Axt {name}", [[name]], [bare], []))
        berries = ["minecraft:sweet_berries", "minecraft:glow_berries", MOD + "grapes", MOD + "strawberries"]
        for pelt in ("fox_pelt", "silver_fox_pelt", "arctic_fox_pelt", "desert_fox_pelt"):      # craft/traps.js
            self.recipes.append((f"Kastenfalle {pelt}", [[MOD + "animal_trap"], berries], [MOD + pelt], []))
        for pattern in js_const(data / "recipes_glass.js", "PATTERNS"):
            name = "stained_window" if pattern["id"] == "rose" else f"window_{pattern['id']}"
            self.recipes.append((f"Glasbläser {pattern['id']}", [["minecraft:glass_pane", MOD + "leaded_glass_pane"], [f"minecraft:{pattern['ground']}_dye"], [f"minecraft:{pattern['figure']}_dye"]], [MOD + name], []))

    # ------------------------------------------------------------------------------------------ Herkunft
    def tables(self):
        """Beutetabellen: Datei -> Gegenstände darin (samt denen aus verschachtelten Tabellen)."""
        content, nested = {}, defaultdict(set)
        for file in (self.bp / "loot_tables").rglob("*.json"):
            path = file.relative_to(self.bp).as_posix()
            found = set()

            def walk(node):
                if isinstance(node, list):
                    for x in node:
                        walk(x)
                elif isinstance(node, dict):
                    if table := borrowed(node):
                        nested[path].add(f"loot_tables/{table}.json")
                    elif node.get("type") == "item" and "name" in node:
                        found.add(node["name"] if ":" in node["name"] else "minecraft:" + node["name"])
                    if node.get("type") == "loot_table" and "name" in node:
                        nested[path].add(node["name"])
                    for x in node.values():
                        walk(x)
            walk(load(file))
            content[path] = found
        for _ in range(6):
            for path, more in nested.items():
                for other in more:
                    content[path] |= content.get(other, set())
        self.nested = nested
        return content

    def world(self):
        """Blöcke, die in der Welt stehen: Bauwerke (Namen in der Palette), Features, Biome, Scripts, die sie setzen."""
        placed = defaultdict(set)
        name = re.compile(rb"kingdomsatwar:[a-z0-9_]+")
        self.structure_text = set()
        for file in (self.bp / "structures").rglob("*.mcstructure"):
            raw = file.read_bytes()
            where = file.stem
            for found in set(name.findall(raw)):
                placed[found.decode()].add("Bauwerk " + re.sub(r"[_\d]+$", "", where))
            self.structure_text |= {t.decode() for t in set(re.findall(rb"loot_tables/[\w/.-]+", raw))}
        for folder in ("features", "biomes"):
            for file in (self.bp / folder).glob("*.json"):
                for found in set(re.findall(r"kingdomsatwar:[a-z0-9_]+", file.read_text(encoding="utf-8"))):
                    placed[found].add(f"{folder[:-1]} {file.stem}")
        for path, text in self.scripts.items():
            if path.startswith("scripts/tests/"):
                continue
            if LANDS.match(path):
                for found in re.findall(r"[\"'`](?:kingdomsatwar:)?([a-z0-9_]+)[\"'`|]", text):
                    placed[MOD + found].add("Land " + path[8:])
            if path.startswith("scripts/data/"):                # erzeugte Tabellen nennen vieles, setzen und geben aber nichts
                continue
            for line in text.splitlines():
                if SETS.search(line):
                    for found in re.findall(r"kingdomsatwar:[a-z0-9_]+", line):
                        placed[found].add("Script " + path[8:])
        return {b: w for b, w in placed.items() if b in self.blocks}

    def gather(self):
        tables = self.tables()
        placed = self.world()
        for block, where in placed.items():
            loot = {c["minecraft:loot"] for c in [self.blocks[block].get("components", {}), *(p.get("components", {}) for p in self.blocks[block].get("permutations", []))] if "minecraft:loot" in c}
            origin = ("Welt", sorted(where)[0])
            if not loot:
                self.sources[block].add(origin)
            for table in loot:
                self.used.add(table)
                for item in tables.get(table, ()):
                    self.sources[item].add(("Welt", f"{block.split(':')[1]} ({sorted(where)[0]})"))
        for block in self.blocks:                               # gesetzte eigene Blöcke geben sich selbst wieder her – keine Quelle, aber ihre Tabelle ist benutzt
            for c in [self.blocks[block].get("components", {}), *(p.get("components", {}) for p in self.blocks[block].get("permutations", []))]:
                if "minecraft:loot" in c:
                    self.used.add(c["minecraft:loot"])
        texts = "\n".join(t for p, t in self.scripts.items() if not p.startswith("scripts/tests/"))
        # „chests/site/${kind}/${theme}_${depth}“: ein Pfad, den ein Script zusammensetzt, steht für alle Tabellen, die dazu passen
        built = {re.sub(r"\\\$\\\{[^}]*\\\}", r"[\\w./-]+", re.escape(p.removeprefix("loot_tables/").removesuffix(".json")))
                 for p in re.findall(r"[`\"']((?:loot_tables/)?(?:archaeology|chests|entities|equipment|gameplay|kaw|kingdomsatwar|riddle)/[^`\"'\s]*)[`\"']", texts)}
        composed = re.compile("|".join(sorted(built)) or "$^")
        entities = "\n".join(f.read_text(encoding="utf-8") for f in (self.bp / "entities").glob("*.json"))
        for path, items in tables.items():
            if path.startswith("loot_tables/blocks/"):
                continue
            short = path[len("loot_tables/"):-len(".json")]
            linked = path in self.structure_text or path in entities or composed.fullmatch(short) is not None
            if linked:
                self.used.add(path)
            for item in items:
                self.sources[item].add(("Beute" if linked else "Beute?", short))
        for more in self.nested.values():
            self.used |= more
        self.unused = sorted(p for p in tables if p not in self.used)
        for give, _, get, *_ in js_const(self.bp / "scripts/data/town_trades.js", "OFFERS"):
            if isinstance(get, list):
                self.sources[get[0]].add(("Handel", "Siedlung"))
        for path, text in self.scripts.items():
            if re.match(r"scripts/(tests/|admin/|\w+/admin\.js)", path):
                continue
            for line in text.splitlines():
                kind = "Geschenk" if GIVES.search(line) and not path.startswith("scripts/data/") else "erwähnt"
                for found in re.findall(r"kingdomsatwar:([a-z0-9_]+)", line):
                    if MOD + found in self.items or MOD + found in self.blocks:
                        self.sources[MOD + found].add((kind, path[8:]))

    def reach(self):
        """Alles, woran man kommt, und die Rezepte, die übrig bleiben."""
        good = {i for i, where in self.sources.items() if any(kind in ("Welt", "Beute", "Handel", "Geschenk") for kind, _ in where)}
        ready = lambda name: name in good or name[0] == "#" or name.startswith("minecraft:") and name not in NEVER
        left = list(self.recipes)
        while True:
            fresh = [r for r in left if all(any(map(ready, options)) for options in r[1])]
            gained = {x for r in fresh for x in r[2] + r[3]} - good
            left = [r for r in left if r not in fresh]
            if not gained:
                return good, left
            good |= gained


def main():
    args = sys.argv[1:]
    pack = Pack(args[0])
    pack.crafting()
    pack.machines()
    bad = 0
    for name, parts, results, more in pack.recipes:
        lost = [o for options in parts for o in options if o[0] != "#" and not pack.exists(o)] + [r for r in results + more if r and not pack.exists(r)]
        if not results or lost or any(not options for options in parts):
            bad += 1
            print(f"FEHLT  {name}: {', '.join(dict.fromkeys(lost)) or 'ohne Zutat oder Ergebnis'}")
    pack.gather()
    good, left = pack.reach()
    for name, parts, results, _ in left:
        lost = [" | ".join(options[:3]) + (" …" if len(options) > 3 else "") for options in parts if not any(o in good or o[0] == "#" or o.startswith("minecraft:") and o not in NEVER for o in options)]
        bad += 1
        print(f"UNERREICHBAR  {name}: {', '.join(dict.fromkeys(lost))}")
    if "--woher" in args:
        for name in args[args.index("--woher") + 1].split(","):
            name = name if ":" in name else MOD + name
            print(name, sorted(pack.sources.get(name, ())), "Rezept:", [r[0] for r in pack.recipes if name in r[2] + r[3]][:6])
    if "--ungenutzt" in args:
        print("Tabellen ohne Verweis:", len(pack.unused), *pack.unused[:200], sep="\n  ")
    print(f"{len(pack.recipes)} Rezepte geprüft, {bad} mit Fehlern; {len(good)} eigene Dinge erreichbar.")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
