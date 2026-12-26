"""Bauwerke, die der Weltgenerator selbst setzt: zusammen mit dem Land, in seinen eigenen Fäden, ohne Script und ohne vorausgeladene Chunks.

Bedrock liest dafür seit 1.21.120 eigene „Jigsaw“-Bauwerke (worldgen/structures, structure_sets, template_pools). Gemessen auf 1.26.71:
- Eine Vorlage darf 128 Blöcke breit und lang sein. Der Generator dreht sie zufällig um 0, 90, 180 oder 270 Grad, unsere Blöcke drehen richtig mit
  (nur eigene Zustände wie `kaw:axis` nicht: das macht scripts/world/anchors.js).
- `separation` muss kleiner sein als die Hälfte von `spacing`, sonst fällt der ganze Satz weg.
- Wo ein Satz sitzt, welches Bauwerk, welche Drehung und welche Vorlage, folgt Javas Zufallszahlen aus dem Weltsamen: scripts/world/grid.js rechnet es nach.
- `beard_box` ebnet das Land schön, richtet sich aber nach der untersten Lage der Vorlage. Ein Keller gäbe einen Graben ringsum. Darum entsteht jedes
  Bauwerk in zwei Teilen aus zwei Sätzen mit demselben Salz, denselben Gewichten und derselben Reihenfolge: Beide würfeln dasselbe, der eine setzt alles
  ab der Bodenlage, der andere, was darunter liegt – ohne das Land anzurühren.

Bäume, Gras und Blumen wachsen erst nach den Bauwerken (in welcher Stufe man sie auch setzt: gemessen) – mitten in Höfen, Gängen und durch Fenster hinein.
Darum liegt über jedem offenen Stück Erde, auf dem etwas wüchse, ein unsichtbarer Platzhalter (Block `site_hush`); das Script nimmt ihn beim Eintragen fort.

In jeder Vorlage sitzt ein unsichtbarer Anker (Block `site_anchor`). Sobald ein Spieler in die Nähe kommt, tickt er, das Script trägt den Ort in sein
Verzeichnis ein und nimmt ihn fort. Seine Nummer steht in anker.json und darf sich nie ändern: In den Welten der Spieler stehen Anker, die noch niemand
gesehen hat."""
from __future__ import annotations

import json
import math
import re
from pathlib import Path

import numpy as np

from . import dichte
from .common import MOD
from .mcstructure import Structure, byte
try:
    from .looks import fits
except ImportError:
    def fits(kind, sample, biome) -> bool:
        return True

#: Kantenlänge einer Masche in Chunks (ein Feld des Verzeichnisses: 256 Blöcke) und der Mindestabstand (weniger als die Hälfte). Zwei Bauwerke sitzen damit
#: wenigstens 128 Blöcke auseinander, von Mitte zu Mitte.
SPACING, SEPARATION = 16, 7
SALT = {"land": 24122026, "deep": 25122026}
#: Was der Generator nicht kann: am Ufer muss die Seeseite zum Wasser zeigen, Dörfer stellen jedes Haus auf seine eigene Höhe
BY_SCRIPT = ("village_",)
#: So schwer wiegt „nichts“ gegen die Lose der Bauwerke, je Schicht. (Je schwerer, desto feiner lassen sich seltene Arten abstufen – desto mehr Lose braucht aber der
#: Gezeitenschrein, der auf zwei von drei Stränden steht.) Wie schwer jede Art wiegt, damit sie so oft steht wie in Java, rechnet dichte.py aus.
NOTHING = {"land": 540, "deep": 540}
#: Das Spiel nimmt keine beliebig großen Gewichte (529 lehnt es ab, 177 nimmt es): Was schwerer wiegt, steht mehrmals in der Liste
HEAVY = 177
#: So viele Säulen rings um ein Bauwerk an Land werden noch geebnet und von Bäumen frei gehalten; größer als so viele Blöcke darf eine Vorlage nicht sein
RIM, WIDEST = 3, 128
#: Auf dem Meer: erste Schicht über dem Wasser
SEA = 63
STEP = "surface_structures"
#: Worauf etwas wächst, und was darauf schon wächst (im Bauplan)
SOIL = re.compile(r":(?:.*(?:grass_block|_soil|_moss|_sand|_mud|_grass|_podzol|_peat|_dirt)|dirt|dirt_with_roots|coarse_dirt|podzol|mycelium|moss_block|mud|farmland|sand|red_sand|"
                  r"clay|gravel|snow|peat|ash_block|grass_path)$")
PLANT = re.compile(r":(?:short_grass|tall_grass|short_dry_grass|tall_dry_grass|.*(?:fern|flower|tulip|orchid|bluet|daisy|_bush|sapling|petals|litter|_roots|_sprouts|reeds|lavender)|"
                   r"dandelion|poppy|allium|lilac|peony|cornflower|deadbush|bush|(?:brown|red)_mushroom|lily_of_the_valley|closed_eyeblossom|open_eyeblossom|snow_layer|leaf_litter|cactus|"
                   r"moss_carpet|pale_moss_carpet|vine)$")
