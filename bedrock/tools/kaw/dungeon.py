"""Dungeons: Grundriss, Bauformen und Einrichtung aus der Java-Mod als JavaScript, die Tabelle der Blöcke dazu, die acht Welten.

Was nur rechnet und Blöcke setzt (zehntausend Zeilen), übersetzt javajs.py bei jedem Bau neu – so bleibt der Bedrock-Dungeon derselbe wie in Java. Was
darin geschieht (Fallen, Flüche, Karten, Beute …), steht von Hand geschrieben in bp/scripts/dungeon."""
from __future__ import annotations

import itertools
import json
import re

from . import javajs, vanillastates
from .arenas import world
from .blocks import bedrock_state
from .common import BEDROCK, MOD, ROOT
from .javaparse import T
from .mcstructure import Structure
from .structures import block_entity

STEP = 55
JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar"

#: Alle Klassen, die der Übersetzer kennen muss; was davon herauskommt, steht in MODULES
SOURCES = ("DungeonShape", "DungeonForms", "DungeonTheme", "DungeonPlan", "DungeonRealm", "DungeonStyle", "DungeonBuilder", "DungeonFormBuilder", "DungeonFurnisher", "DungeonTraps",
           "DungeonBane", "DungeonChampions", "DungeonMastery", "DungeonHaunts", "DungeonCurses")
MODULES = {
    "plan": (("DungeonShape", "DungeonForms", "DungeonPlan", "DungeonRealm"), ('import * as J from "../java.js";', 'import { DungeonTheme } from "../theme.js";')),
    "bane": (("DungeonBane",), ('import * as J from "../java.js";', 'import { DungeonTheme } from "../theme.js";')),
    "rooms": (("DungeonStyle", "DungeonTraps", "DungeonFormBuilder", "DungeonFurnisher", "DungeonBuilder"), (
        'import * as J from "../java.js";', 'import { DungeonTheme } from "../theme.js";', 'import { B, M } from "./blocks.js";', 'import { DungeonBane } from "./bane.js";',
        'import { DungeonForms, DungeonForms_Form, DungeonPlan, DungeonPlan_GateSpot, DungeonPlan_Kind, DungeonPlan_Link, DungeonPlan_Room, DungeonRealm, DungeonShape } from "./plan.js";',
        'import { DungeonChampions } from "../champions.js";', 'import { DungeonCurses, DungeonHaunts } from "../tags.js";')),
}
#: Methoden, die im Spiel etwas tun statt nur zu rechnen: Sie sind in bp/scripts/dungeon neu geschrieben
SKIP = {
    "DungeonForms_Form": {"byId"}, "DungeonShape": {"displayName"}, "DungeonRealm": {"is"}, "DungeonPlan": {"describe", "CACHE", "of", "create"},
    "DungeonBuilder": {"buildFloor", "loadChunks", "chunks", "build", "next", "populate"}, "DungeonFurnisher": {"armor", "strengthen$"},
    "DungeonTraps": {"trap", "immune", "impale", "fire", "vent", "layoutOf", "trapsNear", "mark", "onServerTick", "run", "crumbleTick", "onServerStopping", "putBack", "crumbleLater", "of", "reset",
                     "LAYOUTS", "VOLLEY", "CRUMBLING", "RIDER"},
}
ONLY = {"DungeonBane": {"<init>", "curse", "group", "id", "byId", "ready", "roll", "fits", "shiftable", "shifting", "rollExtra", "clashes", "pair", "ids", "parse"}}
#: Fertiges JavaScript an Stelle einer Methode: Bauhelfer und Wesen stellt die Welt (`level`), siehe bp/scripts/dungeon/site.js
REPLACE = {
    "DungeonBane.ids": 'ids(banes) { return banes.map(bane => bane.id()).join(","); }',
    "DungeonBane.parse": 'parse(ids) { return [...new Set((ids ?? "").split(",").map(id => DungeonBane.byId(id.trim())).filter(bane => bane))]; }',
    "DungeonBuilder.builderFor": "builderFor(room) { return this.level.builder(this, room); }",
    "DungeonFurnisher.create": "create(type, x, y, z, yaw) { return this.d.level.mob(this.d, type, this.b.world(x, y, z), yaw); }",
    "DungeonFurnisher.goblin": """goblin(room) {
    const spot = this.goblinSpot(room), y0 = DungeonBuilder.y0(room);
    const dx = room.i0 * DungeonRealm.CELL + DungeonRealm.CELL / 2 - spot[0], dz = room.j0 * DungeonRealm.CELL + DungeonRealm.CELL / 2 - spot[1];
    this.b.spawn(this.d.level.trader(this.d, this.b.world(spot[0], y0, spot[1]), -Math.atan2(dx, dz) * 180 / Math.PI, room));
  }""",
}
#: Was hier besser ist als in der Vorlage (Klasse, bisher, jetzt). Beides verbraucht keinen Zufall und ändert am Grundriss nichts: Ein Raum, der schon steht, bleibt, wie er ist.
BETTER = (
    # Über der viertletzten Stufe der Wendeltreppe lag schon die Plattform: Wer hinaufging, stieß mit dem Kopf an (um einen Zehntelblock) und kam nur geduckt an die Truhe
    ("DungeonFormBuilder", "for (int k = steps - 3; k < steps; k++)", "for (int k = steps - 4; k < steps; k++)"),
    # Ebenso an der Treppe des Bergfrieds, über deren sechster Stufe die Galerie begann
    ("DungeonFormBuilder", "for (int y = y0 + k + 1; y <= y0 + k + 2; y++)", "for (int y = y0 + k + 1; y <= y0 + k + 3; y++)"),
)
#: Was zu lange dauert für einen Schritt und darum zwischendurch abgibt
STEPS = ["DungeonPlan.floor", "DungeonBuilder.box"] + ["DungeonFormBuilder." + name for name in (
    "shell", "cave", "bridge", "court", "atrium", "keep", "gallery", "mezzanine", "tower", "crossVault", "barrelVault", "columns", "arcade", "sunken", "dais", "collapsed", "hallGalleries",
    "nave", "pillarRows")]
