"""Ist jeder Fortschritt zu schaffen? erreichbar.py ZIEL [--java ORDNER] [--weich]

Geht alle rund 2.300 Fortschritte eines gebauten Pakets durch und fragt bei jedem: Gibt es, was er verlangt, kommt man daran, und sagt es jemand an?
  Wesen (gesehen, besiegt, gezähmt, gezüchtet, geritten): Es gibt sie, und etwas bringt sie in die Welt
  Gegenstände (besessen, getragen, gegessen, gebraucht): Es gibt sie, und ein Rezept, eine Beute, ein Händler oder ein Script gibt sie her
  Blöcke, Bauwerke, Landschaften, Verzauberungen: Es gibt sie
  Kunststücke (`emit("feat", …)`, auch die Schritte), Zähler („#kingdoms/forge“, „walked“) und fremde Zahlen („fish_habitat/lava“): Ein Script meldet sie
Mit --java steht hinter jedem fehlenden Kunststück, wo die Java-Mod es verleiht. --weich nennt auch die Gegenstände, die nur ein Script erwähnt (dort lohnt ein
zweiter Blick). Endet mit 1, wenn etwas fehlt. Ob das Verzeichnis auf jedes Ereignis wirklich anspringt, prüft auf dem Server die Probe „Fortschritte: alle“."""
from __future__ import annotations

import argparse
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import check  # noqa: E402

MOD = "kingdomsatwar"
WORDS = {"s": "gesehen", "k": "besiegt", "t": "gezähmt", "b": "gezüchtet", "r": "geritten", "h": "besessen", "w": "getragen", "u": "verbraucht", "m": "abgebaut", "p": "Bauwerk", "l": "Landschaft",
         "x": "verzaubert", "n": "Zahl", "f": "Kunststück"}


def full(short: str) -> str:
    return f"minecraft:{short[1:]}" if short.startswith("~") else f"{MOD}:{short}"


def names(node):
    """Alle Kennungen in einem Rezeptergebnis oder einer Beutetabelle."""
    if isinstance(node, dict):
        for key in ("item", "name"):
            if isinstance(node.get(key), str):
                yield node[key].split("|")[0]
        for value in node.values():
            yield from names(value)
    elif isinstance(node, list):
        for value in node:
            yield from names(value)
    elif isinstance(node, str):
        yield node.split("|")[0]


def template(text: str) -> re.Pattern:
    """Eine Vorlage aus dem Script (`dungeon/${name}`) als Muster."""
    out, i = "", 0
    while i < len(text):
        if text.startswith("${", i):
            depth, i = 1, i + 2
            while depth and i < len(text):
                depth += (text[i] == "{") - (text[i] == "}")
                i += 1
            out += "[^/]+"
        else:
            out += re.escape(text[i])
            i += 1
    return re.compile(f"^{out}$")


