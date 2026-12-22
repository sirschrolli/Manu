"""Fortschritte: macht aus den rund 2.300 Fortschritten der Java-Mod kompakte Daten für `scripts/progress/` (`scripts/data/progress.js`) und
ihre Texte. Aussehen, Gruppen und Texte stehen im erzeugten JSON; was man tun muss, sagen dort nur die älteren Reiter – für die acht großen
Verzeichnisse (`advancement/*Tab.java`) liest javatable.py es aus dem Quelltext.

Je Fortschritt eine Zeile `name|Rahmen|Bild|Ziel|Titel|Beschreibung`, je Reiter die Gruppen in ihrer Reihenfolge. Ein Ziel ist ein Buchstabe
und seine Werte (Kennungen ohne `kingdomsatwar:`, bei Minecraft mit `~`): klein = eines davon genügt, groß = alle nötig.
  s gesehen   k/K besiegt   t/T gezähmt   b gezüchtet   r geritten   h/H besessen   w getragen   u/U gegessen, getrunken   m abgebaut
  p/P Bauwerk betreten   l Landschaft oder Welt betreten   x verzaubert   n Zahl erreicht (progress/meters.js)
  f wird gemeldet (`emit("feat", { player, id: "reiter/name" })`)   F dasselbe in Schritten   g ganze Gruppe   c ganzer Reiter   a von Anfang an"""
from __future__ import annotations

import json
import re

from . import vanilla
from .common import BEDROCK, MOD
from .itemmodel import ItemModels, save
from .javatable import Call, Name, New
from .story import entity_id, java, places

ICONS = json.loads((BEDROCK / "tools/kaw/progress_icons.json").read_text(encoding="utf-8"))
OLD = ("adventure", "kingdoms", "bosses", "dragons", "hero", "worlds")
#: Reihenfolge der Reiter und die Quelltexte der großen Verzeichnisse
NEW = {"bestiary": "BestiaryTab", "hunt": "HuntTab", "explorer": "ExplorerTab", "armoury": "ArmouryTab", "kitchen": "KitchenTab", "angler": "AnglerTab",
       "settlement": "SettlementTab", "milestones": "MilestoneTab"}
FRAMES = {"task": "", "goal": "g", "challenge": "c"}
OWN = "advancements.kingdomsatwar."
#: Landschaften, die in Bedrock anders heißen
BIOMES = {"old_growth_birch_forest": "birch_forest_mutated", "dark_forest": "roofed_forest", "sparse_jungle": "jungle_edge", "swamp": "swampland", "mushroom_fields": "mushroom_island",
          "old_growth_pine_taiga": "mega_taiga", "old_growth_spruce_taiga": "redwood_taiga_mutated", "snowy_taiga": "cold_taiga", "snowy_plains": "ice_plains",
          "ice_spikes": "ice_plains_spikes", "windswept_hills": "extreme_hills", "windswept_gravelly_hills": "extreme_hills_mutated", "windswept_forest": "extreme_hills_plus_trees",
          "badlands": "mesa", "eroded_badlands": "mesa_bryce", "wooded_badlands": "mesa_plateau_stone", "snowy_beach": "cold_beach", "nether_wastes": "hell",
          "soul_sand_valley": "soulsand_valley"}
