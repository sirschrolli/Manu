"""Die Siedlung: Aus dem Export der Java-Mod (`export/bauplaene.tar.xz`, geschrieben von `gametest/BedrockTown.java`) werden Tabellen für die Scripts.

  scripts/data/ground.js       was jeder eigene Block für einen Fußgänger ist (frei, begehbar, Mauer, Tür …) – für core/walk.js
  scripts/data/town_plans.js   alle Entwürfe aller Gebäude: Blöcke in Baureihenfolge, Baustoffe, Betten, Truhe, Arbeitsplatz, Eingang
  scripts/data/town_royal.js   die Königsburg (300 × 300 Blöcke), in Abschnitte zu 16 × 16 Säulen geteilt
  scripts/data/town_trades.js  die Angebote aller Händler
  scripts/data/town_goods.js   was ein Gegenstand als Baustoff, als Essen und auf dem Markt wert ist, und sein Bild
  structures/kaw/town/*.mcstructure   Blöcke, deren Farbe oder Inhalt kein Script setzen kann (Betten, Banner, Töpfe), je Drehung
und hängt den Menschen das Liegen und Sitzen an (rp/entity).

Baupläne stehen in Bauplankoordinaten wie in Java: x nach rechts, y nach oben (0 = Fußboden, eine Lage über dem Gelände), z nach hinten; die Tür
zeigt nach −z. Gedreht wird im Script; die Zustände der Blöcke gibt es in allen vier Drehungen fertig."""
from __future__ import annotations

import io
import json
import re
import tarfile
import zlib
from pathlib import Path

import numpy as np

from . import dazu_kampf, vanilla
from .blockrules import java_tag
from .common import BEDROCK, MOD
from .mcstructure import Structure, byte
from .vanillastates import parse, translate

ARCHIVE = BEDROCK / "export/bauplaene.tar.xz"
ICONS = Path(__file__).with_name("vanilla_icons.json")
#: So viele der ersten Entwürfe werden nicht mehr gebaut (die schlichten Häuser von einst, siehe Blueprints.retired); alte Welten gibt es hier nicht
RETIRED = {"house": 4, **dict.fromkeys(("lumber_hut", "storehouse", "well", "smithy", "mine", "market", "tavern", "townhouse", "barracks", "map_house", "throne_hall", "jail", "inn",
                                        "glassworks"), 1)}
#: Ziffern für die langen Reihen: druckbare Zeichen ohne Anführungszeichen und Rückstrich
DIGITS = "".join(chr(c) for c in range(35, 127) if c != 92)
BASE = len(DIGITS)


def digits(value: int, width: int) -> str:
    out = ""
    for _ in range(width):
        out = DIGITS[value % BASE] + out
        value //= BASE
    if value:
        raise ValueError("zu groß für so wenige Ziffern")
    return out


def js(value) -> str:
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))


# ---------------------------------------------------------------------------------------------------------------- Boden
#: Was core/walk.js unterscheidet (dieselben Nummern stehen dort)
FREE, FULL, WALL, DOOR, GATE, BAD, WATER, SLAB, LOW, CLIMB = range(10)


def ground(ctx) -> dict:
    """Jeder eigene Block, der nicht einfach ein voller Block ist: Kennung ohne Namensraum -> Art."""
    found = {}
    for file in sorted((ctx.bp / "blocks").glob("*.json")):
        block = json.loads(file.read_text(encoding="utf-8"))["minecraft:block"]
        name = block["description"]["identifier"].split(":")[1]
        parts = [block.get("components", {})] + [p.get("components", {}) for p in block.get("permutations", [])]
        boxes = [p["minecraft:collision_box"] for p in parts if "minecraft:collision_box" in p]
        if re.search(r"(?<!trap)door$", name):
            found[name] = DOOR
        elif name.endswith("_fence_gate"):
            found[name] = GATE
        elif name.endswith("_slab"):
            found[name] = SLAB
        elif not boxes or name.endswith("_stairs"):
            continue                                       # ein voller Block – oder eine Treppe, über die man wie über Blöcke geht
        elif name in ("dungeon_spikes", "thorn_hedge", "bramble", "abyss_rift", "void_rift"):
            found[name] = BAD
        else:
            kind = []
            for box in boxes:
                if box is False or box == []:
                    kind.append(FREE)
                    continue
                if box is True:
                    kind.append(FULL)
                    continue
                shapes = box if isinstance(box, list) else [{"min": [box["origin"][0] + 8, box["origin"][1], box["origin"][2] + 8],
                                                             "max": [box["origin"][0] + 8 + box["size"][0], box["origin"][1] + box["size"][1], box["origin"][2] + 8 + box["size"][2]]}]
                top = max(s["max"][1] for s in shapes)
                middle = [s for s in shapes if s["min"][0] <= 6 and s["max"][0] >= 10 and s["min"][2] <= 6 and s["max"][2] >= 10]
                floor = max((s["max"][1] for s in middle), default=0)
                wide = any(s["max"][0] - s["min"][0] >= 13 and s["max"][2] - s["min"][2] >= 13 and s["max"][1] >= 14 for s in shapes)
                kind.append(FREE if top <= 3 else FULL if wide and top <= 16 else LOW if 6 <= floor <= 9 and top <= 9 else WALL)
            worst = next(k for k in (WALL, LOW, FULL, FREE) if k in kind)
            if worst != FULL:
                found[name] = worst
    return found


