"""Blockzustände: Welche Zustände ein Block in Bedrock hat und wie sich jede Java-Eigenschaft darin wiederfindet – in beide Richtungen.

Vorwärts (`bedrock_state`) übersetzt, was in Bauwerken der Java-Mod steht. Rückwärts (`Layout.java`) fragt der Umwandler der Blöcke, wie ein
Bedrock-Zustand in Java aussieht (Modell, Form, Licht).

Regeln, soweit nichts anderes dasteht:
  facing (vier Seiten)  -> minecraft:cardinal_direction      facing (sechs Seiten), axis (x, y, z) -> minecraft:block_face
  half oben/unten       -> minecraft:vertical_half (Treppen, Falltüren)   half upper/lower, part -> minecraft:multi_block_part (0 = unten, Fuß)
  shape (Treppen)       -> minecraft:corner                  north, east … (Zäune, Scheiben, Mauern) -> minecraft:connection_north …
  alles andere          -> kaw:<name> mit denselben Werten   waterlogged, powered, distance fallen weg (Wasser steckt in Bedrock neben dem Block)
"""
from __future__ import annotations

import itertools
from functools import lru_cache

from .worlds import WORLDS

SIDES = ("north", "south", "west", "east")
FACES = ("up", "down", "north", "south", "west", "east")
CARDINAL, FACE, HALF, CORNER, PART = ("minecraft:cardinal_direction", "minecraft:block_face", "minecraft:vertical_half", "minecraft:corner",
                                      "minecraft:multi_block_part")
#: Diese Blöcke blicken beim Setzen wie der Spieler; alle anderen blicken ihn an
LOOK_ALONG = {"DoorBlock", "FenceGateBlock", "StairBlock", "AbstractBedBlock", "PeltRugBlock", "BoulderTrapBlock"}
#: Eigenschaften nur für die Technik von Java und der Wert, für den ihr Aussehen gilt
DROPPED = {"waterlogged": "false", "powered": "false", "distance": "7"}
#: Werte, die es hier nicht gibt, und was an ihrer Stelle steht: Das Kreuzfenster der Java-Mod fällt weg (keine Kreuze)
LEFT_OUT = {("stained_window", "pattern"): {"cross": "star"}}
#: Ranken und Tang: Java zählt 26 Alter, hier reichen acht (danach wächst die Spitze nicht weiter)
VINE_AGES = 8
#: Gras und Laub in der Farbe ihrer Gegend (Java: ShadowClient, FaeClient): Block -> eigene Welt, Farbe ihres Bioms. Eine eigene Welt hat in Bedrock nur ein Biom, darum trägt
#: der Block seine Gegend selbst: 0 = außerhalb dieser Welt, sonst ihre Nummer in WORLDS von 1 an (gesetzt von flora.py, scripts/worlds/shadow.js, fae.js und tint.js).
TINTED = {"shadow_grass": ("shadow_world", "grass_color"), "shadow_sprouts": ("shadow_world", "grass_color"), "shadow_leaves": ("shadow_world", "foliage_color"),
          "fae_grass": ("fae_realm", "grass_color"), "fae_sprouts": ("fae_realm", "grass_color")}
LAND = "kaw:land"


def _plain(value: str):
    """„true“ -> True, „3“ -> 3, „red“ -> „red“."""
    if value in ("true", "false"):
        return value == "true"
    return int(value) if value.isdigit() else value


class Rule:
    """Ein Stück der Übersetzung: `states` (Name -> Werte, der Standard zuerst), `forward(props) -> Zustände`, `back(Zustände) -> props`."""

    def __init__(self, states: dict, forward, back, traits: dict | None = None, own=True):
        self.states, self.forward, self.back, self.traits, self.own = states, forward, back, traits or {}, own


class Layout:
    def __init__(self, name: str, block: dict):
        self.name, self.block = name, block
        self.rules = list(_rules(name, block))
        self.states, self.traits, self.values = {}, {}, {}
        for rule in self.rules:
            self.values.update(rule.states)
            if rule.own:
                self.states.update(rule.states)
            for trait, value in rule.traits.items():
                if trait in self.traits:
                    self.traits[trait]["enabled_states"] += [s for s in value["enabled_states"] if s not in self.traits[trait]["enabled_states"]]
                else:
                    self.traits[trait] = {k: list(v) if isinstance(v, (list, tuple)) else v for k, v in value.items()}

    @property
    def parts(self) -> int:
        """Aus wie vielen Teilen der Block besteht (Türen zwei …)."""
        return len(self.values.get(PART, (0,)))

    def java(self, states: dict) -> dict:
        props = {}
        for rule in self.rules:
            props.update(rule.back(states))
        return props

    def bedrock(self, props: dict) -> dict:
        props = {**self.block["default"], **{k: str(v).lower() if isinstance(v, bool) else str(v) for k, v in props.items()}}
        states = {}
        for rule in self.rules:
            states.update(rule.forward(props))
        return states

    def every(self):
        """Alle Zustände des Blocks, der Standard zuerst."""
        names = list(self.values)
        for values in itertools.product(*self.values.values()):
            yield dict(zip(names, values))

    @property
    def count(self) -> int:
        n = 1
        for values in self.values.values():
            n *= len(values)
        return n