class Package:
    def __init__(self, root: Path):
        self.bp = root / "bp"
        self.scripts = {str(f.relative_to(self.bp / "scripts")): f.read_text("utf-8") for f in sorted((self.bp / "scripts").rglob("*.js")) if "tests" not in f.parts}
        text = self.scripts.pop("data/progress.js")
        self.rows = []
        for tab in json.loads(text[text.index("{"):text.rindex("}") + 1])["tabs"]:
            for group in tab["rows"]:
                for row in group.split("\n"):
                    name, _, _, goal, *_ = row.split("|")
                    self.rows.append((f"{tab['id']}/{name}", goal))
        #: nur Programme (die Tabellen in data/ nennen jede Kennung, auch wenn niemand sie braucht)
        self.code = "\n".join(text for name, text in self.scripts.items() if not name.startswith("data/") and "/generated/" not in name)
        self.tables = "\n".join(text for name, text in self.scripts.items() if name.startswith("data/") or "/generated/" in name)
        self.said = set(re.findall(r"""["'`]([\w#/:.]+)["'`]""", self.code))
        tabs = "|".join(sorted({name.split("/")[0] for name, _ in self.rows}))
        self.templates = [(t, template(t)) for t in set(re.findall(rf"`((?:{tabs})/[^`]*\$\{{[^`]*)`", self.code))]
        self.companions = "\n".join(text for name, text in self.scripts.items() if name.startswith("companions/") or 'emit("tamed"' in text)
        self.lists()

    def lists(self):
        samples = check.SAMPLES / "metadata/vanilladata_modules"
        self.vanilla = {kind: {entry["name"].split(":")[-1] for entry in json.loads((samples / f"mojang-{kind}.json").read_text("utf-8"))["data_items"]} for kind in ("items", "entities", "blocks", "biomes", "enchantments")}
        self.entities = {json.loads(f.read_text("utf-8"))["minecraft:entity"]["description"]["identifier"]: f for f in (self.bp / "entities").glob("**/*.json")}
        self.blocks = {json.loads(f.read_text("utf-8"))["minecraft:block"]["description"]["identifier"] for f in (self.bp / "blocks").glob("**/*.json")}
        self.items = {json.loads(f.read_text("utf-8"))["minecraft:item"]["description"]["identifier"] for f in (self.bp / "items").glob("**/*.json")} | self.blocks
        self.biomes = {json.loads(f.read_text("utf-8"))["minecraft:biome"]["description"]["identifier"].split(":")[-1] for f in (self.bp / "biomes").glob("**/*.json")}
        self.spawned = {json.loads(f.read_text("utf-8"))["minecraft:spawn_rules"]["description"]["identifier"] for f in (self.bp / "spawn_rules").glob("**/*.json")}
        self.made = set()
        for f in (self.bp / "recipes").glob("**/*.json"):
            for kind, body in json.loads(f.read_text("utf-8")).items():
                if kind != "format_version":
                    self.made |= set(names([body.get("result"), body.get("output")]))
        for f in (self.bp / "loot_tables").glob("**/*.json"):
            self.made |= {name for pool in json.loads(f.read_text("utf-8")).get("pools", []) for name in names(pool.get("entries", []))}
        # eigene Rezepte, Handel und Beute der Scripts: Tabellen, die nur Herstellbares nennen
        for name, text in self.scripts.items():
            if re.match(r"data/(recipes_\w+|loot|town_trades|town_goods|craft_nature)\.js", name):
                self.made |= {f"{MOD}:{word}" for word in re.findall(r"""["'`](\w+)["'`]""", text)} | set(re.findall(rf"{MOD}:\w+", text)) | {f"{MOD}:{word}" for word in re.findall(r"\b([a-z]\w+)(?=[:,|])", text)}

    # ------------------------------------------------------------------------------------------------ Was fehlt an diesem einen Wert? (None: nichts)
    def entity(self, kind: str, value: str):
        name = full(value)
        if value.startswith("~"):
            return None if value[1:] in self.vanilla["entities"] or name in self.entities else "Wesen gibt es nicht"
        if name not in self.entities:
            return "Wesen gibt es nicht"
        text = self.entities[name].read_text("utf-8")
        if kind == "r" and "minecraft:rideable" not in text:
            return "lässt sich nicht reiten"
        if kind == "b" and "minecraft:breedable" not in text:
            return "lässt sich nicht züchten"
        if kind == "t" and "minecraft:tame" not in text:
            return "?wird nur im Script zahm" if re.search(rf"\b{value}\b", self.companions) else "lässt sich nicht zähmen"
        if name in self.spawned or value in self.said or name in self.said or f'"{value}"' in self.tables or name in self.tables or re.search(rf"\b{value}\b", self.tables):
            return None
        return "nichts bringt es in die Welt"

    def item(self, value: str):
        name = full(value)
        if value.startswith("~"):
            return None if value[1:] in self.vanilla["items"] or value[1:] in self.vanilla["blocks"] else "Gegenstand gibt es nicht"
        if name not in self.items:
            return "Gegenstand gibt es nicht"
        if name in self.made:
            return None
        if value in self.said or name in self.said:
            return "?nur im Script genannt"
        return "?nur in Tabellen genannt" if re.search(rf"\b{value}\b", self.tables) else "nichts gibt ihn her"

    def block(self, value: str):
        name = full(value)
        return None if name in self.blocks or value.startswith("~") and value[1:] in self.vanilla["blocks"] else "Block gibt es nicht"

    def place(self, value: str):
        return None if re.search(rf"\b{value}\b", self.tables) or value in self.said else "Bauwerk gibt es nicht"

    def land(self, value: str):
        bare = value.lstrip("~").removeprefix("the_") if value == "the_nether" else value.lstrip("~")
        if bare in self.vanilla["biomes"] or bare in self.biomes or bare in self.said or f"minecraft:{bare}" in self.said or f"minecraft:{bare}" in self.code or re.search(rf"\b{bare}\b", self.tables):
            return None
        return "Landschaft gibt es nicht"

    def enchantment(self, value: str):
        return None if value in self.vanilla["enchantments"] or value in self.said or re.search(rf"\b{value}\b", self.tables) else "Verzauberung gibt es nicht"

    def feat(self, name: str, step: str | None = None):
        if name not in self.said and not any(pattern.match(name) and not text.startswith("adventure/${event}") for text, pattern in self.templates):
            return "niemand meldet es"
        if step and step not in self.said and not re.search(rf"\b{step}\b", self.tables):
            return f"Schritt {step} kommt nirgends vor"
        return None

    def meter(self, name: str):
        if name.startswith("#"):
            return self.feat(name[1:])
        # „fish_habitat/lava“ beantwortet jemand, der auf „fish_“ hört
        heads = [name[:i + 1] for i, c in enumerate(name) if c in "/_"]
        if name in self.said or any(f'"{head}"' in self.code for head in heads) or re.search(rf"\b{name}: ", self.code):
            return None
        return "niemand zählt es"

    def missing(self, entry: str, goal: str) -> str | None:
        kind, _, rest = goal.partition(":")
        low = kind.lower()
        if low in "gca":
            return None
        if low == "n":
            return self.meter(rest.rpartition(":")[0])
        values = rest.split(":")[0].split(",") if rest else []
        if low == "f":
            found = [self.feat(entry, step) for step in values or [None]]
        else:
            ask = {"s": self.entity, "k": self.entity, "t": self.entity, "b": self.entity, "r": self.entity}.get(low)
            found = [ask(low, value) for value in values] if ask else [{"h": self.item, "w": self.item, "u": self.item, "m": self.block, "p": self.place, "l": self.land, "x": self.enchantment}[low](value) for value in values]
        bad = [f"{value}: {reason}" if len(values) > 1 else reason for value, reason in zip(values or [""], found) if reason]
        # klein: eines genügt; groß (und ein ganzer Rüstungssatz): alle
        every = kind.isupper() or low == "w"
        return "; ".join(bad) if bad and (every or len(bad) == len(found)) else None