# ---------------------------------------------------------------------------------------------------------------- Baupläne
class Plans:
    def __init__(self, ctx):
        self.ctx, self.names, self.states, self.palette, self.keys = ctx, [], [], [], {}
        self.specials = 0

    def number(self, table: list, value) -> int:
        if value not in table:
            table.append(value)
        return table.index(value)

    def state(self, block) -> str:
        """Die Zustände eines Blocks als „0=north,3=true“ (vorn die Nummer des Namens)."""
        return ",".join(f"{self.number(self.states, k)}={str(v).lower() if isinstance(v, bool) else v}" for k, v in sorted(block.states.items()))

    def special(self, four, props) -> str | None:
        """Blöcke mit Daten, die kein Script setzen kann, liegen als kleine Bauwerke bei (Nummer der Drehung am Ende)."""
        kind = (four[0].entity or {}).get("id")
        if kind not in ("Bed", "Banner", "FlowerPot"):
            return None
        data = four[0].entity
        if kind == "FlowerPot" and "PlantBlock" not in data:
            return None
        plant = data.get("PlantBlock")
        what = {"Bed": lambda: f"bed_{data['color'][1]}_{props['part']}_{props['facing']}",
                "Banner": lambda: f"{four[0].name.split(':')[1]}_{data['Base']}_{props.get('facing', props.get('rotation'))}",
                "FlowerPot": lambda: f"pot_{plant.name.split(':')[1]}"}[kind]()
        for turn, block in enumerate(four):
            file = self.ctx.bp / f"structures/kaw/town/{what}_{turn}.mcstructure"
            if file.exists():
                continue
            entity = ({"id": "Bed", "color": byte(data["color"][1]), "isMovable": byte(1)} if kind == "Bed" else
                      {k: v for k, v in data.items()} if kind == "Banner" else
                      {"id": "FlowerPot", "PlantBlock": {"name": plant.name, "states": {k: byte(v) if isinstance(v, bool) else v for k, v in plant.states.items()},
                                                         "version": (1 << 24) | (26 << 16) | (70 << 8)}})
            Structure(np.zeros((1, 1, 1), np.int32), [block.key], None, {(0, 0, 0): entity}).write(file)
            self.specials += 1
        return what

    @staticmethod
    def mates(name: str, props: dict) -> list:
        """Wo die anderen Teile eines mehrteiligen Blocks stehen (in Bauplankoordinaten)."""
        if name.endswith("_bed") and "part" in props:
            x, z = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[props["facing"]]
            return [[x, 0, z]] if props["part"] == "foot" else [[-x, 0, -z]]
        if props.get("half") in ("lower", "upper"):
            return [[0, 1, 0]] if props["half"] == "lower" else [[0, -1, 0]]
        if props.get("part") in ("lower", "middle", "upper"):
            own = ("lower", "middle", "upper").index(props["part"])
            return [[0, k - own, 0] for k in range(3) if k != own]
        return []

    def entry(self, java: dict) -> int:
        key = json.dumps(java, sort_keys=True)
        if key not in self.keys:
            four = [translate(self.ctx, s) for s in java["states"]]
            name, props = parse(java["states"][0])
            states = [self.state(b) for b in four]
            if len(set(states)) == 1:
                states = states[:1]
            flags = ("a" if java.get("air") or four[0].name == "minecraft:air" else "") + ("p" if java.get("plant") else "") + ("t" if java.get("traps") else "") + \
                    ("w" if any(b.water for b in four) else "")
            item = [self.number(self.names, four[0].name), java["material"], flags, *states]
            extra = {}
            if mates := self.mates(name, props):
                extra["m"] = mates
            if special := self.special(four, props):
                extra["s"] = special
            if name.endswith(("wheat", "carrots", "potatoes", "beetroots", ":barley", ":cabbages", ":onions", ":garlic", ":tomatoes", ":hops", ":grapes")) and "age" in props:
                extra["c"] = 1
            if "item" in java:                                            # kostbar: genau dieser Gegenstand muss im Lager liegen
                extra["i"] = vanilla.name(java["item"])
            if extra:
                item.append(extra)
            self.keys[key] = len(self.palette)
            self.palette.append(item)
        return self.keys[key]

    def plan(self, data: dict) -> dict:
        x0, y0, z0, x1, y1, z1 = data["bounds"]
        table = [self.entry(e) for e in data["palette"]]
        cells = np.array(data["blocks"], np.int64).reshape(-1, 4)
        x0, y0, z0 = min(x0, int(cells[:, 0].min())), min(y0, int(cells[:, 1].min())), min(z0, int(cells[:, 2].min()))
        sx, sz = x1 - x0 + 1, z1 - z0 + 1
        blocks = "".join(digits(((y - y0) * sz + (z - z0)) * sx + (x - x0), 3) + digits(table[p], 2) for x, y, z, p in cells.tolist())
        columns = lambda list_: "".join(digits((z - z0) * sx + (x - x0), 2) for x, _, z in list_)  # noqa: E731
        for name in ("footprint", "yard"):
            if any(c[1] != 0 for c in data[name]):
                raise ValueError(f"{data['type']} {data['design']}: {name} nicht auf Höhe 0")
        base = translate(self.ctx, data["foundation"])
        out = {"n": data["design"], "box": [x0, y0, z0, x1, y1, z1], "cost": data["costs"], "b": blocks, "f": columns(data["footprint"]), "y": columns(data["yard"]),
               "base": base.name + ("|" + self.state(base) if base.states else ""), "beds": data["beds"], "chest": data.get("chest"), "work": data.get("work"), "door": data["entrance"]}
        if data["marks"]:
            out["marks"] = data["marks"]
        if data["anchors"]:
            out["at"] = data["anchors"]
        # der Fingerabdruck: Ändert eine spätere Fassung den Entwurf, erkennt sie Häuser, die nach dem alten stehen
        out["print"] = zlib.crc32((blocks + js([self.palette[i] for i in table])).encode()) or 1
        return out