#: Hier steht nichts, was trockenen Boden braucht
WET = ("ocean", "river")
ANCHOR = f"{MOD}:site_anchor"
#: Mit diesen Merkmalen tragen die Biome, was in ihnen stehen darf
MARK = "kaw_site_"
HUSH = (f"{MOD}:site_hush", ())
NUMBERS = Path(__file__).with_name("anker.json")
#: Jede Lostabelle, die je ausgeliefert wurde (tools/ids.py trägt sie beim Festhalten ein): In den Welten der Spieler steht Land, das mit ihr entstand. Ausgabe -> Tabelle
TABLES = Path(__file__).with_name("lose.json")


def _plain(layers: dict) -> dict:
    return json.loads(json.dumps(layers))


def editions(layers: dict) -> tuple[int, dict]:
    """(Nummer dieser Ausgabe, {frühere Ausgabe: {Schicht: Lose}}). Eine frühere Tabelle steht kurz da: [Nummer des Loses von heute, Gewicht, Spielarten, falls es andere waren];
    ein Los, das es so nicht mehr gibt, steht ganz da. scripts/world/grid.js rechnet damit nach, was in altem Land steht."""
    known, now = json.loads(TABLES.read_text(encoding="utf-8")) if TABLES.exists() else {}, _plain(layers)
    last = max((int(n) for n in known), default=0)
    edition = last if last and known[str(last)]["layers"] == now else last + 1
    former = {}
    for n in sorted(int(n) for n in known if int(n) != edition):
        former[n] = {}
        for layer, table in known[str(n)]["layers"].items():
            rows, order = [], now[layer]["order"]
            if table["salt"] != now[layer]["salt"]:
                raise ValueError(f"Das Salz der Schicht {layer} darf sich nie ändern: Sonst stünden am Rand des alten Landes zwei Bauwerke ineinander")
            for lot in table["order"]:
                same = next((i for i, o in enumerate(order) if o[0] == lot[0] and o[3:] == lot[3:] and len(o) > 2), None)
                rows.append(lot if same is None else [same, lot[1]] if order[same][2] == lot[2] else [same, lot[1], lot[2]])
            former[n][layer] = rows
    return edition, former