#: Wo der Name im Verzeichnis nicht die Kennung ist
NAMES = {"DungeonSpoils.LOCKED_CHEST": "dungeon_locked_chest"}

# ---------------------------------------------------------------------------------------------------------------------------------- Blöcke
FOUR = ("north", "south", "west", "east")
SIX = ("down", "up", *FOUR)
NO = ("false", "true")
YES = ("true", "false")
WATER = {"waterlogged": NO}
#: Eigenschaften der Blöcke von Minecraft, nach dem Namen (der gewöhnliche Wert zuerst). Die erste passende Zeile gilt.
PROPERTIES = [
    (r"_stairs$", {"facing": FOUR, "half": ("bottom", "top"), "shape": ("straight", "inner_left", "inner_right", "outer_left", "outer_right"), **WATER}),
    (r"_slab$", {"type": ("bottom", "top", "double"), **WATER}),
    (r"_wall_banner$", {"facing": FOUR}),
    (r"_wall_fan$", {"facing": FOUR, "waterlogged": YES}),
    (r"_coral_fan$|^conduit$", {"waterlogged": YES}),
    (r"wall_torch$", {"facing": FOUR}),
    (r"_wall$", {"up": YES, **{s: ("none", "low", "tall") for s in ("north", "east", "south", "west")}, **WATER}),
    (r"_fence$|_bars$|_pane$", {**{s: NO for s in ("north", "east", "south", "west")}, **WATER}),
    (r"_trapdoor$", {"facing": FOUR, "half": ("bottom", "top"), "open": NO, "powered": NO, **WATER}),
    (r"_door$", {"facing": FOUR, "half": ("lower", "upper"), "hinge": ("left", "right"), "open": NO, "powered": NO}),
    (r"_log$|_wood$|^basalt$|^polished_basalt$|^bone_block$|^hay_block$|^quartz_pillar$|^deepslate$", {"axis": ("y", "x", "z")}),
    (r"_chain$", {"axis": ("y", "x", "z"), **WATER}),
    (r"(?<!sea_)(?<!jack_o_)lantern$", {"hanging": NO, **WATER}),
    (r"^jack_o_lantern$", {"facing": FOUR}),
    (r"candle$", {"candles": ("1", "2", "3", "4"), "lit": NO, **WATER}),
    (r"campfire$", {"facing": FOUR, "lit": YES, "signal_fire": NO, **WATER}),
    (r"^chest$", {"facing": FOUR, "type": ("single", "left", "right"), **WATER}),
    (r"^barrel$", {"facing": ("north", "south", "west", "east", "up", "down"), "open": NO}),
    (r"_bed$", {"facing": FOUR, "part": ("foot", "head"), "occupied": NO}),
    (r"_skull$|_head$", {"rotation": tuple(str(i) for i in range(16)), "powered": NO}),
    (r"anvil$|^carved_pumpkin$|^stonecutter$|^loom$", {"facing": FOUR}),
    (r"^bell$", {"facing": FOUR, "attachment": ("floor", "ceiling", "single_wall", "double_wall"), "powered": NO}),
    (r"furnace$|^smoker$", {"facing": FOUR, "lit": NO}),
    (r"^brewing_stand$", {f"has_bottle_{i}": NO for i in range(3)}),
    (r"mushroom_block$|^mushroom_stem$", {s: YES for s in ("up", "down", "north", "east", "south", "west")}),
    (r"^chiseled_bookshelf$", {"facing": FOUR, **{f"slot_{i}_occupied": NO for i in range(6)}}),
    (r"^composter$", {"level": tuple(str(i) for i in range(9))}),
    (r"^decorated_pot$", {"facing": FOUR, "cracked": NO, **WATER}),
    (r"^grindstone$", {"facing": FOUR, "face": ("wall", "floor", "ceiling")}),
    (r"^hopper$", {"facing": ("down", *FOUR), "enabled": YES}),
    (r"^kelp$", {"age": tuple(str(i) for i in range(26))}),
    (r"^ladder$", {"facing": FOUR, **WATER}),
    (r"^lava$|^water$", {"level": ("0",)}),
    (r"^water_cauldron$", {"level": ("1", "2", "3")}),
    (r"^lectern$", {"facing": FOUR, "powered": NO, "has_book": NO}),
    (r"^lever$", {"facing": FOUR, "face": ("wall", "floor", "ceiling"), "powered": NO}),
    (r"^light$", {"level": tuple(str(i) for i in range(15, -1, -1)), **WATER}),
    (r"lightning_rod$", {"facing": ("up", "down", *FOUR), "powered": NO, **WATER}),
    (r"copper_bulb$", {"lit": NO, "powered": NO}),
    (r"copper_golem_statue$", {"facing": FOUR, "copper_golem_pose": ("standing", "sitting", "running", "star"), **WATER}),
    (r"_grate$|^mangrove_roots$|^hanging_roots$", WATER),
    (r"_leaves$", {"distance": ("7",), "persistent": NO, **WATER}),
    (r"^mycelium$|^podzol$|^grass_block$", {"snowy": NO}),
    (r"^note_block$", {"instrument": ("harp",), "note": ("0",), "powered": NO}),
    (r"^jukebox$", {"has_record": NO}),
    (r"^pale_hanging_moss$", {"tip": YES}),
    (r"^pale_moss_carpet$", {"bottom": YES, **{s: ("none", "low", "tall") for s in ("north", "east", "south", "west")}}),
    (r"^pointed_dripstone$", {"thickness": ("tip", "tip_merge", "frustum", "middle", "base"), "vertical_direction": ("up", "down"), **WATER}),
    (r"_pressure_plate$", {"powered": NO}),
    (r"^sea_pickle$", {"pickles": ("1", "2", "3", "4"), "waterlogged": YES}),
    (r"^snow$", {"layers": tuple(str(i) for i in range(1, 9))}),
    (r"^sweet_berry_bush$", {"age": ("0", "1", "2", "3")}),
    (r"^target$", {"power": ("0",)}),
    (r"^bubble_column$", {"drag": YES}),
    (r"^amethyst_cluster$", {"facing": ("up", "down", *FOUR), **WATER}),
    (r"^redstone_lamp$", {"lit": NO}),
]
#: Was man durchschreiten kann, was kein ganzer Block ist – und was Halt braucht (kommt nach allem Festen in die Welt)
OPEN = re.compile(r"^(air|water|lava|light|cobweb|bubble_column|kelp|seagrass|fern|dead_bush|short_dry_grass|spore_blossom|hanging_roots|sweet_berry_bush|lever|wither_rose|pale_hanging_moss|"
                  r"brown_mushroom|red_mushroom|crimson_fungus|crimson_roots)$|torch$|_banner$|_fan$|_pressure_plate$")