#: Namen der Landschaften von Minecraft (Bedrock nennt sie nirgends): deutsch, englisch
BIOME_NAMES = {
    "plains": ("Ebene", "Plains"), "sunflower_plains": ("Sonnenblumenebene", "Sunflower Plains"), "meadow": ("Bergwiese", "Meadow"), "cherry_grove": ("Kirschhain", "Cherry Grove"),
    "flower_forest": ("Blumenwald", "Flower Forest"), "forest": ("Wald", "Forest"), "birch_forest": ("Birkenwald", "Birch Forest"),
    "old_growth_birch_forest": ("Alter Birkenwald", "Old Growth Birch Forest"), "dappled_forest": ("Lichter Wald", "Dappled Forest"), "dark_forest": ("Dunkler Wald", "Dark Forest"),
    "pale_garden": ("Blasser Garten", "Pale Garden"), "jungle": ("Dschungel", "Jungle"), "sparse_jungle": ("Lichter Dschungel", "Sparse Jungle"),
    "bamboo_jungle": ("Bambusdschungel", "Bamboo Jungle"), "savanna": ("Savanne", "Savanna"), "swamp": ("Sumpf", "Swamp"), "mangrove_swamp": ("Mangrovensumpf", "Mangrove Swamp"),
    "mushroom_fields": ("Pilzland", "Mushroom Fields"), "taiga": ("Taiga", "Taiga"), "old_growth_pine_taiga": ("Alte Kieferntaiga", "Old Growth Pine Taiga"),
    "old_growth_spruce_taiga": ("Alte Fichtentaiga", "Old Growth Spruce Taiga"), "snowy_taiga": ("Verschneite Taiga", "Snowy Taiga"), "snowy_plains": ("Verschneite Ebene", "Snowy Plains"),
    "ice_spikes": ("Eiszapfen", "Ice Spikes"), "grove": ("Verschneiter Hain", "Grove"), "snowy_slopes": ("Verschneite Hänge", "Snowy Slopes"), "jagged_peaks": ("Zerklüftete Gipfel", "Jagged Peaks"),
    "stony_peaks": ("Steinige Gipfel", "Stony Peaks"), "windswept_hills": ("Windige Hügel", "Windswept Hills"), "windswept_gravelly_hills": ("Windige Geröllhügel", "Windswept Gravelly Hills"),
    "windswept_forest": ("Windiger Bergwald", "Windswept Forest"), "desert": ("Wüste", "Desert"), "badlands": ("Tafelberge", "Badlands"),
    "eroded_badlands": ("Verwitterte Tafelberge", "Eroded Badlands"), "wooded_badlands": ("Bewaldete Tafelberge", "Wooded Badlands"), "river": ("Fluss", "River"),
    "frozen_river": ("Zugefrorener Fluss", "Frozen River"), "beach": ("Strand", "Beach"), "snowy_beach": ("Verschneiter Strand", "Snowy Beach"), "ocean": ("Ozean", "Ocean"),
    "deep_ocean": ("Tiefer Ozean", "Deep Ocean"), "warm_ocean": ("Warmer Ozean", "Warm Ocean"), "lukewarm_ocean": ("Lauwarmer Ozean", "Lukewarm Ocean"),
    "deep_lukewarm_ocean": ("Tiefer lauwarmer Ozean", "Deep Lukewarm Ocean"), "cold_ocean": ("Kalter Ozean", "Cold Ocean"), "deep_cold_ocean": ("Tiefer kalter Ozean", "Deep Cold Ocean"),
    "frozen_ocean": ("Vereister Ozean", "Frozen Ocean"), "deep_frozen_ocean": ("Tiefer vereister Ozean", "Deep Frozen Ocean"), "lush_caves": ("Üppige Höhlen", "Lush Caves"),
    "dripstone_caves": ("Tropfsteinhöhlen", "Dripstone Caves"), "sulfur_caves": ("Schwefelhöhlen", "Sulfur Caves"), "deep_dark": ("Tiefes Dunkel", "Deep Dark"),
    "nether_wastes": ("Netherwüste", "Nether Wastes"), "crimson_forest": ("Karmesinwald", "Crimson Forest"), "warped_forest": ("Wirrwald", "Warped Forest"),
    "soul_sand_valley": ("Seelensandtal", "Soul Sand Valley"), "basalt_deltas": ("Basaltdelta", "Basalt Deltas"), "the_end": ("Das Ende", "The End"),
    "end_highlands": ("Hochland des Endes", "End Highlands"), "end_midlands": ("Mittelland des Endes", "End Midlands"), "end_barrens": ("Kargland des Endes", "End Barrens"),
    "small_end_islands": ("Kleine Inseln des Endes", "Small End Islands")}
#: Blöcke, deren Bild nur aus Teilen von Minecraft besteht: Ein ähnliches steht dafür
INSTEAD = {"smithing_anvil": "anvil", "wagon_wheel": "barrel", "border_stone": "mossy_cobblestone"}
#: Zahlen, die schon unter diesem Namen in progress/meters.js stehen, aber in Java anders heißen
TIERS = {"camp": 1, "hamlet": 2, "village": 3, "market_town": 4, "city": 5}
RANKS = {"adept": 2, "mage": 3, "magister": 4, "archmage": 5, "aetherlord": 6}