# ---------------------------------------------------------------------------------------------------------------- Die Königsburg
#: Seitenlänge eines Abschnitts (wie PART in scripts/town/parts.js; dort steht, warum ein Block manchmal erst mit einem späteren Abschnitt kommt)
PART = 16
#: Was erst hält, wenn die Wand dahinter oder der Boden darunter steht (dieselbe Liste wie HANGS in scripts/town/parts.js)
HANGS = re.compile(r"torch|ladder|door|lantern|chain|candle|carpet|banner|bed$|_sign|button|lever|plate|rail$|flower_pot|sapling|bell|vine|tripwire|water|wheat|carrots|potatoes|beetroot|grass$|fern|tulip|bush"
                   r"|flower|poppy|dandelion|orchid|allium|bluet|daisy|lily|peony|lilac|barley|cabbage|onion|garlic|tomato|hops|grape|chandelier|gravel|sand$|:(glow_)?frame$|skull|_head$|cocoa|lichen|amethyst_bud|coral_fan|snow_layer")
SIDES = ((1, 0), (-1, 0), (0, 1), (0, -1))


def snake(wide: int, deep: int) -> list[list[int]]:
    """Reihenfolge der Abschnitte: von der Vorderseite nach hinten, Reihe um Reihe hin und her."""
    rank = [[0] * wide for _ in range(deep)]
    for n in range(wide * deep):
        j, i = divmod(n, wide)
        rank[j][wide - 1 - i if j % 2 else i] = n
    return rank