PARTIAL = re.compile(r"_wall$|_fence$|_bars$|_chain$|(?<!sea_)(?<!jack_o_)lantern$|candle$|campfire$|_door$|_trapdoor$|_bed$|_skull$|_head$|_carpet$|_rod$|_statue$|cauldron$|^potted_|anvil$|"
                     r"^(chest|bell|brewing_stand|composter|conduit|decorated_pot|flower_pot|grindstone|hopper|ladder|lectern|lily_pad|pointed_dripstone|sea_pickle|snow|soul_sand|mud|amethyst_cluster|"
                     r"powder_snow)$")
HANGS = re.compile(r"torch$|(?<!sea_)(?<!jack_o_)lantern$|_banner$|_fan$|_carpet$|candle$|_pressure_plate$|_door$|_bed$|^potted_|_rod$|^(ladder|lever|bell|cobweb|kelp|seagrass|fern|dead_bush|short_dry_grass|spore_blossom|"
                   r"hanging_roots|sweet_berry_bush|wither_rose|pale_hanging_moss|brown_mushroom|red_mushroom|crimson_fungus|crimson_roots|lily_pad|pointed_dripstone|sea_pickle|snow|amethyst_cluster|"
                   r"flower_pot|bubble_column)$")
MOD_HANGS = re.compile(r"sconce|chandelier|icicle|glowcap|puffball|spring_plate|lantern|spikes|eggs|loose_book|shelf")
FULL, SLAB, STAIRS, SOME, NONE = range(5)
CUBE = [[0, 0, 0, 16, 16, 16]]