def record(bp: Path, version: str) -> str:
    """Hält die Lostabelle einer ausgelieferten Fassung fest (aus dem fertigen Paket gelesen)."""
    text = (bp / "scripts/world/generated/puzzle.js").read_text(encoding="utf-8")
    built = json.loads(text[text.index("{", text.index("PUZZLE")):text.rindex("}") + 1])
    known = json.loads(TABLES.read_text(encoding="utf-8")) if TABLES.exists() else {}
    if str(built["edition"]) in known:
        return f"Lostabelle: Ausgabe {built['edition']} wie bisher"
    known[str(built["edition"])] = {"seit": version, "layers": built["layers"]}
    TABLES.write_text(json.dumps(known, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    return f"Lostabelle: Ausgabe {built['edition']} festgehalten"


def ground_layer(ground: str) -> int:
    """Die Lage des Musters, die an die Stelle des obersten Bodenblocks kommt (bei „rock“ liegt die Oberfläche dreißig Blöcke höher)."""
    return 30 if ground == "rock" else -1


class Numbers:
    """Die Nummern der Anker: Art und Spielart -> Nummer. Neue kommen ans Ende."""

    def __init__(self):
        self.known = json.loads(NUMBERS.read_text(encoding="utf-8")) if NUMBERS.exists() else {}
        self.fresh = False

    def of(self, kind: str, variant: int) -> int:
        key = f"{kind}/{variant}"
        if key not in self.known:
            self.known[key] = len(self.known)
            self.fresh = True
        return self.known[key]

    def save(self) -> None:
        if self.fresh:
            NUMBERS.write_text(json.dumps(self.known, ensure_ascii=False, indent=0) + "\n", encoding="utf-8")


def anchor_state(number: int):
    return (ANCHOR, tuple(sorted({"kaw:a": number % 16, "kaw:b": number // 16 % 16, "kaw:c": number // 256, "minecraft:cardinal_direction": "north"}.items())))


def jigsaw(final: str) -> dict:
    return {"id": "JigsawBlock", "name": f"{MOD}:mitte", "target": "minecraft:empty", "target_pool": "minecraft:empty", "final_state": final, "joint": "rollable",
            "isMovable": byte(True)}


JIGSAW = ("minecraft:jigsaw", (("facing_direction", 1), ("rotation", 0)))
#: Für jeden Chunk, den ein Stück berührt, geht das Spiel alle seine Blöcke durch. Was breiter ist als so viele Blöcke, wird darum in drei (sehr Großes in fünf)
#: Streifen je Richtung geteilt, die wie ein Puzzle aneinanderhängen: das mittlere zuerst, daran die anderen.
WHOLE, HUGE = 40, 96
WEST, EAST, NORTH, SOUTH = 4, 5, 2, 3


def strips(width: int, middle: int) -> dict:
    """{Nummer: (von, bis)}: die Streifen einer Breite, der mit Nummer 0 genau um die Mitte."""
    if width <= WHOLE:
        return {0: (0, width)}
    arms = 1 if width <= HUGE else 2
    half = width // (2 * arms + 1) // 2
    out = {0: (middle - half, middle + half + 1)}
    for side, start, end in ((-1, out[0][0], 0), (1, out[0][1], width)):
        for k in range(arms):
            a, b = (round(start + (end - start) * n / arms) for n in (k, k + 1))
            out[side * (k + 1)] = (min(a, b), max(a, b))
    return out


def tiles(w: int, l: int, need: np.ndarray | None = None):
    """(Streifen quer, Streifen längs, die Stücke [(i, j)], das mittlere zuerst). `need`: die Säulen, auf die es ankommt. Leere Stücke am Rand, an denen kein anderes hängt,
    entfallen dann: Um jedes Stück ebnet der Generator das Land, auch wenn nichts darin steht."""
    across, along = strips(w, w // 2), strips(l, l // 2)
    order = sorted(((i, j) for i in across for j in along), key=lambda t: (abs(t[0]) + abs(t[1]), t))
    if need is not None:
        for i, j in reversed(order[1:]):
            hang = [(i + (i > 0) - (i < 0), j)] if i else [(0, j + (j > 0) - (j < 0)), (1, j), (-1, j)]
            if not need[slice(*across[i]), slice(*along[j])].any() and not any(tile in order for tile in hang):
                order.remove((i, j))
    return across, along, order


def connector(facing: int, name: str, target: str, pool: str, final: str):
    return ("minecraft:jigsaw", (("facing_direction", facing), ("rotation", 0))), {**jigsaw(final), "name": f"{MOD}:{name}", "target": target, "target_pool": pool, "joint": "aligned"}


def split(structure: Structure, name: str, layer: int, final: str):
    """Teilt eine Vorlage. `layer`: die leere Lage, in der die Verbindungen sitzen (dort bleibt `final`). Gibt ([(Name, Stück, seine Ecke x, z)], Tiefe) zurück; das
    erste Stück ist die Mitte und heißt wie das Ganze."""
    w, _, l = structure.size
    across, along, order = tiles(w, l, getattr(structure, "need", None))
    if len(across) == len(along) == 1:
        return [(name, structure, (0, 0))], 0
    number = {tile: n for n, tile in enumerate(order)}
    parts = {}
    for i, j in order:
        (x0, x1), (z0, z1) = across[i], along[j]
        parts[i, j] = structure.cut(x0, 0, z0, x1, structure.size[1], z1)
    title = lambda n: name if n == 0 else f"{name}_t{n}"  # noqa: E731

    def put(tile, x, z, block, data):
        part, at = parts[tile], (x - across[tile[0]][0], layer, z - along[tile[1]][0])
        if block not in part.palette:
            part.palette.append(block)
        part.blocks[at] = part.palette.index(block)
        part.block_entities[at] = data
        if part.water is not None:
            part.water[at] = False
    for i, j in order[1:]:
        (x0, x1), (z0, z1) = across[i], along[j]
        if i:
            s = 1 if i > 0 else -1
            parent, z = (i - s, j), (z0 + z1) // 2
            here, there, faces = (x0, x0 - 1, (EAST, WEST)) if s > 0 else (x1 - 1, x1, (WEST, EAST))
            spots = (there, z), (here, z)
        else:
            s = 1 if j > 0 else -1
            parent, x = (0, j - s), (x0 + x1) // 2
            here, there, faces = (z0, z0 - 1, (SOUTH, NORTH)) if s > 0 else (z1 - 1, z1, (NORTH, SOUTH))
            spots = (x, there), (x, here)
        put(parent, *spots[0], *connector(faces[0], "zu", f"{MOD}:an", f"{MOD}:{title(number[i, j])}", final))
        put((i, j), *spots[1], *connector(faces[1], "an", "minecraft:empty", "minecraft:empty", final))
    return [(title(n), parts[tile], (across[tile[0]][0], along[tile[1]][0])) for tile, n in number.items()], max(abs(i) + abs(j) for i, j in order)


class Piece:
    """Ein Stück des Musters zwischen zwei Lagen, in voller Breite und Länge (beide Teile eines Bauwerks brauchen denselben Grundriss: Der Generator
    misst die Höhe des Landes in dessen Mitte)."""

    def __init__(self, mason, origin, cells, low: int, high: int, rim: int = 0):
        """`rim`: so viele leere Säulen kommen ringsum dazu (dort wird mit geebnet, und nah an den Mauern wachsen keine Bäume)."""
        w, l = cells.shape[0] + 2 * rim, cells.shape[2] + 2 * rim
        self.origin, self.low, self.size = (origin[0] - rim, low, origin[2] - rim), low, (w, high - low + 1, l)
        field = np.full(self.size, -1, np.int32)
        a, b = max(low, origin[1]), min(high, origin[1] + cells.shape[1] - 1)
        if a <= b:
            field[rim:w - rim, a - low:b - low + 1, rim:l - rim] = cells[:, a - origin[1]:b - origin[1] + 1]
        self.cells, self.structure = field, mason.structure(self.origin, field)
        self.structure.palette = list(self.structure.palette)

    def put(self, at, block, entity=None) -> None:
        """Setzt einen Block an eine Stelle des Feldes."""
        s = self.structure
        if block not in s.palette:
            s.palette.append(block)
        s.blocks[at] = s.palette.index(block)
        s.block_entities.pop(tuple(at), None)
        if entity:
            s.block_entities[tuple(at)] = entity
        if s.water is not None:
            s.water[at] = False

    @property
    def middle(self):
        return self.size[0] // 2, self.size[2] // 2


def anchor_cell(piece: Piece, air: np.ndarray, floor: int):
    """Die Stelle für den Anker: Luft, möglichst nah an der Mitte und knapp über dem Boden – dort stört er nicht, und nach ihm bleibt Luft."""
    mx, mz = piece.middle
    best = None
    for y in range(max(0, floor), piece.size[1]):
        free = air[piece.cells[:, y]] | (piece.cells[:, y] < 0)
        # (ganz ohne Eintrag heißt draußen: nur, wenn es drinnen nichts gibt)
        for rank, layer in ((0, air[piece.cells[:, y]] & (piece.cells[:, y] >= 0)), (400, free)):
            spots = np.argwhere(layer)
            if len(spots):
                far = np.abs(spots - (mx, mz)).sum(axis=1)
                i = int(far.argmin())
                cost = rank + int(far[i]) + 6 * (y - floor)
                if best is None or cost < best[0]:
                    best = (cost, (int(spots[i][0]), y, int(spots[i][1])))
        if best and best[0] < 6 * (y + 1 - floor):
            break
    return best and best[1]


def _set(name: str, salt: int, structures: list) -> dict:
    return {"format_version": "1.21.20", "minecraft:structure_set": {
        "description": {"identifier": f"{MOD}:{name}"},
        "placement": {"type": "minecraft:random_spread", "salt": salt, "separation": SEPARATION, "spacing": SPACING, "spread_type": "linear"},
        "structures": [{"structure": f"{MOD}:{s}", "weight": w} for s, w in structures]}}


def _structure(name: str, tag: str, height: dict, projection: str | None, adaptation: str, reach: int, depth: int) -> dict:
    # (für jeden neuen Chunk sieht das Spiel nach, was von so weit her hineinragen könnte: Jeder Block zu viel kostet beim Erzeugen allen Landes)
    out = {"description": {"identifier": f"{MOD}:{name}"}, "biome_filters": [{"test": "has_biome_tag", "operator": "==", "value": tag}], "step": STEP,
           "terrain_adaptation": adaptation, "start_pool": f"{MOD}:{name}", "start_jigsaw_name": f"{MOD}:mitte", "max_depth": depth + 1, "start_height": height,
           "max_distance_from_center": {"horizontal": reach, "vertical": 256}, "liquid_settings": "ignore_waterlogging"}
    if projection:
        out["heightmap_projection"] = projection
    return {"format_version": "1.21.20", "minecraft:jigsaw": out}


def _pool(name: str, files: list) -> dict:
    return {"format_version": "1.21.20", "minecraft:template_pool": {"description": {"identifier": f"{MOD}:{name}"}, "elements": [
        {"element": {"element_type": "minecraft:single_pool_element", "location": f, "projection": "rigid"}, "weight": 1} for f in files]}}


def _at(y: int) -> dict:
    return {"type": "constant", "value": {"absolute": y}}


class Puzzle:
    def __init__(self, ctx, source, mason, sites: dict, names: dict, rules, translate):
        """`names`: (Art, Spielart) -> Name des Musters; `mason(sample)`: übersetzt ein Muster (structures.Mason)."""
        self.ctx, self.source, self.mason, self.sites, self.names, self.rules, self.translate = ctx, source, mason, sites, names, rules, translate
        self.numbers, self.bytes, self.files, self.anchors, self.across, self.hushed, self.depths, self.reach, self.levels, self.corners = Numbers(), 0, 0, {}, {}, {}, {}, {}, {}, {}
        #: Nummer des Ankers -> [x0, z0, x1, z1]: was von der Vorlage an der Oberfläche übrig ist, wenn leere Stücke entfallen (slopes.js)
        self.tops: dict = {}

    def lots(self) -> dict:
        """{Schicht: {Art: [Biome]}} für alles, was der Generator in der Oberwelt setzt."""
        from .siterules import DEEP, SHORE
        out: dict = {"land": {}, "deep": {}}
        for kind, biome, _ in self.rules.lots():
            if self.sites[kind]["world"] != "overworld" or kind in SHORE:
                continue
            if self.sites[kind]["ground"] in ("land", "rock") and kind not in DEEP and any(w in biome for w in WET):
                continue
            out["deep" if kind in DEEP else "land"].setdefault(kind, []).append(biome)
        return {layer: dict(sorted(kinds.items())) for layer, kinds in out.items()}

    @staticmethod
    def least():
        """Untergrenze je Art und Landschaft (je km²): Dörfer stehen nicht seltener als in 1.0.4 (lose.json, Ausgabe 1), alles andere wenigstens so oft wie dichte.LEAST."""
        old = json.loads(TABLES.read_text(encoding="utf-8"))["1"]["layers"]["land"]["order"]
        full: dict = {}
        for lot in old:
            for biome in lot[3] if len(lot) > 2 else []:
                full[biome] = full.get(biome, 0) + lot[1]
        none = sum(lot[1] for lot in old if len(lot) == 2)
        towns = {(lot[0], biome): lot[1] / (full[biome] + none) / dichte.FIELD for lot in old if lot[0].startswith(BY_SCRIPT) for biome in lot[3]}
        return lambda kind, biome: towns.get((kind, biome), dichte.LEAST)

    def looks(self, kind: str, biomes: list) -> list:
        """[(Spielarten, Biome)] – welche Bauart in welche Landschaft gehört (looks.py: Eis in die Kälte, Sandgrab in die Wüste …)."""
        variants, groups = range(len(self.sites[kind]["variants"])), {}
        for biome in biomes:
            here = tuple(v for v in variants if fits(kind, self.sites[kind]["variants"][v].get("info", {}).get("sample"), biome))
            groups.setdefault(here or tuple(variants), []).append(biome)
        return sorted(groups.items())

    def write(self) -> dict:
        lots, table = self.lots(), {}
        tags: dict = {}
        # (beide Ordner gehören allein diesem Schritt: Bei einem Teilbau liegen dort noch die Verweise auf den letzten ganzen Bau)
        for own in ("worldgen", "structures/kaw/gen"):
            for file in (self.ctx.bp / own).rglob("*.*"):
                self.ctx._make_room(file)
        blocks = np.zeros((1, 2, 1), np.int32)
        blocks[0, 1, 0] = 1
        self._save("leer", Structure(blocks, [("minecraft:air", ()), JIGSAW], None, {(0, 1, 0): jigsaw("minecraft:air")}))
        density = dichte.Density(self.rules)
        for layer, kinds in lots.items():
            order, names, below = [], [], []
            heavy = density.weights(layer, [(kind, here) for kind, biomes in kinds.items() for _, here in self.looks(kind, biomes)], NOTHING[layer], self.least())
            for kind, biomes in kinds.items():
                groups = self.looks(kind, biomes)
                # (eine Bauart, deren Landschaft diese Art nie besucht, braucht keine Vorlage – Köhler im Kirschhain, Banditen in den Badlands gibt es auch in Java nicht)
                wanted = {v for variants, _ in groups for v in variants}
                shapes = None if kind.startswith(BY_SCRIPT) else self._deep(kind, wanted) if layer == "deep" else self._land(kind, wanted)
                # jede Bauart ist ein eigenes Bauwerk mit eigenem Gewicht: Ihre Landschaften schließen sich aus
                for i, (variants, here) in enumerate(groups):
                    name, weight = kind if i == 0 else f"{kind}_{i}", heavy.pop(0)
                    for biome in here:
                        tags.setdefault(biome, set()).add(MARK + name)
                    parts = math.ceil(weight / HEAVY)
                    for _ in range(parts):
                        order.append([kind, max(1, round(weight / parts)), list(variants), here, *([self.depths[kind]] if layer == "deep" else [])])
                        names.append(name)
                    if shapes is None:
                        # nur ein Platzhalter: Das Script rechnet nach, dass hier ein Dorf hingehört, und baut es selbst
                        self._empty(name, MARK + name, below if layer == "land" else None)
                    else:
                        shapes(name, variants)
            nothing = NOTHING[layer]
            parts = math.ceil(nothing / HEAVY)
            for i in range(parts):
                order.append(["nothing", nothing // parts])
                names.append(f"nothing_{layer}_{i}")
                self._empty(names[-1], MARK + "any", None)
            table[layer] = {"salt": SALT[layer], "order": order}
            weights = [entry[1] for entry in order]
            self.ctx.write("bp", f"worldgen/structure_sets/{layer}.json", _set(layer, SALT[layer], list(zip(names, weights))))
            if layer == "land":
                for i in range(parts):
                    self._empty(f"nothing_{layer}_{i}_below", MARK + "any", None)
                self.ctx.write("bp", "worldgen/structure_sets/land_below.json", _set("land_below", SALT["land"], [(f"{n}_below", w) for n, w in zip(names, weights)]))
        self._tag(tags)
        self.numbers.save()
        edition, former = editions(table)
        self._mark(edition)
        return {"edition": edition, "former": former, "spacing": SPACING, "separation": SEPARATION, "layers": table, "anchors": self.anchors, "across": self.across, "hush": self.hushed, "top": self.tops}

    def _mark(self, edition: int) -> None:
        """Jeder neue Chunk der Oberwelt merkt sich, mit welcher Ausgabe der Lostabelle er entstand: Ein Block Grundgestein in der untersten Lage bekommt einen Zustand, dem man nichts
        ansieht und der nichts bewirkt, solange dort kein Feuer brennt; sein x ist die Nummer der Ausgabe. (borders.js trägt nur ab, was nachweislich in neuem Land steht.)"""
        name = f"{MOD}:land_mark"
        self.ctx.write("bp", "features/land_mark.json", {"format_version": "1.21.40", "minecraft:single_block_feature": {
            "description": {"identifier": name}, "places_block": {"name": "minecraft:bedrock", "states": {"infiniburn_bit": True}},
            "enforce_placement_rules": False, "enforce_survivability_rules": False, "may_replace": ["minecraft:bedrock"]}})
        self.ctx.write("bp", "feature_rules/land_mark_rule.json", {"format_version": "1.21.40", "minecraft:feature_rules": {
            "description": {"identifier": f"{name}_rule", "places_feature": name},
            "conditions": {"placement_pass": "final_pass", "minecraft:biome_filter": [{"test": "has_biome_tag", "operator": "==", "value": "overworld"}]},
            "distribution": {"iterations": 1, "x": edition, "y": -64, "z": 4}}})

    def _json(self, name: str, tag: str, files: list, height, projection, adaptation) -> None:
        self.ctx.write("bp", f"worldgen/structures/{name}.json", _structure(name, tag, height, projection, adaptation, max(16, *(self.reach[f] for f in files)), max(self.levels[f] for f in files)))
        self.ctx.write("bp", f"worldgen/template_pools/{name}.json", _pool(name, files))

    def _empty(self, name: str, tag: str, below) -> None:
        """Ein Bauwerk aus einem einzigen Block Luft, hoch am Himmel: Hier entsteht nichts."""
        self._json(name, tag, ["kaw/gen/leer"], _at(280), None, "none")
        if below is not None:
            self._json(f"{name}_below", tag, ["kaw/gen/leer"], _at(280), None, "none")

    def _save(self, name: str, structure: Structure, layer: int = 0, final: str = "minecraft:stone") -> str:
        """Schreibt eine Vorlage, Großes in Stücken (`layer`, `final`: siehe `split`)."""
        w, _, l = structure.blocks.shape
        parts, self.levels[f"kaw/gen/{name}"] = split(structure, name, layer, final)
        self.reach[f"kaw/gen/{name}"] = max(w, l) // 2 + 2
        self.corners[name] = [n for _, _, corner in parts for n in corner]
        for i, (title, part, _) in enumerate(parts):
            file = self.ctx.bp / "structures/kaw/gen" / f"{title}.mcstructure"
            self.ctx._make_room(file)           # (sonst änderte sich das Grundpaket mit, siehe common.start_from)
            self.bytes += part.compact().write(file)
            self.files += 1
            if i:
                self.ctx.write("bp", f"worldgen/template_pools/{title}.json", _pool(title, [f"kaw/gen/{title}"]))
        return f"kaw/gen/{name}"

    def _samples(self, kind: str):
        for v in range(len(self.sites[kind]["variants"])):
            sample = self.source.sample(self.names[kind, v]) if (kind, v) in self.names else None
            if sample is None:
                raise KeyError(f"kein Muster für {kind}/{v}")
            origin, cells = sample.merged()
            mason = self.mason(self.ctx, sample)
            air = np.array([s.split("[")[0] in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air") for s in sample.data["palette"]] + [False])
            yield v, sample, origin, cells, mason, air

    def _anchored(self, kind: str, v: int, piece: Piece, air, floor: int) -> None:
        """Setzt den Anker und merkt sich, wo er im Muster sitzt und um welche Säule sich das Bauwerk dreht."""
        at = anchor_cell(piece, air, floor)
        if at is None:
            self.ctx.warn(f"{kind}/{v}: kein Platz für den Anker")
            return
        number = self.numbers.of(kind, v)
        piece.put(at, anchor_state(number))
        mx, mz = piece.middle
        self.anchors[number] = [kind, v, *(int(a + o) for a, o in zip(at, piece.origin)), mx + piece.origin[0], mz + piece.origin[2]]

    def _crossways(self, kind: str, v: int, piece: Piece) -> None:
        """Merkt sich, was mit einem eigenen Zustand quer steht (Gitter, Pendel): Den dreht der Generator nicht mit, das holt das Script nach."""
        s = piece.structure
        across = [i for i, block in enumerate(s.palette) if any(k == "kaw:axis" for k, _ in block[1])]
        spots = np.argwhere(np.isin(s.blocks, across)) + np.array(piece.origin) if across else []
        if len(spots):
            self.across.setdefault(self.numbers.of(kind, v), []).extend(int(n) for n in spots.ravel())

    def _hush(self, kind: str, v: int, mason, origin, cells, pieces: list, rim: int, floor: int) -> None:
        """Legt über jedes offene Stück Erde den Platzhalter, damit dort nichts wächst, und merkt sich, in welchen Lagen er liegt."""
        names = [name for name, _ in mason.palette]
        # 0 nichts, 1 Luft, 2 Pflanze, 3 Erde, 4 Mauerwerk, 5 Laub (darunter wächst es weiter)
        code = np.array([1 if n == "minecraft:air" else 5 if "leaves" in n else 3 if SOIL.search(n) else 2 if PLANT.search(n) else 4 for n in names] + [0], np.int8)[mason.table[cells]]
        code = np.pad(code, ((rim, rim), (0, 0), (rim, rim)))
        layers, known = [], (code > 0).any(axis=1)
        near = known.copy()
        for _ in range(3):
            near[1:] |= near[:-1].copy(); near[:-1] |= near[1:].copy(); near[:, 1:] |= near[:, :-1].copy(); near[:, :-1] |= near[:, 1:].copy()
        for x, z in np.argwhere(near & ~known):
            pieces[0].put((int(x), floor - pieces[0].low, int(z)), HUSH)
            layers.append(floor)
        for x, z in np.argwhere(known):
            column = code[x, :, z]
            top = int(np.flatnonzero(column)[-1])
            while top >= 0 and column[top] in (1, 5):
                top -= 1
            # (wo der Bauplan unter der Luft nichts sagt, liegt das Land, wie es ist)
            y = top
            while y >= 0 and column[y] == 2:
                y -= 1
            if y >= 0 and column[y] == 4:
                continue
            level = top + 1 + origin[1]
            piece = next((p for p in pieces if p.low <= level < p.low + p.size[1]), None)
            at = piece and (int(x), level - piece.low, int(z))
            if piece and (piece.structure.blocks[at] < 0 or piece.structure.palette[piece.structure.blocks[at]][0] == "minecraft:air"):
                piece.put(at, HUSH)
                layers.append(level)
        if layers:
            self.hushed[self.numbers.of(kind, v)] = [min(layers), max(layers)]

    def _land(self, kind: str, wanted: set):
        """Schreibt alle Vorlagen einer Art. Gibt zurück, was daraus ein Bauwerk macht: `f(Name, Spielarten)`."""
        ground = self.sites[kind]["ground"]
        sea, base = ground == "water", ground_layer(ground)
        found = list(self._samples(kind))
        low = min(o[1] for _, _, o, _, _, _ in found)
        high = max(o[1] + c.shape[1] - 1 for _, _, o, c, _, _ in found)
        if sea:
            base = low
        above, below = [], []
        for v, _, origin, cells, mason, air in found:
            # (die oberste Lage ist leer: Dort sitzt der Drehpunkt, und nach ihm bleibt Luft)
            rim = max(0, min(RIM, (WIDEST - max(cells.shape[0], cells.shape[2])) // 2)) if ground in ("land", "rock") else 0
            top, pieces = Piece(mason, origin, cells, base, high + 1, rim), []
            mx, mz = top.middle
            self._anchored(kind, v, top, air, 1 if not sea else -low)
            top.put((mx, top.size[1] - 1, mz), JIGSAW, jigsaw("minecraft:water" if ground == "seabed" else "minecraft:air"))
            self._crossways(kind, v, top)
            if ground == "rock":
                self._visible(kind, v, top)
            if low < base:
                under = Piece(mason, origin, cells, low - 1, base - 1, rim)
                self._crossways(kind, v, under)
                pieces.append(under)
            if ground in ("land", "rock"):
                self._hush(kind, v, mason, origin, cells, [top, *pieces], rim, base + 1)
            for under in pieces:
                self._hinge(kind, v, under)
            above.append(self._save(f"{kind}_{v}", top.structure, top.size[1] - 1, "minecraft:water" if ground == "seabed" else "minecraft:air") if v in wanted else None)
            below += [self._save(f"{kind}_{v}_below", p.structure) if v in wanted else None for p in pieces]
        projection = {"seabed": "ocean_floor", "water": None}.get(ground, "world_surface")

        def structure(name: str, variants) -> None:
            # (mit dem Land gemessen zählt die unterste Lage, ohne der Drehpunkt: Er sitzt ganz oben)
            self._json(name, MARK + name, [above[v] for v in variants], _at(SEA + high + 2) if sea else _at(0), projection, "none" if sea else "beard_box")
            if below:
                self._json(f"{name}_below", MARK + name, [below[v] for v in variants], _at(low - 1 - base), projection, "none")
            else:
                self._json(f"{name}_below", MARK + name, ["kaw/gen/leer"] * len(variants), _at(280), None, "none")
        return structure

    def _hinge(self, kind: str, v: int, under: Piece) -> None:
        """Setzt den Drehpunkt eines Kellers so weit oben ein, wie es geht: In seiner Höhe fragt das Spiel nach dem Biom, und tiefer im Fels liegen Üppige Höhlen und Tropfsteinhöhlen.
        Dort fände der Keller sein Biom nicht, und das Haus darüber stünde ohne ihn da. Nach dem Drehpunkt ist dort wieder, was hingehört: Luft oder ein Block ohne Zustände."""
        s, (mx, mz) = under.structure, under.middle
        for y in range(under.size[1] - 1, -1, -1):
            at, cell = (mx, y, mz), int(s.blocks[mx, y, mz])
            name, states = s.palette[cell] if cell >= 0 else ("minecraft:stone", ())
            if not states and at not in s.block_entities and (s.water is None or not s.water[at]) and name.startswith("minecraft:"):
                under.put(at, JIGSAW, jigsaw(name))
                if y < under.size[1] - 12:
                    self.ctx.warn(f"{kind}/{v}: Drehpunkt des Kellers {under.size[1] - 1 - y} Blöcke unter der Erde")
                return

    def _visible(self, kind: str, v: int, top: Piece) -> None:
        """Von einem Stollen sieht man oben nur das Brunnenhaus, von der Gruft nur die Kapelle: Bloß dort (und zwei Blöcke ringsum) braucht es ein Stück und ebenes Land."""
        need = (top.cells >= 0).any(axis=1)
        for _ in range(2):
            need[1:] |= need[:-1].copy(); need[:-1] |= need[1:].copy(); need[:, 1:] |= need[:, :-1].copy(); need[:, :-1] |= need[:, 1:].copy()
        top.structure.need = need
        across, along, order = tiles(top.size[0], top.size[2], need)
        if len(order) < len(across) * len(along):
            (x0, x1), (z0, z1) = ((min(s[0] for s in side), max(s[1] for s in side) - 1) for side in ([across[i] for i, _ in order], [along[j] for _, j in order]))
            self.tops[self.numbers.of(kind, v)] = [int(n) for n in (x0 + top.origin[0], z0 + top.origin[2], x1 + top.origin[0], z1 + top.origin[2])]

    def _deep(self, kind: str, wanted: set):
        from .siterules import DEEP
        found = list(self._samples(kind))
        low = min(o[1] for _, _, o, _, _, _ in found)
        high = max(o[1] + c.shape[1] - 1 for _, _, o, c, _, _ in found)
        files = []
        for v, _, origin, cells, mason, air in found:
            piece = Piece(mason, origin, cells, low - 1, high)
            mx, mz = piece.middle
            self._anchored(kind, v, piece, air, 1 - low)
            piece.put((mx, 0, mz), JIGSAW, jigsaw("minecraft:stone"))
            self._crossways(kind, v, piece)
            files.append(self._save(f"{kind}_{v}", piece.structure) if v in wanted else None)
        a, b = DEEP[kind]
        lowest, highest = self.depths[kind] = [a + low, min(b, 8) + low]
        return lambda name, variants: self._json(name, MARK + name, [files[v] for v in variants], {"type": "uniform", "min": {"absolute": lowest}, "max": {"absolute": highest}}, None, "none")

    def _tag(self, tags: dict) -> None:
        """Jedes Biom trägt je Bauwerk, das dort stehen darf, ein Merkmal: So gehorcht der Generator genau unserer Liste."""
        folder = self.ctx.bp / "biomes"
        for biome in sorted(set(tags) | {f"minecraft:{f.stem[3:]}" for f in folder.glob("mc_*.json")}):
            space, _, name = biome.partition(":")
            file = folder / (f"mc_{name}.json" if space == "minecraft" else f"{name}.json")
            if not file.exists():
                continue            # (eigene Biome treten ganz an seine Stelle, oder es gehört in eine andere Welt)
            data = json.loads(file.read_text(encoding="utf-8"))
            own = data["minecraft:biome"]["components"].setdefault("minecraft:tags", {"tags": []})
            # (liegt die Datei schon vom letzten Mal da, trägt sie die Merkmale bereits)
            own["tags"] = [*(t for t in own["tags"] if not t.startswith(MARK)), *sorted(tags.get(biome, ())), MARK + "any"]
            self.ctx.write("bp", f"biomes/{file.name}", data)


def write(ctx, source, mason, sites, names, rules, translate) -> None:
    puzzle = Puzzle(ctx, source, mason, sites, names, rules, translate)
    table = puzzle.write()
    ctx.write("bp", "scripts/world/generated/puzzle.js", "// Umgewandelt aus der Java-Mod (tools/kaw/puzzle.py) – nicht von Hand ändern.\n"
              f"export const PUZZLE = {json.dumps(table, ensure_ascii=False, separators=(',', ':'))};\n")
    # (nur für die Proben: wo die Stücke einer geteilten Vorlage beginnen)
    ctx.write("bp", "scripts/world/generated/pieces.js", f"export const PIECES = {json.dumps(puzzle.corners, separators=(',', ':'))};\n")
    ctx.report(f"Weltgenerator: {len(puzzle.anchors)} Vorlagen mit Anker, {puzzle.files} Dateien, {puzzle.bytes / 1e6:.1f} MB")