def royal(plans: Plans, data: dict) -> dict:
    """Die Königsburg: ein fertiger großer Plan. Jeder Abschnitt ist eine Reihe von Blöcken in Baureihenfolge, je Lauf sechs Ziffern:
    Stelle im Abschnitt (mit einem Rand von einem Abschnitt ringsum), Länge nach rechts, Block."""
    x0, y0, z0, x1, y1, z1 = data["bounds"]
    wide, deep = -(-(x1 - x0 + 1) // PART), -(-(z1 - z0 + 1) // PART)
    rank, table = snake(wide, deep), [plans.entry(e) for e in data["palette"]]
    names = [plans.names[plans.palette[i][0]] for i in table]
    air = ["a" in plans.palette[i][2] for i in table]
    loose, wet = [bool(HANGS.search(n)) for n in names], [n in ("minecraft:water", "minecraft:flowing_water") for n in names]
    mates = [plans.palette[i][-1].get("m", []) if isinstance(plans.palette[i][-1], dict) else [] for i in table]
    cells = {}
    for run in data["runs"].split(","):
        x, y, z, p, n = map(int, run.split())
        for k in range(n):
            cells[x + k, y, z] = p
    if (n := sum(not air[p] for p in cells.values())) != data["count"]:      # (Luft: ausgehobene Keller, der Graben)
        raise ValueError(f"Königsburg: {n} statt {data['count']} Blöcke")

    def part(x, z):
        return rank[(z - z0) // PART][(x - x0) // PART] if x0 <= x <= x1 and z0 <= z <= z1 else -1

    def own(x, y, z):
        """Der letzte Abschnitt, in dem etwas Festes steht, an dem dieser Block hängen könnte."""
        best = part(x, z)
        for dx, dz in SIDES:
            other = part(x + dx, z + dz)
            if other > best and (p := cells.get((x + dx, y, z + dz))) is not None and not loose[p] and not air[p]:
                best = other
        return best

    def goal(x, y, z, p):
        if wet[p]:                                                        # Wasser erst, wenn ringsum alles steht: Es liefe sonst davon
            return max(part(x + dx, z + dz) for dx in (-PART, 0, PART) for dz in (-PART, 0, PART))
        if not loose[p]:
            return part(x, z)
        best = own(x, y, z)
        for step in (1, -1):                                              # eine Kette, eine Ranke: alles, was übereinander hängt, zugleich
            k = y + step
            while (q := cells.get((x, k, z))) is not None and loose[q] and not wet[q]:
                best, k = max(best, own(x, k, z)), k + step
        return max([best, *(own(x + dx, y + dy, z + dz) for dx, dy, dz in mates[p])])

    parts = [{"cells": [], "foot": [], "need": [0, 0, 0], "goods": {}} for _ in range(wide * deep)]
    for (x, y, z), p in cells.items():
        parts[goal(x, y, z, p)]["cells"].append((wet[p], y, loose[p], z, x, table[p]))
    flat = data["footprint"]
    for x, z in zip(flat[::2], flat[1::2]):
        parts[part(x, z)]["foot"].append((z, x))
    out, totals, reach = [], [0, 0, 0], 3 * PART
    for n, one in enumerate(parts):
        j, i = divmod(n, wide)
        px, pz = x0 + (wide - 1 - i if j % 2 else i) * PART, z0 + j * PART
        text, last = [], None
        for _, y, _, z, x, p in sorted(one["cells"]):
            if last and last[1:4] == [y, z, p] and last[0] + last[4] == x and last[4] < BASE:
                last[4] += 1
            else:
                text.append(last := [x, y, z, p, 1])
            *_, extra = plans.palette[p]
            material = plans.palette[p][1]
            if isinstance(extra, dict) and "i" in extra:
                one["goods"][extra["i"]] = one["goods"].get(extra["i"], 0) + 1
            elif material >= 0 and "a" not in plans.palette[p][2]:
                one["need"][material] += 1
        one["need"][1] += len(one["foot"])                                # das Fundament: eine Einheit Stein je Säule
        totals = [a + b for a, b in zip(totals, one["need"])]
        packed = "".join(digits(((y - y0) * reach + z - pz + PART) * reach + x - px + PART, 3) + digits(length - 1, 1) + digits(p, 2) for x, y, z, p, length in text)
        out.append([px, pz, len(one["cells"]), one["need"], packed, "".join(digits((z - pz) * PART + x - px, 2) for z, x in sorted(one["foot"])), *([one["goods"]] if one["goods"] else [])])
    if totals != data["costs"]:
        raise ValueError(f"Königsburg: Baustoffe {totals} statt {data['costs']}")
    stride = max(1, len(flat) // 2 // 400)
    base = translate(plans.ctx, data["foundation"])
    return {"box": data["bounds"], "cost": data["costs"], "n": data["count"], "beds": data["beds"], "door": data["entrance"], "base": base.name, "sample": [[flat[2 * k], flat[2 * k + 1]] for k in range(0, len(flat) // 2, stride)],
            "parts": out}


# ---------------------------------------------------------------------------------------------------------------- Waren
class Goods:
    COLORS = vanilla.COLORS

    def __init__(self, ctx):
        self.ctx, self.special = ctx, {}
        self.known = {json.loads(f.read_text(encoding="utf-8"))["minecraft:item"]["description"]["identifier"] for f in (ctx.bp / "items").rglob("*.json")}
        self.blocks = {f"{MOD}:{f.stem}" for f in (ctx.bp / "blocks").glob("*.json")}
        self.icons = json.loads(ICONS.read_text(encoding="utf-8"))
        for old, new in vanilla.RENAMED.items():                          # die Liste nennt die Java-Namen
            if old[10:] in self.icons:
                self.icons.setdefault(new[10:], self.icons[old[10:]])
        self.used = set()

    def loot(self, name: str, entry: dict) -> str:
        """Gegenstände, die ein Script nicht selbst machen kann (Farbe eines Betts, Pfeile mit Trank), kommen aus einer kleinen Beutetabelle."""
        if name not in self.special:
            self.special[name] = True
            self.ctx.write("bp", f"loot_tables/{MOD}/trade/{name}.json", {"pools": [{"rolls": 1, "entries": [{"type": "item", "weight": 1, **entry}]}]})
        return name

    #: Trankpfeile: die Nummer der Wirkung in Bedrock (Trank + 1)
    ARROWS = {"night_vision": 6, "long_night_vision": 7, "invisibility": 8, "long_invisibility": 9, "leaping": 10, "fire_resistance": 13, "swiftness": 15, "slowness": 18, "water_breathing": 20,
              "healing": 22, "strong_healing": 23, "harming": 24, "strong_harming": 25, "poison": 26, "regeneration": 29, "strength": 32, "weakness": 35, "slow_falling": 41}

    def stack(self, java: dict | None):
        """Ein Stapel als [Kennung, Anzahl, Besonderes]; None für nichts."""
        if not java:
            return None
        name, count, parts = java["id"], java.get("count", 1), java.get("components", {})
        plain, more = name.split(":")[1], {}
        for color in self.COLORS:
            for kind in ("banner", "bed"):
                if name == f"minecraft:{color}_{kind}":
                    number = self.COLORS.index(color)
                    more["l"] = self.loot(f"{color}_{kind}", {"name": f"minecraft:{kind}", "functions": [{"function": "set_data", "data": 15 - number if kind == "banner" else number}]})
                    self.used.add(plain)
                    return [f"minecraft:{kind}", count, {**more, "i": plain}]
        if name == "minecraft:tipped_arrow":
            potion = parts["minecraft:potion_contents"]["potion"].split(":")[1]
            more["l"] = self.loot(f"arrow_{potion}", {"name": "minecraft:arrow", "functions": [{"function": "set_data", "data": self.ARROWS[potion]}]})
            return ["minecraft:arrow", count, {**more, "p": potion}]
        if name in ("minecraft:potion", "minecraft:splash_potion"):
            potion = parts["minecraft:potion_contents"]["potion"].split(":")[1]
            more["l"] = self.loot(f"{plain}_{potion}", {"name": name, "functions": [{"function": "set_potion", "id": {"night_vision": "nightvision", "long_night_vision": "long_nightvision"}.get(potion, potion)}]})
            self.used.add("potion")
            return [name, count, {**more, "p": potion}]
        if name == "minecraft:filled_map":
            self.used.add("filled_map")
            return ["minecraft:filled_map", count, {"n": parts["minecraft:item_name"]["translate"]}]
        if name == "minecraft:written_book":
            return ["minecraft:written_book", count, {"n": parts["minecraft:item_name"]["translate"]}]
        if name == f"{MOD}:recipe_card":
            return [name, count, {"dish": parts[f"{MOD}:dish"]}]
        if name == f"{MOD}:stained_window":
            state = parts.get("minecraft:block_state", {})
            more["window"] = [state.get("pattern"), state.get("ground"), state.get("figure")]
        for key in ("minecraft:enchantments", "minecraft:stored_enchantments"):
            if key in parts:
                more["e"] = {k.split(":")[1]: v for k, v in parts[key].items()}
        if "minecraft:dyed_color" in parts:
            more["c"] = parts["minecraft:dyed_color"]
        if f"{MOD}:fish_bag" in parts:
            more["bag"] = parts[f"{MOD}:fish_bag"]["level"]
        known = vanilla.name(name)
        if known.startswith(MOD) and known not in self.known and known not in self.blocks:
            self.ctx.warn(f"Handel: {known} gibt es (noch) nicht")
        if known.startswith("minecraft:"):
            self.used.add(known.split(":")[1])
        return [known, count, more] if more else [known, count]

    def offer(self, java: dict) -> list:
        """[gibt, Münzen, bekommt, Münzen, Besonderes]"""
        out = [self.stack(java.get("give")), java["giveCoins"], self.stack(java.get("get")), java["getCoins"]]
        return out + [java["special"]] if "special" in java else out

    def swap(self, java: dict) -> list:
        """Tausch der Umbrer: [Preis, zweiter Preis, Ware, wie oft]"""
        return [self.stack(java.get("a")), self.stack(java.get("b")), self.stack(java.get("get")), java["uses"]]


def trades(goods: Goods, offers: dict) -> dict:
    """Alle Angebote; gleiche stehen nur einmal da, jede Spielart nennt ihre Nummern."""
    table, numbers = [], {}

    def number(offer):
        key = js(offer)
        if key not in numbers:
            numbers[key] = len(table)
            table.append(offer)
        return numbers[key]

    # Den Spektralpfeil des Pfeilmachers gibt es in Bedrock nicht: Als gewöhnlicher stünde er noch einmal da, halb so viele für fast das Doppelte
    gone = lambda o: (o.get("get") or {}).get("id") == "minecraft:spectral_arrow"  # noqa: E731
    lists = lambda variants, make: [[number(make(o)) for o in v if not gone(o)] for v in variants]  # noqa: E731
    kinds = {}
    for name, offers_ in offers["citizen"].items():
        kinds["citizen/" + name] = lists([offers_], goods.offer)
    for group in ("villager", "traveler", "mermaid"):
        for name, variants in offers[group].items():
            if any(variants):
                kinds[f"{group}/{name}"] = lists(variants, goods.offer)
    kinds["wanderer"] = lists(offers["wanderer"], goods.offer)
    for name in ("dungeon_trader", "archaeologist"):
        kinds[name] = lists([offers[name]], goods.offer)
    for name, variants in offers["umbrer"].items():
        if any(variants):
            kinds["umbrer/" + name] = lists(variants, goods.swap)
    return {"offers": table, "kinds": {k: v if any(a != v[0] for a in v) else v[:1] for k, v in kinds.items()}}


def worth(goods: Goods, java: dict) -> dict:
    """Baustoffe, Nährwerte und Marktposten nach der Kennung in Bedrock (Fische erkennt das Script am Namen)."""
    out = {"material": {}, "food": {}, "market": {}}
    for name, value in java.items():
        known = vanilla.name(name)
        if ":fish_" in name or known.startswith(MOD) and known not in goods.known and known not in goods.blocks:
            continue
        for key in out:
            if key in value:
                out[key][known] = value[key]
        if known.startswith("minecraft:"):
            goods.used.add(known.split(":")[1])
    return out


#: Menschen (und Umbrer), die sich hinlegen und setzen können: Bewegungen aus rp/animations/siedlung.animation.json, geschaltet mit der Eigenschaft „rest“
RESTING = ("citizen", "villager", "traveler", "caravan_leader", "dungeon_trader", "archaeologist", "wanderer", "guild_herald", "umbrer")


def headwear(ctx, name: str) -> None:
    """Hut und Krempe gehören im Modell zum Kopf (alles, was am Kopf keine Haut ist): Hier bekommen sie einen eigenen Knochen, damit man sie abnehmen kann."""
    file = ctx.rp / f"models/entity/{name}.geo.json"
    data = json.loads(file.read_text(encoding="utf-8"))
    for shape in data["minecraft:geometry"]:
        bones = shape["bones"]
        head = next(b for b in bones if b["name"] == "head")
        worn = [c for c in head.get("cubes", ()) if c["uv"] != [0, 0]]
        if worn and not any(b["name"] == "headwear" for b in bones):
            head["cubes"] = [c for c in head["cubes"] if c["uv"] == [0, 0]]
            bones.insert(bones.index(head) + 1, {"name": "headwear", "parent": "head", "pivot": head["pivot"], "cubes": worn})
    file.unlink()                                                         # (vielleicht nur ein Verweis auf das Grundpaket)
    file.write_text(js(data), encoding="utf-8")


def resting(ctx) -> None:
    """Hängt Liegen und Sitzen an die Steuerung der Menschen (ihre Dateien schreibt der Schritt „entities“)."""
    for name in RESTING:
        file = ctx.rp / f"entity/{name}.entity.json"
        if not file.is_file():
            continue
        data = json.loads(file.read_text(encoding="utf-8"))
        look = data["minecraft:client_entity"]["description"]
        moves, when = look.setdefault("animations", {}), look["scripts"].setdefault("animate", [])
        # (ein Reisender nimmt zum Schlafen den Hut ab, in Java client/renderer/TravelerRenderer)
        wanted = [("lie", 1), ("sit", 2), *([("bareheaded", 1)] if name == "traveler" else [])]
        fresh = [(how, number) for how, number in wanted if f"people_{how}" not in moves]
        if not fresh:
            continue
        for how, number in fresh:
            moves[f"people_{how}"] = f"animation.kaw.people.{how}"
            when.append({f"people_{how}": f"query.property('kingdomsatwar:rest') == {number}"})
            if how == "bareheaded":
                headwear(ctx, name)
        file.unlink()                                                     # (vielleicht nur ein Verweis auf das Grundpaket)
        file.write_text(js(data), encoding="utf-8")


def titles(ctx) -> dict:
    """„Gildenherold %s“: Namen über Wesen kann das Spiel nicht übersetzen, darum kennt das Script beide Sprachen."""
    out = {}
    for name in ("guild_herald", "dungeon_trader", "priest", "archaeologist", "traveler.pilgrim", "traveler.merchant", "traveler.mercenary"):
        out[name] = [[ctx.name(f"entity.{MOD}.{name}.titled{more}", code) for code in ("de_DE", "en_US")] for more in ("", "_female")]
    return out


#: Was auf der Theke des Marktstands liegt (Zustand kaw:goods: 0 leer, sonst die Warengruppe + 1; Reihenfolge wie GROUPS in scripts/town/market.js)
DISPLAY = (("minecraft:wheat", "minecraft:bread", "minecraft:cookie"), ("minecraft:carrot", "minecraft:apple", "minecraft:potato"), ("minecraft:beef_raw", "minecraft:porkchop_raw", "minecraft:chicken_raw"),
           ("minecraft:fish_raw", "minecraft:fish_salmon_raw", "minecraft:fish_clownfish_raw"), ("ale", "wine", "mead"), ("minecraft:leather", "minecraft:string", "minecraft:feather"),
           ("minecraft:coal", "minecraft:flint", "minecraft:stick"), ("pickled_beets", "smoked_ham", "preserved_berries"))
#: Die Plätze auf der Tischplatte: Pixel von links und von vorn (MarketStallRenderer), Drehung
PLACES = ((4.0, 3.6, -20), (8.0, 3.4, 17), (12.0, 3.6, 14), (4.5, 6.9, 11), (8.0, 7.1, 8), (11.5, 6.9, 5))


def counter(ctx) -> None:
    """Was ausliegt, sieht man auf der Theke des Marktstands: je Warengruppe sechs Waren, zu sehen nach dem Zustand kaw:goods."""
    path = "blocks/market_stall.json"
    if not (ctx.bp / path).is_file():
        return
    data = json.loads((ctx.bp / path).read_text(encoding="utf-8"))
    block, bones, visible, pictures = data["minecraft:block"], [], {}, {}
    for group, goods in enumerate(DISPLAY):
        name = f"goods{group}"
        visible[name] = f"q.block_state('kaw:goods') == {group + 1}"
        cubes = []
        for i, (left, front, turn) in enumerate(PLACES):
            x, z = 8 - left, front - 8
            cubes.append({"origin": [round(x - 2.2, 2), round(12.56 + i * 0.01, 2), round(z - 2.2, 2)], "size": [4.4, 0, 4.4], "pivot": [x, 12.56, z], "rotation": [0, turn, 0],
                          "uv": {"up": {"uv": [0, 0], "uv_size": [16, 16], "material_instance": f"g{group}_{i % 3}"}}})
        bones.append({"name": name, "pivot": [0, 0, 0], "cubes": cubes})
        for i, item in enumerate(goods):
            own = ":" not in item
            pictures[f"g{group}_{i}"] = {"render_method": "alpha_test_single_sided",
                                         "texture": ctx.terrain_texture(f"stall_{item.split(':')[-1]}", f"textures/kaw/item/{item}" if own else f"textures/items/{item[10:]}")}
    for file in sorted((ctx.rp / "models/blocks").glob("market_stall_lower_*.geo.json")):
        model = json.loads(file.read_text(encoding="utf-8"))
        shape = model["minecraft:geometry"][0]
        shape["bones"] = [b for b in shape["bones"] if not b["name"].startswith("goods")] + bones
        ctx.rewrite("rp", f"models/blocks/{file.name}", model)
    block["description"]["states"] |= {"kaw:goods": list(range(len(DISPLAY) + 1))}
    for parts in (block["components"], *(p["components"] for p in block.get("permutations", []))):
        shape = parts.get("minecraft:geometry")
        name = shape if isinstance(shape, str) else (shape or {}).get("identifier", "")
        if "_lower_" in name:
            parts["minecraft:geometry"] = {"identifier": name, "bone_visibility": visible}
        if "minecraft:material_instances" in parts:
            parts["minecraft:material_instances"] |= pictures
    ctx.rewrite("bp", path, data)


# Was der Architekt mit Blöcken von Minecraft macht (Namen in Bedrock; die Merkmale der Java-Mod verweisen dafür auf Merkmale von Minecraft)
PRECIOUS = ("coal iron gold diamond emerald lapis redstone copper".split(), """nether_gold_ore quartz_ore ancient_debris coal_block iron_block gold_block diamond_block emerald_block lapis_block redstone_block
  netherite_block raw_iron_block raw_gold_block raw_copper_block copper_block slime obsidian crying_obsidian undyed_shulker_box anvil chipped_anvil damaged_anvil beacon conduit enchanting_table ender_chest respawn_anchor
  lodestone tnt glowstone sea_lantern brewing_stand jukebox cauldron hopper blast_furnace iron_trapdoor bell golden_rail light_weighted_pressure_plate gilded_blackstone sculk_sensor calibrated_sculk_sensor sculk_shrieker
  sculk_catalyst heavy_core crafter dragon_egg amethyst_block beehive bee_nest cake creaking_heart""".split())
COLORS = "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split()
TERRAIN = """dirt grass_block coarse_dirt podzol mycelium dirt_with_roots mud muddy_mangrove_roots moss_block pale_moss_block crimson_nylium warped_nylium sand red_sand suspicious_sand suspicious_gravel gravel snow snow_layer
  powder_snow stone granite diorite andesite tuff deepslate netherrack basalt blackstone end_stone ice packed_ice blue_ice clay soul_sand soul_soil grass_path farmland calcite smooth_basalt magma""".split()
UNBUILDABLE = """mob_spawner trial_spawner vault budding_amethyst suspicious_sand suspicious_gravel end_portal_frame end_portal end_gateway portal structure_void bedrock barrier light_block command_block chain_command_block
  repeating_command_block structure_block jigsaw reinforced_deepslate""".split()


def architect(ctx) -> dict:
    """Was ein eigener Bauplan als kostbar, als Gelände und als nicht zu bauen ansieht (Merkmale kingdomsatwar:architect/…)."""
    own = lambda tag: sorted(v for v in java_tag(ctx, f"{MOD}:architect/{tag}") if v.startswith(f"{MOD}:"))
    ores, more = PRECIOUS
    vanilla_ores = [f"{deep}{ore}_ore" for ore in ores for deep in ("", "deepslate_")]
    full = lambda names: [f"minecraft:{name}" for name in names]
    return {"PRECIOUS": full([*vanilla_ores, *more, *(f"{c}_shulker_box" for c in COLORS)]) + own("precious"), "TERRAIN": full(TERRAIN) + own("terrain"), "UNBUILDABLE": full(UNBUILDABLE) + own("unbuildable")}


def run(ctx) -> None:
    resting(ctx)
    counter(ctx)
    ctx.write("bp", "scripts/data/ground.js", "// Erzeugt von tools/kaw/town.py: was eigene Blöcke für einen Fußgänger sind (Nummern siehe core/walk.js); alle anderen sind volle Blöcke.\n"
              f"export const GROUND = {js(ground(ctx))};\n")
    if not ARCHIVE.is_file():
        ctx.warn("Siedlung: kein Export (bedrock/export/bauplaene.tar.xz)")
        return
    with tarfile.open(ARCHIVE) as tar:
        files = {m.name: json.load(io.TextIOWrapper(tar.extractfile(m), "utf-8")) for m in tar if m.isfile()}
    plans, all_ = Plans(ctx), {}
    for name in sorted((n for n in files if n.startswith("plans/")), key=lambda n: (files[n]["type"], files[n]["design"])):
        data = files[name]
        if data["design"] >= RETIRED.get(data["type"], 0):
            all_.setdefault(data["type"], []).append(plans.plan(data))
    castle = royal(plans, files["royal.json"])                            # (zuletzt: ihre Blöcke kommen hinten an die Liste)
    ctx.write("bp", "scripts/data/town_royal.js", "// Erzeugt von tools/kaw/town.py aus dem Bauplan der Königsburg – nicht von Hand ändern. Aufbau: scripts/town/parts.js\n"
              f"export const ROYAL = {js(castle)};\n")
    ctx.write("bp", "scripts/data/town_plans.js", "// Erzeugt von tools/kaw/town.py aus den Bauplänen der Java-Mod – nicht von Hand ändern. Aufbau: scripts/town/plans.js\n"
              f"export const DIGITS = {js(DIGITS)};\nexport const NAMES = {js(plans.names)};\nexport const STATES = {js(plans.states)};\nexport const PALETTE = {js(plans.palette)};\n"
              f"export const PLANS = {js(all_)};\n")
    goods = Goods(ctx)
    dazu_kampf.deal(files["offers.json"])                                 # was es nur in Bedrock gibt
    table = trades(goods, files["offers.json"])
    ctx.write("bp", "scripts/data/town_trades.js", "// Erzeugt von tools/kaw/town.py: [gibt, Münzen, bekommt, Münzen, Besonderes]; bei Umbrern [Preis, zweiter Preis, Ware, wie oft]\n"
              f"export const OFFERS = {js(table['offers'])};\nexport const TRADERS = {js(table['kinds'])};\n")
    values = worth(goods, files["goods.json"])
    icons = {k: goods.icons[k].removeprefix("textures/") for k in sorted(goods.used) if k in goods.icons}
    missing = [k for k in goods.used if k not in goods.icons]
    if missing:
        ctx.warn(f"ohne Bild im Handel: {missing[:20]}")
    ctx.write("bp", "scripts/data/town_goods.js", "// Erzeugt von tools/kaw/town.py: Baustoff [Art, Einheiten], Nährwert, Marktposten [Stück, Bronze, Warengruppe], Bilder der Gegenstände von Minecraft\n"
              f"export const MATERIAL = {js(values['material'])};\nexport const FOOD = {js(values['food'])};\nexport const MARKET = {js(values['market'])};\nexport const ICONS = {js(icons)};\n"
              f"/** Titel der Leute mit festem Platz: Mann und Frau, je deutsch und englisch. */\nexport const TITLES = {js(titles(ctx))};\n"
              + "/** Für eigene Baupläne: was genau so im Lager liegen muss, was Gelände ist, was niemand nachbaut. */\n" + "".join(f"export const {name} = {js(ids)};\n" for name, ids in architect(ctx).items()))
    ctx.report(f"{sum(len(v) for v in all_.values())} Entwürfe, die Königsburg in {len(castle['parts'])} Abschnitten, {len(plans.palette)} Zustände, {plans.specials} kleine Bauwerke, {len(table['offers'])} Angebote")