def properties(ctx, name: str) -> tuple[dict, dict]:
    """Eigenschaften eines Blocks (Name -> Werte) und sein gewöhnlicher Zustand."""
    space, short = name.split(":")
    if space == MOD:
        block = ctx.blocks[name]
        return block["properties"], block["default"]
    found = next((p for pattern, p in PROPERTIES if re.search(pattern, short)), {})
    return found, {k: v[0] for k, v in found.items()}


def flags(ctx, name: str) -> int:
    space, short = name.split(":")
    if short.endswith("_slab"):
        return SLAB
    if short.endswith("_stairs"):
        return STAIRS
    if space == MOD:
        looks = [look["collision"] for look in ctx.blocks[name]["looks"]]
        form = FULL if all(c == CUBE for c in looks) else NONE if not any(looks) else SOME
        return form + (8 if MOD_HANGS.search(short) else 0)
    form = NONE if OPEN.search(short) else SOME if PARTIAL.search(short) else FULL
    return form + (8 if HANGS.search(short) else 0)


def plain(value: str):
    return value == "true" if value in ("true", "false") else int(value) if re.fullmatch(r"\d+", value) else value


class Table:
    """Je Block: wie er in Bedrock heißt und wie sich jeder Zustand aus den Angaben von Java ergibt. Gleiche Regeln stehen nur einmal da."""

    def __init__(self, ctx):
        self.ctx, self.rules, self.values, self.known, self.parts, self.blocks = ctx, [], [], {}, {}, {}

    def number(self, pool: list, value) -> int:
        key = json.dumps([id(pool), value], sort_keys=False)
        if key not in self.known:
            self.known[key] = len(pool)
            pool.append(value)
        return self.known[key]

    def look(self, name: str, props: dict):
        """(Name in Bedrock, Zustände, Baustein) eines Zustands."""
        if name.startswith(MOD):
            known, states = bedrock_state(self.ctx, name, props)
            return known, states, None
        block = vanillastates.translate(self.ctx, name + ("[" + ",".join(f"{k}={v}" for k, v in props.items()) + "]" if props else ""))
        part = None
        if block.entity and block.entity["id"] in ("Bed", "Banner", "Skull", "FlowerPot") and (block.entity["id"] != "FlowerPot" or "PlantBlock" in block.entity):
            key = json.dumps([block.name, block.states, repr(block.entity)], sort_keys=True)
            part = self.parts.setdefault(key, (len(self.parts), name, block))[0]
        return block.name, block.states, part

    def add(self, name: str) -> None:
        domain, default = properties(self.ctx, name)
        # Wasser im Block ist in Bedrock kein Zustand (nur bei Seegurken entscheidet es, ob sie leben)
        fixed = {k for k in domain if k == "waterlogged" and "sea_pickle" not in name or k in ("powered", "distance", "occupied")}
        free = [k for k in domain if k not in fixed]
        if name.endswith(("_skull", "_head")):
            free = [k for k in free if k != "rotation"] + ["rotation"]
        rows = []
        for combo in itertools.product(*(domain[k] for k in free)):
            props = {**default, **dict(zip(free, combo))}
            if name.endswith(("_skull", "_head")):          # acht Richtungen genügen
                props["rotation"] = str(int(props["rotation"]) // 2 * 2)
            known, states, part = self.look(name, props)
            rows.append((dict(zip(free, combo)), {"name": known, **states, **({} if part is None else {"entity": part})}))
        base = rows[0][1]["name"] if len({r[1]["name"] for r in rows}) == 1 else None
        rules = []
        for key in dict.fromkeys(k for _, out in rows for k in out):
            if key == "name" and base:
                continue
            needed = list(free)
            for prop in free:          # nur die Angaben behalten, von denen es wirklich abhängt
                left, seen = [p for p in needed if p != prop], {}
                if all(seen.setdefault(tuple(r[p] for p in left), out.get(key)) == out.get(key) for r, out in rows):
                    needed = left
            rules.append([key, needed, {",".join(r[p] for p in needed): out[key] for r, out in rows if key in out}])
        values = {k: plain(v) for k, v in default.items()}
        self.blocks[name] = [base or rows[0][1]["name"], self.number(self.values, values), self.number(self.rules, rules), flags(self.ctx, name)]

    def script(self) -> str:
        def rows(space):
            out = []
            for name in sorted(self.blocks):
                own, short = name.split(":")
                if own == space:
                    known, *rest = self.blocks[name]
                    out.append(json.dumps([short, 0 if known == name else known, *rest], separators=(",", ":")))
            return "[\n" + ",\n".join(out) + "]"
        line = lambda pool: "[\n" + ",\n".join(json.dumps(x, separators=(",", ":")) for x in pool) + "]"  # noqa: E731
        return ("// Erzeugt von tools/kaw/dungeon.py: die Blöcke der Dungeons – [Name, Name in Bedrock, gewöhnlicher Zustand, Regeln, Form].\n"
                'import { Block } from "../state.js";\n'
                f"const RULES = {line(self.rules)};\nconst VALUES = {line(self.values)};\n"
                "const make = (space, list) => Object.fromEntries(list.map(([name, known, values, rules, flags]) => [name, new Block(space + name, known || space + name, VALUES[values], RULES[rules], flags)]));\n"
                f'export const B = make("minecraft:", {rows("minecraft")});\nexport const M = make("{MOD}:", {rows(MOD)});\n')

    def tiles(self) -> int:
        """Betten, Banner, Köpfe und Töpfe: Farbe, Drehung und Pflanze stehen in der Blockentität, die kein Script setzen kann – je Zustand eine Kachel."""
        import numpy as np
        for number, name, block in self.parts.values():
            data = block_entity(name, block, None, number)
            tile = Structure(np.zeros((1, 1, 1), dtype=np.int32), [block.key], block_entities={(0, 0, 0): data} if data else None)
            tile.write(self.ctx.bp / f"structures/kaw/dungeon/teil/{number}.mcstructure")
        return len(self.parts)


# ---------------------------------------------------------------------------------------------------------------------------------- Übersetzen
def translator(ctx) -> javajs.Translator:
    def constant(file: str, name: str) -> int:
        return int(re.search(rf"\b{name} = (\d+);", (JAVA / file).read_text(encoding="utf-8"))[1])
    integer = T("int")
    monsters = "entity/dungeon/monster/"
    javajs.REGISTRIES.add("DungeonSpoils")
    sources = {name: (JAVA / f"dungeon/{name}.java").read_text(encoding="utf-8") for name in SOURCES}
    for name, old, new in BETTER:
        if sources[name].count(new) == 1 and old not in sources[name]:
            continue                            # (steht inzwischen auch in Java so)
        if sources[name].count(old) != 1:
            raise ValueError(f"{name}.java: „{old}“ steht dort {sources[name].count(old)}-mal, erwartet einmal (BETTER in kaw/dungeon.py)")
        sources[name] = sources[name].replace(old, new)
    return javajs.Translator(
        sources, skip=SKIP, only=ONLY, names=NAMES, replace=REPLACE, entity=vanillastates.entity,
        steps=STEPS, constants={"Scarab.SWARM": (str(constant(monsters + "Scarab.java", "SWARM")), integer), "Spiderling.SWARM": (str(constant(monsters + "Spiderling.java", "SWARM")), integer)})


def scripts(ctx):
    tr = translator(ctx)
    for name, (classes, imports) in MODULES.items():
        body = tr.module(list(classes))
        used = {word for word in re.findall(r"\b(\w+)\b", body)}
        head = []
        for line in imports:          # nur einbinden, was vorkommt
            m = re.fullmatch(r"import \{ (.*) \} from (.*)", line)
            names = [n for n in m[1].split(", ") if n in used] if m else None
            if names is None or names:
                head.append(line if names is None else f"import {{ {', '.join(names)} }} from {m[2]}")
        ctx.write("bp", f"scripts/dungeon/generated/{name}.js", f"// Erzeugt von tools/kaw/dungeon.py aus der Java-Mod ({', '.join(classes)}). Nicht von Hand ändern.\n" + "\n".join(head) + "\n" + body + "\n")
    return tr


# ---------------------------------------------------------------------------------------------------------------------------------- Welten
#: Dunst (Farbe, wo er beginnt und endet), Wasser – wie in DungeonDimensions. Der Himmel hat dieselbe Farbe: Man sieht ihn ohnehin nie.
LOOKS = {
    "crypt": (0x15151C, 10, 80, 0x3F5A6A), "forge": (0x2A0D06, 8, 72, 0x3F76E4), "ice": (0x8FB6D6, 10, 84, 0x3D57D6), "sunken": (0x0C2A30, 8, 72, 0x3AB0A0),
    "tomb": (0x2A1E10, 9, 76, 0x32A598), "nest": (0x12160E, 7, 64, 0x4A6A3A), "fungal": (0x101A1C, 7, 60, 0x3A6A6A), "clockwork": (0x221A10, 9, 76, 0x4A7A8A),
}


def worlds(ctx) -> None:
    for name, (fog, near, far, water) in LOOKS.items():
        world(ctx, f"dungeon_{name}", {"sky": fog, "fog": fog, "near": near, "far": far, "clouds": 320, "low": 0, "height": 256, "green": (0x5E7A4A, 0x4E6A3C, water)})


def neighbours(ctx) -> None:
    """Was andere Themen beitragen und vielleicht noch fehlt: Ein Import, den es nicht gibt, hielte alle Scripts an – darum entscheidet der Bau."""
    room = "boss/hueter/index.js"
    there = (BEDROCK / "bp/scripts" / room).is_file() or (ctx.bp / "scripts" / room).is_file()
    ctx.write("bp", "scripts/dungeon/generated/neighbours.js", "// Erzeugt von tools/kaw/dungeon.py: Bosse in Räumen (be_bosse3), wenn es sie in diesem Bau gibt.\n"
              + (f'import * as rooms from "../../{room}";\nexport const bossRooms = rooms;\n' if there else "export const bossRooms = undefined;\n"))


#: Was nur die von Hand geschriebenen Scripts setzen
MORE_BLOCKS = ("minecraft:tinted_glass", "minecraft:gravel", "minecraft:cobbled_deepslate")


def wares(ctx) -> None:
    """Der Goblin-Händler führt auch Wurftränke der Heilung (die anderen Tränke schreibt town.py)."""
    ctx.write("bp", f"loot_tables/{MOD}/trade/splash_potion_healing.json", {"pools": [{"rolls": 1, "entries": [{"type": "item", "weight": 1, "name": "minecraft:splash_potion", "functions": [
        {"function": "set_data", "data": 21}]}]}]})


#: Wohin ein Stand blickt -> (dorthin, rechts davon)
FACINGS = {"north": ((0, -1), (1, 0)), "east": ((1, 0), (0, 1)), "south": ((0, 1), (-1, 0)), "west": ((-1, 0), (0, -1))}


def stalls(ctx) -> None:
    """Der dunkle Stand des Dungeonhändlers (DungeonTraders.build), je Blickrichtung einer: 3 × 4 × 3 Blöcke. Hinten steht der Händler zwischen zwei Pfosten,
    davor die Theke mit Schädel, Kerzen und Seelenlaterne, darüber ein Sonnensegel, vorn ein Vordach."""
    import numpy as np
    for number, (facing, ((fx, fz), (sx, sz))) in enumerate(FACINGS.items()):
        blocks, palette, entities = np.zeros((3, 4, 3), dtype=np.int32), [("minecraft:air", ())], {}
        corner = min(0, 2 * fx) - abs(sx), min(0, 2 * fz) - abs(sz)

        def put(d, w, y, state):
            block = vanillastates.translate(ctx, state)
            at = d * fx + w * sx - corner[0], y, d * fz + w * sz - corner[1]
            if block.key not in palette:
                palette.append(block.key)
            blocks[at] = palette.index(block.key)
            data = block_entity(state, block, None, number)
            if data:
                entities[at] = data

        fence = "minecraft:dark_oak_fence[east=false,north=false,south=false,west=false,waterlogged=false]"
        lantern = "minecraft:soul_lantern[hanging=false,waterlogged=false]"
        for w in (-1, 1):
            put(0, w, 0, fence), put(0, w, 1, fence), put(0, w, 2, lantern)
            put(1, w, 0, f"minecraft:barrel[facing={facing},open=false]")
        put(1, 0, 0, "minecraft:dark_oak_slab[type=top,waterlogged=false]")
        # (der Schädel blickt die Kunden an: gemessen wird, wohin sein Hinterkopf zeigt)
        put(1, -1, 1, f"minecraft:skeleton_skull[powered=false,rotation={dict(south=8, west=12, north=0, east=4)[facing]}]")
        put(1, 0, 1, "minecraft:purple_candle[candles=3,lit=true,waterlogged=false]")
        put(1, 1, 1, lantern)
        for d in (0, 1):
            for w in (-1, 0, 1):
                put(d, w, 3, "minecraft:black_wool" if (w + d) % 2 == 0 else "minecraft:purple_wool")
        for w in (-1, 0, 1):
            put(2, w, 3, "minecraft:dark_oak_slab[type=bottom,waterlogged=false]")
        Structure(blocks, palette, block_entities=entities).write(ctx.bp / f"structures/kaw/dungeon/stand/{facing}.mcstructure")


def names(ctx) -> None:
    """Wie die Gegner heißen, für die Schilder der Champions: Über einem Kopf steht in Bedrock reiner Text, den das Spiel nicht übersetzt."""
    rooms = (ctx.bp / "scripts/dungeon/generated/rooms.js").read_text(encoding="utf-8")
    kinds = sorted(set(re.findall(r'"((?:minecraft|kingdomsatwar):[a-z_]+)"', rooms)))
    found = {kind: [ctx.name(f"entity.{MOD}.{kind.split(':')[1]}", code) for code in ("de_DE", "en_US")] for kind in kinds}      # (die Mod hat auch Zombie und Skelett umgetauft)
    lines = ",\n".join(f"  {json.dumps(kind)}: {json.dumps(both, ensure_ascii=False)}" for kind, both in found.items() if all(both))
    ctx.write("bp", "scripts/dungeon/generated/names.js", f"// Erzeugt von tools/kaw/dungeon.py: Gegner -> [deutsch, englisch]\nexport const NAMES = {{\n{lines},\n}};\n")


def run(ctx) -> None:
    neighbours(ctx)
    wares(ctx)
    stalls(ctx)
    tr = scripts(ctx)
    names(ctx)
    table = Table(ctx)
    for name in sorted({*tr.blocks, *MORE_BLOCKS}):
        table.add(name)
    ctx.write("bp", "scripts/dungeon/generated/blocks.js", table.script())
    tiles = table.tiles()
    worlds(ctx)
    ctx.report(f"{len(table.blocks)} Blöcke in {len(table.rules)} Regeln, {tiles} Bausteine, {len(LOOKS)} Welten")