def short(identifier: str) -> str:
    """`kingdomsatwar:salt` -> salt, `minecraft:apple` -> ~apple."""
    space, _, name = identifier.rpartition(":")
    return name if space == MOD else "~" + name


def item(java_id: str) -> str:
    return short(vanilla.name(java_id))


def natural(name: str) -> list:
    return [int(p) if p.isdigit() else p for p in re.split(r"(\d+)", name)]


class Pictures:
    """Das Bild zu einem Gegenstand oder Block, wie es ein Menü braucht: ein Pfad unter textures/."""

    def __init__(self, ctx):
        self.ctx, self.models, self.found = ctx, ItemModels(ctx), {}
        self.list = []
        file = ctx.rp / "textures/item_texture.json"
        self.atlas = {**(json.loads(file.read_text(encoding="utf-8"))["texture_data"] if file.exists() else {}), **ctx.item_textures}

    def path(self, java_id: str) -> str:
        space, name = java_id.split(":")
        if space == "minecraft":
            return ICONS[name]
        if name in INSTEAD:
            return ICONS[INSTEAD[name]]
        flat = self.ctx.rp / f"textures/kaw/item/{name}.png"
        if flat.exists():
            return f"kaw/item/{name}"
        file = self.ctx.bp / f"items/{name}.json"
        if file.exists():
            icon = json.loads(file.read_text(encoding="utf-8"))["minecraft:item"]["components"].get("minecraft:icon")
            key = icon["textures"]["default"] if isinstance(icon, dict) else icon
            if key in self.atlas:
                return self.atlas[key]["textures"].removeprefix("textures/")
        if (self.ctx.rp / f"textures/kaw/item/{name}_icon.png").exists():
            return f"kaw/item/{name}_icon"
        return self.block(name)

    def block(self, name: str) -> str:
        """Blöcke mit eigenem Modell zeichnet der Umwandler wie im Inventar, von Würfeln nimmt er eine Seite."""
        ref = self.models.pick(self.models.definition(name), "gui")[0][0]
        model = self.models.model(ref)
        if model["elements"]:
            try:
                return (self.models.icon(name) or "").removeprefix("textures/")
            except FileNotFoundError:
                pass          # ein Teil trägt ein Bild von Minecraft: dann nur eine Seite
        textures = model["textures"]
        found = []
        for side in ("front", "all", "side", "north", "texture", "cross", "end", "top", *textures):
            ref = textures.get(side)
            while isinstance(ref, str) and ref.startswith("#"):
                ref = textures.get(ref[1:])
            if isinstance(ref, str) and ref.startswith(f"{MOD}:"):
                found.append(ref)
        if found:
            # Erze: unten das Gestein, darüber die durchsichtigen Adern
            layers = sorted((self.models.texture(ref) for ref in dict.fromkeys(found)), key=lambda t: t.getextrema()[3][0] < 255)
            image = layers[0].copy()
            for layer in layers[1:]:
                if layer.size == image.size and layer.getextrema()[3][0] < 255:
                    image.alpha_composite(layer)
            save(image, self.ctx.rp / f"textures/kaw/item/{name}_icon.png")
            return f"kaw/item/{name}_icon"
        self.ctx.warn(f"Fortschritte: kein Bild für {name}")
        return "kaw/item/chronicle"

    def __call__(self, java_id: str) -> str:
        if java_id not in self.found:
            path = self.path(java_id)
            if path not in self.list:
                self.list.append(path)
            self.found[java_id] = self.list.index(path)
        return str(self.found[java_id])


# ---------------------------------------------------------------------------------------------------------------- Texte
def argument(ctx, value) -> str:
    """Ein eingesetzter Name: e: Wesen, i: Gegenstand oder Block, b: Landschaft, w: wo, t: anderer Text, sonst eine Zahl."""
    if not isinstance(value, dict):
        return str(value)
    key = value["translate"]
    kind, space, rest = key.split(".", 2)
    if kind == "advancements":
        return "w:" + rest.removeprefix("where.")
    if kind == "entity":
        return "e:" + short(entity_id(f"{space}:{rest}"))
    if kind in ("item", "block"):
        return "i:" + item(f"{space}:{rest}")
    if kind == "biome":
        return "b:" + rest
    if key not in ctx.lang["de_DE"]:
        ctx.text_from(key, key)
    return "t:" + key