def _classes(block: dict) -> set:
    return {c.rsplit(".", 1)[-1].rsplit("$", 1)[-1] for c in block["class"]}


def _first(values, default):
    """Die Werte mit dem Standard vorn: Den ersten nimmt Bedrock für den Block in der Hand."""
    values = list(values)
    return [default] + [v for v in values if v != default]


def _direct(prop: str, values: list, default: str, state: str | None = None, instead: dict | None = None) -> Rule:
    state, instead = state or "kaw:" + prop, instead or {}
    return Rule({state: _first([_plain(v) for v in values if v not in instead], _plain(default))}, lambda p: {state: _plain(instead.get(p[prop], p[prop]))},
                lambda s: {prop: str(s[state]).lower() if isinstance(s[state], bool) else str(s[state])})


def _rules(name: str, block: dict):
    props, classes = dict(block["properties"]), _classes(block)
    default = block["default"]

    def take(*names):
        for n in names:
            props.pop(n)

    if name.split(":")[-1] in TINTED:
        lands = WORLDS[TINTED[name.split(":")[-1]][0]]["lands"]
        yield Rule({LAND: list(range(len(lands) + 1))}, lambda p: {LAND: int(p.get("land", 0))}, lambda s: {"land": str(s[LAND])})
    keep = {"powered"} if "PendulumBlock" in classes else set()
    for prop, value in DROPPED.items():
        if prop in props and prop not in keep:
            take(prop)
            yield Rule({}, lambda p: {}, lambda s, prop=prop, value=value: {prop: value})

    # Mauern: Java kennt je Seite nichts/niedrig/hoch und den Pfosten. Hier: verbunden oder nicht, dazu „hoch“ für alle Seiten und „Pfosten“,
    # wenn er steht, obwohl die Mauer gerade durchläuft (bei Ecken und Enden steht er immer).
    if "WallBlock" in classes:
        take("up", *SIDES)
        names = {side: f"minecraft:connection_{side}" for side in SIDES}

        def forward(p):
            on = {side: p[side] != "none" for side in SIDES}
            return {**{names[side]: on[side] for side in SIDES}, "kaw:tall": any(p[side] == "tall" for side in SIDES),
                    "kaw:post": p["up"] == "true" and not wall_corner(on)}

        def back(s):
            on = {side: s[names[side]] for side in SIDES}
            return {**{side: ("tall" if s["kaw:tall"] else "low") if on[side] else "none" for side in SIDES},
                    "up": "true" if s["kaw:post"] or wall_corner(on) else "false"}

        yield Rule({names[side]: [False, True] for side in SIDES}, lambda p: {}, lambda s: {},
                   {"minecraft:connection": {"enabled_states": ["minecraft:cardinal_connections"]}}, own=False)
        yield Rule({"kaw:tall": [False, True], "kaw:post": [False, True]}, forward, back)
        return

    # Zäune und Scheiben verbinden sich von selbst
    if classes & {"FenceBlock", "IronBarsBlock"}:
        take(*SIDES)
        names = {side: f"minecraft:connection_{side}" for side in SIDES}
        yield Rule({names[side]: [False, True] for side in SIDES}, lambda p: {names[side]: p[side] == "true" for side in SIDES},
                   lambda s: {side: str(s[names[side]]).lower() for side in SIDES},
                   {"minecraft:connection": {"enabled_states": ["minecraft:cardinal_connections"]}}, own=False)

    # Stufen: oben oder unten, und „doppelt“ als eigener Zustand
    if "SlabBlock" in classes:
        take("type")
        yield Rule({HALF: ["bottom", "top"]}, lambda p: {HALF: "top" if p["type"] == "top" else "bottom"}, lambda s: {},
                   {"minecraft:placement_position": {"enabled_states": [HALF]}}, own=False)
        yield Rule({"kaw:double": [False, True]}, lambda p: {"kaw:double": p["type"] == "double"},
                   lambda s: {"type": "double" if s["kaw:double"] else s[HALF]})

    # mehrere Blöcke, die zusammengehören
    if props.get("half") == ["upper", "lower"]:
        take("half")
        yield _parts("half", ["lower", "upper"], "up")
    if set(props.get("part", ())) == {"head", "foot"}:
        take("part")
        yield _parts("part", ["foot", "head"], "north")
    if props.get("part") == ["lower", "middle", "upper"]:
        take("part")
        yield _parts("part", ["lower", "middle", "upper"], "up")
    if len(props.get("part", ())) == 25:      # die Siegelplatte: fünf mal fünf Stücke; ein Zustand fasst höchstens 16 Werte
        take("part")
        yield Rule({"kaw:x": [2, 0, 1, 3, 4], "kaw:z": [2, 0, 1, 3, 4]}, lambda p: {"kaw:x": int(p["part"]) % 5, "kaw:z": int(p["part"]) // 5},
                   lambda s: {"part": str(s["kaw:z"] * 5 + s["kaw:x"])})

    if "shape" in props:
        take("shape")
        yield Rule({CORNER: ["none", "inner_left", "inner_right", "outer_left", "outer_right"]},
                   lambda p: {CORNER: "none" if p["shape"] == "straight" else p["shape"]},
                   lambda s: {"shape": "straight" if s[CORNER] == "none" else s[CORNER]},
                   {"minecraft:placement_direction": {"enabled_states": ["minecraft:corner_and_cardinal_direction"], "y_rotation_offset": 0,
                                                      "blocks_to_corner_with": [{"tags": "q.any_tag('minecraft:cornerable_stairs')"}]}}, own=False)
    if len(props.get("facing", ())) == 4:
        take("facing")
        yield Rule({CARDINAL: list(SIDES)}, lambda p: {CARDINAL: p["facing"]}, lambda s: {"facing": s[CARDINAL]},
                   {"minecraft:placement_direction": {"enabled_states": [] if "shape" in block["properties"] else [CARDINAL],
                                                      "y_rotation_offset": 0 if classes & LOOK_ALONG else 180}}, own=False)
    if len(props.get("facing", ())) == 6:
        take("facing")
        yield Rule({FACE: list(FACES)}, lambda p: {FACE: p["facing"]}, lambda s: {"facing": s[FACE]},
                   {"minecraft:placement_position": {"enabled_states": [FACE]}}, own=False)
    if len(props.get("axis", ())) == 3:
        take("axis")
        yield Rule({FACE: list(FACES)}, lambda p: {FACE: {"x": "east", "y": "up", "z": "north"}[p["axis"]]},
                   lambda s: {"axis": {"u": "y", "d": "y", "n": "z", "s": "z", "w": "x", "e": "x"}[s[FACE][0]]},
                   {"minecraft:placement_position": {"enabled_states": [FACE]}}, own=False)
    if props.get("half") == ["top", "bottom"]:
        take("half")
        yield Rule({HALF: ["bottom", "top"]}, lambda p: {HALF: p["half"]}, lambda s: {"half": s[HALF]},
                   {"minecraft:placement_position": {"enabled_states": [HALF]}}, own=False)

    if len(props.get("age", ())) == 26:
        take("age")
        yield Rule({"kaw:age": list(range(VINE_AGES))}, lambda p: {"kaw:age": int(p["age"]) * VINE_AGES // 26},
                   lambda s: {"age": str(s["kaw:age"] * 26 // VINE_AGES)})
    for prop, values in props.items():
        yield _direct(prop, values, default[prop], instead=LEFT_OUT.get((name.split(":")[-1], prop)))


def _parts(prop: str, order: list, direction: str) -> Rule:
    return Rule({PART: list(range(len(order)))}, lambda p: {PART: order.index(p[prop])}, lambda s: {prop: order[s[PART]]},
                {"minecraft:multi_block": {"enabled_states": [PART], "parts": len(order), "direction": direction}}, own=False)


def wall_corner(on: dict) -> bool:
    """Steht der Pfosten von selbst? (Ende, Ecke, einzelner Pfosten – nicht, wo die Mauer gerade durchläuft)"""
    return not any(on.values()) or on["north"] != on["south"] or on["west"] != on["east"]


@lru_cache(maxsize=None)
def _layout(name: str, blocks_id: int) -> Layout:
    return Layout(name, _BLOCKS[blocks_id][name])


_BLOCKS = {}


def layout(ctx, name: str) -> Layout:
    """Der Aufbau eines unserer Blöcke; `name` mit oder ohne Namensraum."""
    blocks = ctx.blocks
    _BLOCKS.setdefault(id(blocks), blocks)
    return _layout(name if ":" in name else "kingdomsatwar:" + name, id(blocks))


def bedrock_state(ctx, name: str, props: dict | None = None) -> tuple:
    """Ein Block, wie er in Java dasteht -> (Kennung, Zustände in Bedrock). Fehlende Eigenschaften haben ihren Standard.

    `bedrock_state(ctx, "kingdomsatwar:shadow_door", {"facing": "east", "half": "upper", "open": "true"})`
    -> ("kingdomsatwar:shadow_door", {"minecraft:multi_block_part": 1, "minecraft:cardinal_direction": "east", "kaw:open": True, …})

    Bei Blöcken aus mehreren Teilen (Türen, Betten, hohe Pflanzen) hat jeder Teil seinen eigenen Zustand, genau wie in Java jeder Teil ein
    eigener Block ist. Wasser im Block (waterlogged) steht in Bedrock in der zweiten Ebene und kommt hier nicht vor."""
    found = layout(ctx, name)
    return found.name, found.bedrock(props or {})