def grants(java: Path) -> dict:
    """Wo die Java-Mod ein Kunststück verleiht."""
    found = {}
    for f in sorted((java / "src/main/java").rglob("*.java")):
        if "gametest" in f.parts or "dev" in f.parts:
            continue
        for number, line in enumerate(f.read_text("utf-8", "replace").split("\n"), 1):
            for name in re.findall(r'"((?:adventure|kingdoms|settlement|bosses|dragons|hero|worlds|hunt|explorer|fishing|group|war|armoury|kitchen|angler|milestones)/[\w/]+)"', line):
                if "grant" in line or "add(" in line:
                    found.setdefault(name, f"{f.name}:{number}")
    return found


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("ziel", type=Path)
    parser.add_argument("--java", type=Path)
    parser.add_argument("--weich", action="store_true")
    args = parser.parse_args()
    package = Package(args.ziel)
    java = grants(args.java) if args.java else {}
    hard, soft = defaultdict(list), defaultdict(list)
    for name, goal in package.rows:
        reason = package.missing(name, goal)
        if not reason:
            continue
        kind = WORDS.get(goal[0].lower(), goal[0])
        weak = all(part.split(": ")[-1].startswith("?") for part in reason.split("; "))
        (soft if weak else hard)[kind].append((name, goal, reason.replace("?", "")))
    count = sum(map(len, hard.values()))
    print(f"{len(package.rows)} Fortschritte, {count} nicht zu schaffen, {sum(map(len, soft.values()))} unsicher")
    for title, groups in (("fehlt", hard), ("unsicher", soft if args.weich else {})):
        for kind, entries in groups.items():
            for name, goal, reason in entries:
                base = goal[3:].rpartition(":")[0] if goal.startswith("n:#") else name
                where = f"   (Java: {java[base]})" if base in java else ""
                print(f"  {title} {kind:10} {name:40} {goal[:70]:70} {reason[:120]}{where}")
    return 1 if count else 0


if __name__ == "__main__":
    sys.exit(main())