def words(ctx, tab: str, name: str, part: str, node: dict) -> str:
    """Leer: ein eigener Text (`kaw.a.<reiter>/<name>`); sonst „muster arg arg …“."""
    own = f"{OWN}{tab}.{name}.{part}"
    key = node["translate"]
    if key == own:
        ctx.text_from(f"kaw.a.{tab}/{name}" + (".d" if part == "description" else ""), key)
        return ""
    pattern = key.removeprefix(OWN)
    if f"kaw.a.{pattern}" not in ctx.lang["de_DE"]:
        ctx.text_from(f"kaw.a.{pattern}", key)
    return " ".join([pattern, *(argument(ctx, value) for value in node.get("with", []))])


# ---------------------------------------------------------------------------------------------------------------- Ziele
def things(node, key: str, inside=False) -> list:
    """Alle Kennungen unter `key` in einer Bedingung (auch mit Namensraum davor, auch in Listen)."""
    if isinstance(node, str):
        return [node] if inside else []
    if isinstance(node, list):
        return [v for part in node for v in things(part, key, inside)]
    if isinstance(node, dict):
        return [v for k, part in node.items() for v in things(part, key, k.split(":")[-1] == key)]
    return []


def old_goal(ctx, path: str, data: dict) -> str:
    """Die älteren Reiter: Ihre Bedingungen stehen im JSON."""
    criteria, needed = data["criteria"], data["requirements"]
    either = len(needed) == 1 and len(needed[0]) > 1
    if not either and any(len(group) > 1 for group in needed):
        ctx.warn(f"Fortschritt {path}: gemischte Bedingungen")
    kinds = {c["trigger"].split(":")[1] for c in criteria.values()}
    if kinds == {"tick"}:
        return "a"
    if kinds == {"impossible"}:
        return "f" if len(criteria) == 1 or either else "F:" + ",".join(criteria)
    letter, key, turn = {"player_killed_entity": ("k", "entity_type", lambda v: short(entity_id(v))), "tame_animal": ("t", "entity_type", lambda v: short(entity_id(v))),
                         "bred_animals": ("b", "entity_type", lambda v: short(entity_id(v))), "started_riding": ("r", "entity_type", lambda v: short(entity_id(v))),
                         "inventory_changed": ("h", "items", item), "consume_item": ("u", "items", item), "location": ("p", "structures", lambda v: v.split(":")[1]),
                         "changed_dimension": ("l", "to", lambda v: v.split(":")[1]), "fishing_rod_hooked": ("n", None, None)}[next(iter(kinds))]
    if len(kinds) > 1:
        ctx.warn(f"Fortschritt {path}: verschiedene Bedingungen {kinds}")
    if key is None:
        return "n:fish_total:1"
    values = []
    if letter == "p" and not things([c["conditions"] for c in criteria.values()], key):
        letter, key = "l", "biomes"
    for criterion in criteria.values():
        got = things(criterion.get("conditions", {}), key)
        if not got:
            ctx.warn(f"Fortschritt {path}: Bedingung ohne Wert {criterion}")
        values += [turn(v) for v in got]
    return (letter if either or len(values) == 1 else letter.upper()) + ":" + ",".join(dict.fromkeys(values))


def meter(value) -> str:
    """Der Name einer Zahl: `Meters.WALKED` -> walked, `Meter.tally("kingdoms/forge")` -> t:kingdoms/forge, `Meter.stat(Stats.JUMP)` -> jump."""
    if isinstance(value, Name):
        return value.last.lower()
    if value.name == "tally":
        return "#" + value.args[0]
    if value.name == "stat":
        return value.args[0].last.lower()
    if value.name in ("blocks", "stats"):
        return value.args[0]
    raise ValueError(f"unbekannte Zahl {value}")


def goal_of(value) -> str | None:
    """Ein `new Goal.X(…)` aus dem Quelltext."""
    names = lambda call: [own_or_vanilla(n) for n in call.args[0].split()]
    if isinstance(value, Name) and value.last == "GRANTED":
        return "f"
    if not isinstance(value, New):
        return None
    kind, args = value.type.split(".")[-1], value.args
    if kind == "Reach":
        return f"n:{meter(args[0])}:{args[1]}"
    if kind == "Holds":
        return "h:" + ",".join(item(n) for n in names(args[0]))
    if kind == "Uses":
        return f"u:{item(own_or_vanilla(args[0].args[0]))}"
    if kind == "Kills":
        return "k:" + ",".join(short(entity_id(n)) for n in args[0].args[0].split()) + (f":{args[1]}" if args[1] != 1 else "")
    if kind == "Granted":
        return "f"
    return None


KNOWN: set = set()


def own_or_vanilla(name: str) -> str:
    """Wie `Make.id`: Gemeint ist die Mod, und wenn sie nichts so Benanntes hat, Minecraft."""
    return name if ":" in name else f"{MOD}:{name}" if name in KNOWN else f"minecraft:{name}"


def source_goals(ctx, tab: str) -> dict:
    """Was nur im Quelltext steht: Zahlen (`reach`, `once`, `first`), Rüstungssätze und ausdrücklich genannte Ziele."""
    source = java(ctx, f"advancement/{NEW[tab]}.java")
    goals = {}

    def visit(call: Call) -> None:
        a = call.args
        if call.name == "reach":
            code = meter(a[3])
            rows = a[6:]
            for amount in rows[::3]:
                goals[f"{a[1]}_{amount}"] = f"n:{code}:{amount}"
        elif call.name == "once":
            goals[a[1]] = f"n:{meter(a[3])}:1"
        elif call.name == "first":
            goals[a[1]] = f"n:{a[3].last.lower()}:1"
        elif call.name == "suit":
            pieces = a[2] if isinstance(a[2], str) else " ".join(f"{a[2].args[0]}_{p}" for p in ("helmet", "chestplate", "leggings", "boots"))
            goals[f"suit_{a[1]}"] = "w:" + ",".join(item(own_or_vanilla(p)) for p in pieces.split())
        elif call.name in ("task", "goal", "challenge", "add") and a and isinstance(a[0], str):
            for value in a[1:]:
                found = goal_of(value)
                if found:
                    goals[a[0]] = found
                    break

    for method in re.findall(r"private static void (\w+)\(Tab tab\)", source.text):
        for _, expression in source.statements(method, "Tab tab"):
            if isinstance(expression, Call):
                visit(expression)
    return goals


def new_goal(ctx, tab: str, name: str, data: dict, known: dict, sites: dict) -> str:
    """Die großen Verzeichnisse: Fast alles verraten Name und Text."""
    if name in known:
        return known[name]
    title = data["display"]["title"].get("with", [])
    thing = lambda: argument(ctx, title[0]).split(":", 1)[1]
    head, _, tail = name.partition("_")
    if tab == "angler" and head in ("chapter", "rarity"):
        kind, amount = tail.rsplit("_", 1)
        return f"n:fish_{head}/{kind}:{amount}"
    if head == "seen":
        return "s:" + thing()
    if head in ("kill", "hunter1", "hunter2", "hunter3"):
        amount = data["display"]["description"]["with"][0] if head != "kill" else 1
        return f"k:{thing()}" + (f":{amount}" if amount != 1 else "")
    if head in ("tame", "breed", "ride"):
        return {"tame": "t", "breed": "b", "ride": "r"}[head] + ":" + thing()
    if head in ("item", "harvest", "jewel"):
        return "h:" + thing()
    if head in ("taste", "dish"):
        return "u:" + thing()
    if head == "mine":
        base = thing()
        stones = [f"{p}{base.lstrip('~')}" for p in ("", "deepslate_", "deep_", "blackstone_")]
        blocks = [f"{MOD}:{b}" for b in stones if b in KNOWN] + [f"minecraft:{b}" for b in stones if b not in KNOWN and base.startswith("~")]
        return "m:" + ",".join(item(b) for b in blocks)
    if head == "place":
        return "p:" + sites[tail] if tail in sites else f"l:{tail}"
    if head in ("land", "arena"):
        biome = title[0]["translate"].split(".")[-1]
        return "l:" + ("~" + BIOMES.get(biome, biome) if title[0]["translate"].startswith("biome.minecraft") else biome)
    if head == "enchanted":
        return "x:" + tail
    number = {"tier": lambda: f"town_tier:{TIERS[tail]}", "build": lambda: f"building/{tail}:1", "citizen": lambda: f"profession/{tail}:1", "water": lambda: f"fish_habitat/{tail}:1",
              "chapter": lambda: f"chapter/{tail}:1", "branch": lambda: f"branch/{tail}:1", "spell": lambda: f"spell/{tail}:1", "staff": lambda: f"staff:{RANKS[tail]}"}.get(head)
    if number:
        return "n:" + number()
    if head == "soldier":
        return "f"
    ctx.warn(f"Fortschritt ohne Ziel: {tab}/{name}")
    return "f"


# ---------------------------------------------------------------------------------------------------------------- Reiter
def run(ctx) -> None:
    KNOWN.update(name.split(":")[-1] for name in [*ctx.items, *ctx.blocks])
    pictures = Pictures(ctx)
    sites = {place: structure for structure, place in places(ctx).items()}
    for biome, (de, en) in BIOME_NAMES.items():
        ctx.text(f"kaw.a.biome.{biome}", de, en)
    for key in ctx.java_lang["de_DE"]:
        if key.startswith(f"{OWN}where."):
            ctx.text_from("kaw.a.where." + key.removeprefix(f"{OWN}where."), key)
        elif key.startswith(f"biome.{MOD}."):
            ctx.text_from("kaw.a.biome." + key.split(".")[-1], key)
    tabs, count, kinds = [], 0, {}
    for tab in [*NEW, *OLD]:
        entries = {name.split("/")[-1]: data for name, data in ctx.data(f"advancement/{tab}").items() if "display" in data}
        known = source_goals(ctx, tab) if tab in NEW else {}
        order = re.findall(r'tab\.group\("(\w+)"', java(ctx, f"advancement/{NEW[tab]}.java").text) if tab in NEW else []
        parent = {name: data.get("parent", "").split("/")[-1] for name, data in entries.items()}
        children = {}
        for name in sorted(entries, key=natural):
            children.setdefault(parent[name], []).append(name)

        def row(name: str) -> str:
            nonlocal count
            data = entries[name]
            display = data["display"]
            if name == "root":
                goal = "a"
            elif tab in NEW and name == "complete":
                goal = "c"
            elif name in order:
                goal = "g"
            else:
                goal = new_goal(ctx, tab, name, data, known, sites) if tab in NEW else old_goal(ctx, f"{tab}/{name}", data)
            kinds[goal[0]] = kinds.get(goal[0], 0) + 1
            count += 1
            flags = FRAMES[display.get("frame", "task")] + ("h" if display.get("hidden") else "")
            return "|".join([name, flags, pictures(display["icon"]["id"]), goal, words(ctx, tab, name, "title", display["title"]), words(ctx, tab, name, "description", display["description"])])

        def branch(name: str) -> list:
            """Ein Fortschritt und alles, was daran hängt, in der Reihenfolge des Baums."""
            return [name] + [n for child in children.get(name, []) for n in branch(child)]

        groups = []
        if tab in NEW:
            for head in order:
                groups.append([row(n) for n in branch(head)])
            loose = [n for n in entries if n not in ("root", "complete") and not any(row_.startswith(n + "|") for g in groups for row_ in g)]
            if loose:
                ctx.warn(f"Fortschritte ohne Gruppe: {tab} {loose[:6]}")
            groups.append([row(n) for n in ("root", "complete")])
        else:
            groups.append([row(n) for n in branch("root")])
        listed = sum(map(len, groups))
        if listed != len(entries):
            ctx.warn(f"Fortschritte: {tab} hat {len(entries)}, in Gruppen {listed}")
        icon = groups[-1 if tab in NEW else 0][0].split("|")[2]
        # Gruppen, die nur mit anderen Spielern gehen, zählen nicht für den ganzen Reiter
        tabs.append({"id": tab, "icon": int(icon), "alone": [g for g in order if g != "together"], "rows": ["\n".join(g) for g in groups]})
    data = {"tabs": tabs, "icons": pictures.list}
    text = "// Umgewandelt aus der Java-Mod (tools/kaw/progress.py) – nicht von Hand ändern.\nexport const PROGRESS = " + json.dumps(data, ensure_ascii=False, separators=(",", ":")) + ";\n"
    ctx.write("bp", "scripts/data/progress.js", text)
    ctx.report(f"{count} Fortschritte in {len(tabs)} Reitern, {len(text) // 1024} KB; Ziele: " + " ".join(f"{k}{v}" for k, v in sorted(kinds.items(), key=lambda e: -e[1])))
