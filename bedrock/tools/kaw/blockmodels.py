"""Blockmodelle: liest die Modelle der Java-Mod (mit ihren Eltern) und macht daraus Geometrie für Bedrock.

Java rechnet in Pixeln von 0 bis 16 (x nach Osten, z nach Süden), Bedrock von der Blockmitte aus mit gespiegeltem x. Die Eltern aus Minecraft
(Würfel, Treppe, Zaun …) stehen hier noch einmal in eigenen Worten: Kästen, Texturnamen und welche Seite ein Nachbar verdeckt."""
from __future__ import annotations

import hashlib
import json
import math
from dataclasses import dataclass, field, replace

import numpy as np

SIDES = {"d": "down", "u": "up", "n": "north", "s": "south", "w": "west", "e": "east"}
NORMALS = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
#: Ecken jeder Seite, von außen gesehen: oben links, unten links, unten rechts, oben rechts (0 = kleinerer, 1 = größerer Wert je Achse)
CORNERS = {"down": ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)), "up": ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)),
           "north": ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)), "south": ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)),
           "west": ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)), "east": ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0))}


# ==================================================================================================================== Vorlagen aus Minecraft
def _one(texture: str, sides="dunswe") -> dict:
    return {SIDES[c]: texture for c in sides}


def _box(lo, hi, faces: dict, cull="", uv=None, turn=None, tint=None, **more) -> dict:
    """Ein Kasten im Aufbau der Java-Modelle. `cull`: Seiten, die ein voller Nachbar verdeckt; ohne `uv` gilt die Lage im Block."""
    out = {}
    for side, texture in faces.items():
        face = {"texture": texture}
        if side[0] in cull:
            face["cullface"] = side
        if uv and side in uv:
            face["uv"] = list(uv[side])
        if turn and side in turn:
            face["rotation"] = turn[side]
        if tint is not None:
            face["tintindex"] = tint
        out[side] = face
    return {"from": list(lo), "to": list(hi), "faces": out, **more}


_CUBE = {side: "#" + side for side in NORMALS}


def _planes(texture: str, reach=7.2, bottom=0, **more) -> list:
    """Zwei gekreuzte Flächen (Blumen): um 45 Grad gedreht und so gestreckt, dass sie die Ecken erreichen."""
    turn = {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True}
    full = (0, 0, 16, 16)
    tint = more.pop("tint", None)
    return [_box((8 - reach, bottom, 8), (8 + reach, 16, 8), _one(texture, "ns"), uv={"north": full, "south": full}, tint=tint, rotation=turn,
                 shade_direction_override="up", **more),
            _box((8, bottom, 8 - reach), (8, 16, 8 + reach), _one(texture, "we"), uv={"west": full, "east": full}, tint=tint, rotation=turn,
                 shade_direction_override="up", **more)]


def _crop() -> list:
    """Vier Flächen eines Feldes, die Bilder gespiegelt gegeneinander."""
    plain, mirrored, out = (0, 0, 16, 16), (16, 0, 0, 16), []
    for at, first in ((4, True), (12, False)):
        a, b = (plain, mirrored) if first else (mirrored, plain)
        out.append(_box((at, -1, 0), (at, 15, 16), _one("#crop", "we"), uv={"west": a, "east": b}, shade_direction_override="up"))
        out.append(_box((0, -1, at), (16, 15, at), _one("#crop", "ns"), uv={"north": a, "south": b}, shade_direction_override="up"))
    return out


def _pot() -> list:
    """Der Blumentopf: vier Wände, die Erde darin und die Pflanze."""
    pot = "#flowerpot"
    return [_box((5, 0, 5), (6, 6, 11), _one(pot), cull="d"), _box((10, 0, 5), (11, 6, 11), _one(pot), cull="d"),
            _box((6, 0, 5), (10, 6, 6), _one(pot, "duns"), cull="d"), _box((6, 0, 10), (10, 6, 11), _one(pot, "duns"), cull="d"),
            _box((6, 0, 6), (10, 4, 10), {"down": pot, "up": "#dirt"}, cull="d", uv={"down": (6, 12, 10, 16)}),
            *_planes("#plant", 5.4, 4)]


def _gate(up: int, opened: bool) -> list:
    """Ein Zauntor: zwei Pfosten, davor oder daneben die beiden Flügel; in einer Mauer drei Pixel tiefer. Das Bild gilt von der Oberkante der
    Pfosten an; die Schmalseiten zeigen immer dieselben zwei Spalten."""
    top = up + 11

    def part(lo, hi, sides="dunswe", **more):
        rows, across = (top - hi[1], top - lo[1]), (13, 15) if hi[2] > 9 else (7, 9)
        front, narrow, flat = (lo[0], rows[0], hi[0], rows[1]), (across[0], rows[0], across[1], rows[1]), (lo[0], lo[2], hi[0], hi[2])
        faces = _one("#texture", sides)
        uv = {"north": front, "south": front, "west": narrow, "east": narrow, "down": flat, "up": flat}
        return _box(lo, hi, faces, uv={side: uv[side] for side in faces}, **more)
    boxes = [part((0, up, 7), (2, top, 9), cull="w"), part((14, up, 7), (16, top, 9), cull="e")]
    for x in (0, 14):
        if opened:
            boxes += [part((x, up + 1, 13), (x + 2, up + 10, 15)), part((x, up + 1, 9), (x + 2, up + 4, 13), "duwe"),
                      part((x, up + 7, 9), (x + 2, up + 10, 13), "duwe")]
        else:
            inner, bar = (6, 2) if x == 0 else (8, 10)
            boxes += [part((inner, up + 1, 7), (inner + 2, up + 10, 9)), part((bar, up + 1, 7), (bar + 4, up + 4, 9), "duns"),
                      part((bar, up + 7, 7), (bar + 4, up + 10, 9), "duns")]
    return boxes


def _door(texture: str, end: str, right: bool, opened: bool) -> list:
    """Ein Türblatt am Westrand; `end` ist die sichtbare Kante (unten oder oben). Offen zeigt das Blatt seine andere Seite nach außen."""
    turned_round = right != opened
    whole, back, rim, rim_back = (0, 0, 16, 16), (16, 0, 0, 16), (0, 0, 3, 16), (3, 0, 0, 16)
    if end == "down":
        u, v, turn = (0, 16) if turned_round else (16, 0), (16, 13) if opened else (13, 16), 90
    else:
        u, v, turn = (0, 16), (0, 3) if right else (3, 0), 270 if turned_round else 90
    uv = {"west": back if turned_round else whole, "east": whole if turned_round else back, "north": rim if opened and not right else rim_back,
          "south": rim_back if opened and right else rim, end: (u[0], v[0], u[1], v[1])}
    return [_box((0, 0, 0), (3, 16, 16), {**_one(texture, "nswe"), end: texture}, cull="nsw" + end[0], uv=uv, turn={end: turn})]


def _lantern(up: int, hanging: bool) -> list:
    """Eine Laterne: Körper, Deckel und zwei gekreuzte Kettenglieder. Das Bild ist eigens für sie aufgeteilt."""
    body = {side: (0, 2, 6, 9) for side in ("north", "south", "west", "east")} | {"down": (0, 9, 6, 15), "up": (0, 9, 6, 15)}
    lid = {side: (1, 0, 5, 2) for side in ("north", "south", "west", "east")} | {"down": (1, 10, 5, 14), "up": (1, 10, 5, 14)}
    turn = {"origin": [8, 8, 8], "axis": "y", "angle": 45}
    a, b = ((up + 10, up + 14), (up + 9, up + 15)) if hanging else ((9, 11), (9, 11))
    first, second = (1, 1 + a[1] - a[0]), ((6, 12) if hanging else (10, 12))
    return [_box((5, up, 5), (11, up + 7, 11), _one("#lantern"), cull="" if hanging else "d", uv=body),
            _box((6, up + 7, 6), (10, up + 9, 10), _one("#lantern", "unswe"), uv=lid),
            _box((6.5, a[0], 8), (9.5, a[1], 8), _one("#lantern", "ns"), uv={"north": (14, first[0], 11, first[1]), "south": (11, first[0], 14, first[1])},
                 rotation=turn, shade_direction_override="up"),
            _box((8, b[0], 6.5), (8, b[1], 9.5), _one("#lantern", "we"), uv={"west": (14, second[0], 11, second[1]), "east": (11, second[0], 14, second[1])},
                 rotation=turn, shade_direction_override="up")]


def _trapdoor(oriented: bool, place: str) -> list:
    """Eine Falltür: liegend unten oder oben, oder aufgeklappt an der Südseite."""
    texture, rim = _one("#texture"), (0, 0, 16, 3) if oriented else (0, 16, 16, 13)
    if place == "open":
        if oriented:
            uv = {"down": (0, 0, 16, 3), "up": (0, 3, 16, 0), "north": (0, 16, 16, 0), "south": (0, 16, 16, 0), "west": (0, 0, 16, 3), "east": (0, 3, 16, 0)}
            return [_box((0, 0, 13), (16, 16, 16), texture, cull="duswe", uv=uv, turn={"west": 90, "east": 90})]
        uv = {"down": (0, 13, 16, 16), "up": (0, 16, 16, 13), "north": (0, 0, 16, 16), "south": (0, 0, 16, 16), "west": (16, 0, 13, 16),
              "east": (13, 0, 16, 16)}
        return [_box((0, 0, 13), (16, 16, 16), texture, cull="duswe", uv=uv)]
    y = 13 if place == "top" else 0
    uv = {side: rim for side in ("north", "south", "west", "east")} | {"down": (0, 0, 16, 16), "up": (0, 16, 16, 0) if oriented else (0, 0, 16, 16)}
    return [_box((0, y, 0), (16, y + 3, 16), texture, cull="nswe" + ("u" if y else "d"), uv=uv)]


def _pane(z: tuple, end: str) -> list:
    """Ein Arm einer Glasscheibe; beide Seiten zeigen dasselbe Bild."""
    a, b = z
    return [_box((7, 0, a), (9, 16, b), {"down": "#edge", "up": "#edge", end: "#edge", "west": "#pane", "east": "#pane"}, cull=end[0],
                 uv={"west": (16 - a, 0, 16 - b, 16), "east": (16 - b, 0, 16 - a, 16), "down": (7, 0, 9, 7), "up": (7, 0, 9, 7), end: (7, 0, 9, 16)})]


def _rail(y: int) -> dict:
    """Ein Querholz des Zauns nach Norden."""
    side = (0, 13 - y, 9, 16 - y)
    return _box((7, y, 0), (9, y + 3, 9), _one("#texture", "dunwe"), cull="n", uv={"west": side, "east": side, "down": (7, 0, 9, 9)})


def _fence_item() -> list:
    """Der Zaun in der Hand: zwei Pfosten und die Querhölzer, die ein Stück überstehen."""
    wood, boxes = _one("#texture"), []
    for z in (0, 12):
        boxes.append(_box((6, 0, z), (10, 16, z + 4), wood, uv={"down": (6, z, 10, z + 4), "east": (z, 0, z + 4, 16)}))
    for y in (12, 6):
        rows = (13 - y, 16 - y)
        boxes += [_box((7, y, 0), (9, y + 3, 16), _one("#texture", "duwe")),
                  _box((7, y, -2), (9, y + 3, 0), _one("#texture", "dunwe"), uv={"west": (14, rows[0], 16, rows[1]), "east": (0, rows[0], 2, rows[1]),
                                                                                 "down": (7, 0, 9, 2), "up": (7, 14, 9, 16)}),
                  _box((7, y, 16), (9, y + 3, 18), _one("#texture", "duswe"), uv={"west": (0, rows[0], 2, rows[1]), "east": (14, rows[0], 16, rows[1]),
                                                                                 "down": (7, 14, 9, 16), "up": (7, 0, 9, 2)})]
    return boxes


def _step(*upper) -> list:
    """Eine Treppe: unten die halbe Platte, darauf die oberen Kästen."""
    faces = {"down": "#bottom", "up": "#top", **_one("#side", "nswe")}
    boxes = [_box((0, 0, 0), (16, 8, 16), faces, cull="dnswe")]
    for (x0, z0, x1, z1), sides in upper:
        cull = "u" + ("n" if z0 == 0 else "") + ("s" if z1 == 16 else "") + ("w" if x0 == 0 else "") + ("e" if x1 == 16 else "")
        boxes.append(_box((x0, 8, z0), (x1, 16, z1), {"up": "#top", **_one("#side", sides)}, cull=cull))
    return boxes


#: Blick auf den Gegenstand im Inventar, wo er vom Üblichen abweicht (so sieht man Stufen und Riegel von der schönen Seite)
_TURNED = {"gui": {"rotation": [30, 135, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}}


def _flame(kind: str, mirrored=False) -> list:
    """Feuer: vier schräge Flammen am Boden, eine an der Wand oder zwei unter der Decke."""
    whole, more = (0, 0, 16, 16), {"shade_direction_override": "up", "light_emission": 15}

    def lean(axis, angle, origin=(8, 8, 8)):
        return {"rotation": {"origin": list(origin), "axis": axis, "angle": angle, "rescale": True}, **more}
    if kind == "floor":
        return [_box((0, 0, 8.8), (16, 22.4, 8.8), {"south": "#fire"}, uv={"south": whole}, **lean("x", -22.5)),
                _box((0, 0, 7.2), (16, 22.4, 7.2), {"north": "#fire"}, uv={"north": whole}, **lean("x", 22.5)),
                _box((8.8, 0, 0), (8.8, 22.4, 16), {"west": "#fire"}, uv={"west": whole}, **lean("z", -22.5)),
                _box((7.2, 0, 0), (7.2, 22.4, 16), {"east": "#fire"}, uv={"east": whole}, **lean("z", 22.5))]
    if kind == "side":
        uv = (16, 0, 0, 16) if mirrored else whole
        return [_box((0, 0, 0.01), (16, 22.4, 0.01), _one("#fire", "ns"), uv={"north": uv, "south": uv}, **more)]
    axis = "x" if mirrored else "z"
    out = []
    for far, spin in ((True, 180 if mirrored else 270), (False, 0 if mirrored else 90)):
        origin = (8, 16, 16 if far else 0) if mirrored else (16 if far else 0, 16, 8)
        angle = 22.5 if far != mirrored else -22.5
        out.append(_box((0, 16, 0), (16, 16, 16), {"down": "#fire"}, uv={"down": whole}, turn={"down": spin}, **lean(axis, angle, origin)))
    return out


def _column(side="#side", end="#end") -> dict:
    return {**_one(side, "nswe"), "down": end, "up": end, "particle": side}


#: Name -> (Elternvorlage, Texturen, Kästen, übrige Angaben)
TEMPLATES = {
    "block": (None, {}, None, {}), "thin_block": ("block", {}, None, {}),
    "cube": ("block", {}, [_box((0, 0, 0), (16, 16, 16), _CUBE, cull="dunswe")], {}),
    "cube_all": ("cube", {**_one("#all"), "particle": "#all"}, None, {}),
    "cube_column": ("cube", _column(), None, {}),
    "cube_column_horizontal": ("block", _column(), [_box((0, 0, 0), (16, 16, 16), _CUBE, cull="dunswe", turn={"up": 180})], {}),
    "cube_bottom_top": ("cube", {**_one("#side", "nswe"), "down": "#bottom", "up": "#top", "particle": "#side"}, None, {}),
    "orientable": ("cube", {**_one("#side", "swe"), "north": "#front", "down": "#bottom", "up": "#top", "bottom": "#top", "particle": "#front"}, None, {}),
    "leaves": ("block", {"particle": "#all"}, [_box((0, 0, 0), (16, 16, 16), _one("#all"), cull="dunswe", tint=0)], {}),
    "grass_block": ("block", {}, [_box((0, 0, 0), (16, 16, 16), {"down": "#bottom", **_one("#side", "nswe")}, cull="dnswe"),
                                  _box((0, 0, 0), (16, 16, 16), {"up": "#top"}, cull="u", tint=0),
                                  _box((0, 0, 0), (16, 16, 16), _one("#overlay", "nswe"), cull="nswe", tint=0)], {}),
    "template_cube_bottom_top_indented": ("block", {"particle": "#side"}, [_box((0, 0, 0), (16, 15, 16), {"down": "#bottom", "up": "#top",
                                                                                                    **_one("#side", "nswe")}, cull="dnswe")], {}),
    "cross": (None, {"particle": "#cross"}, _planes("#cross"), {"ambientocclusion": False}),
    "tinted_cross": (None, {"particle": "#cross"}, _planes("#cross", tint=0), {"ambientocclusion": False}),
    "cross_emissive": (None, {"particle": "#cross"}, _planes("#cross") + _planes("#cross_emissive", light_emission=15), {"ambientocclusion": False}),
    "crop": (None, {"particle": "#crop"}, _crop(), {"ambientocclusion": False}),
    "flower_pot_cross": (None, {"particle": "minecraft:block/flower_pot", "flowerpot": "minecraft:block/flower_pot", "dirt": "minecraft:block/dirt"},
                         _pot(), {"ambientocclusion": False}),
    "carpet": ("thin_block", {"particle": "#wool"}, [_box((0, 0, 0), (16, 1, 16), _one("#wool"), cull="dnswe")], {}),
    "slab": ("block", {"particle": "#side"}, _step(), {}),
    "slab_top": (None, {"particle": "#side"}, [_box((0, 8, 0), (16, 16, 16), {"down": "#bottom", "up": "#top", **_one("#side", "nswe")}, cull="unswe")], {}),
    "stairs": ("block", {"particle": "#side"}, _step(((8, 0, 16, 16), "nswe")), {"display": _TURNED}),
    "inner_stairs": (None, {"particle": "#side"}, _step(((8, 0, 16, 16), "nswe"), ((0, 8, 8, 16), "nsw")), {}),
    "outer_stairs": (None, {"particle": "#side"}, _step(((8, 8, 16, 16), "nswe")), {}),
    "template_wall_post": (None, {"particle": "#wall"}, [_box((4, 0, 4), (12, 16, 12), _one("#wall"), cull="du")], {}),
    "template_wall_side": (None, {"particle": "#wall"}, [_box((5, 0, 0), (11, 14, 8), _one("#wall", "dunwe"), cull="dn")], {}),
    "template_wall_side_tall": (None, {"particle": "#wall"}, [_box((5, 0, 0), (11, 16, 8), _one("#wall", "dunwe"), cull="dun")], {}),
    "wall_inventory": ("block", {"particle": "#wall"}, [_box((4, 0, 4), (12, 16, 12), _one("#wall")), _box((5, 0, 0), (11, 13, 16), _one("#wall"))],
                       {"display": _TURNED}),
    "fence_post": (None, {"particle": "#texture"}, [_box((6, 0, 6), (10, 16, 10), _one("#texture"), cull="du")], {}),
    "fence_side": (None, {"particle": "#texture"}, [_rail(12), _rail(6)], {}),
    "fence_inventory": ("block", {"particle": "#texture"}, _fence_item(), {"display": _TURNED}),
    "template_fence_gate": ("block", {"particle": "#texture"}, _gate(5, False), {}),
    "template_fence_gate_open": (None, {"particle": "#texture"}, _gate(5, True), {}),
    "template_fence_gate_wall": (None, {"particle": "#texture"}, _gate(2, False), {}),
    "template_fence_gate_wall_open": (None, {"particle": "#texture"}, _gate(2, True), {}),
    "template_lantern": ("block", {"particle": "#lantern"}, _lantern(0, False), {}),
    "template_hanging_lantern": ("block", {"particle": "#lantern"}, _lantern(1, True), {}),
    "template_single_face": (None, {"particle": "#texture"}, [_box((0, 0, 0), (16, 16, 0), _one("#texture", "n"), cull="n")], {}),
    "template_glass_pane_post": (None, {"particle": "#pane"}, [_box((7, 0, 7), (9, 16, 9), _one("#edge", "du"))], {"ambientocclusion": False}),
    "template_glass_pane_side": (None, {"particle": "#pane"}, _pane((0, 7), "north"), {"ambientocclusion": False}),
    "template_glass_pane_side_alt": (None, {"particle": "#pane"}, _pane((9, 16), "south"), {"ambientocclusion": False}),
    "template_glass_pane_noside": (None, {"particle": "#pane"}, [_box((7, 0, 7), (9, 16, 9), _one("#pane", "n"), uv={"north": (9, 0, 7, 16)})],
                                   {"ambientocclusion": False}),
    "template_glass_pane_noside_alt": (None, {"particle": "#pane"}, [_box((7, 0, 7), (9, 16, 9), _one("#pane", "e"))], {"ambientocclusion": False}),
    **{f"template_{kind}trapdoor_{place}": ("thin_block", {"particle": "#texture"}, _trapdoor(bool(kind), place), {})
       for kind in ("", "orientable_") for place in ("bottom", "top", "open")},
    **{f"door_{half}_{hinge}{state}": (None, {"particle": "#" + half}, _door("#" + half, "down" if half == "bottom" else "up", hinge == "right", bool(state)),
                                       {"ambientocclusion": False})
       for half in ("bottom", "top") for hinge in ("left", "right") for state in ("", "_open")},
    # fertige Blöcke von Minecraft, die einzelne Blöcke der Mod nachahmen
    "mushroom_block_inside": ("template_single_face", {"texture": "minecraft:block/mushroom_block_inside"}, None, {}),
    "sand": ("cube_all", {"all": "minecraft:block/sand"}, None, {}),
    **{f"stone_brick_stairs{end}": (base, dict.fromkeys(("bottom", "top", "side"), "minecraft:block/stone_bricks"), None, {})
       for end, base in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs"))},
    **{f"fire_{kind}{alt}{i}": (None, {"particle": "#fire", "fire": f"minecraft:block/fire_{i}"}, _flame(kind, bool(alt)), {"ambientocclusion": False})
       for kind in ("floor", "side", "up") for alt in ("", "_alt") for i in (0, 1) if kind != "floor" or not alt},
}


# ==================================================================================================================== Lesen und Drehen
@dataclass(frozen=True)
class Layer:
    """Ein Bild auf einer Seite: Textur der Java-Mod oder von Minecraft, Nummer der Färbung, leuchtet es im Dunkeln?"""
    texture: str
    tint: int = -1
    glow: bool = False
    blend: bool = False


@dataclass(frozen=True)
class Face:
    layers: tuple
    uv: tuple
    turn: int = 0
    cull: str | None = None
    shade: bool = True      # je nach Himmelsrichtung dunkler
    ao: bool = True


@dataclass
class Element:
    lo: tuple
    hi: tuple
    faces: dict
    origin: tuple = (8.0, 8.0, 8.0)
    turn: np.ndarray | None = None      # Drehung um `origin` (3x3), None = keine


@dataclass
class Model:
    elements: list
    particle: str | None = None
    display: dict = field(default_factory=dict)


def rotation(x: float, y: float, z: float) -> np.ndarray:
    """Erst um x, dann um y, dann um z (Grad, rechtshändig) – so drehen Java und Bedrock."""
    a, b, c = (math.radians(v) for v in (x, y, z))
    rx = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    ry = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    rz = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return rz @ ry @ rx


def angles(m: np.ndarray) -> tuple:
    """Die drei Winkel zu einer Drehung (Umkehrung von `rotation`)."""
    y = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    if abs(m[2, 0]) < 1 - 1e-9:
        x, z = math.atan2(m[2, 1], m[2, 2]), math.atan2(m[1, 0], m[0, 0])
    else:
        x, z = math.atan2(-m[1, 2], m[1, 1]), 0.0
    return tuple(math.degrees(v) for v in (x, y, z))


def natural_uv(side: str, lo, hi) -> tuple:
    """Der Bildausschnitt, der zur Lage des Kastens im Block gehört."""
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    return {"down": (x0, 16 - z1, x1, 16 - z0), "up": (x0, z0, x1, z1), "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0),
            "south": (x0, 16 - y1, x1, 16 - y0), "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0)}[side]


def corner_uv(uv, turn: int) -> list:
    """Bildpunkte an den vier Ecken (Reihenfolge wie CORNERS)."""
    u0, v0, u1, v1 = uv
    base = ((u0, v0), (u0, v1), (u1, v1), (u1, v0))
    return [base[(i + turn // 90) % 4] for i in range(4)]


def fit_uv(points) -> tuple:
    """Umkehrung von `corner_uv`: Ausschnitt und Drehung zu vier Eckpunkten."""
    for k in range(4):
        b = [points[(i - k) % 4] for i in range(4)]
        if abs(b[0][0] - b[1][0]) < 1e-6 and abs(b[2][0] - b[3][0]) < 1e-6 and abs(b[0][1] - b[3][1]) < 1e-6 and abs(b[1][1] - b[2][1]) < 1e-6:
            return (b[0][0], b[0][1], b[2][0], b[2][1]), k * 90
    raise ValueError(points)


class Models:
    """Alle Blockmodelle der Java-Mod."""

    def __init__(self, ctx):
        self.ctx, self._raw, self._models = ctx, {}, {}

    def raw(self, name: str) -> dict:
        """Ein Modell mit allem, was es von seinen Eltern erbt: elements, textures, display, ambientocclusion."""
        if name not in self._raw:
            space, path = name.split(":") if ":" in name else ("minecraft", name)
            if space == "minecraft":
                parent, textures, elements, more = TEMPLATES[path.removeprefix("block/")]
                data = {**more, "textures": textures}
                if parent:
                    data["parent"] = "minecraft:block/" + parent
                if elements is not None:
                    data["elements"] = elements
            else:
                data = json.loads(self.ctx.source(f"assets/{space}/models/{path}.json").read_text(encoding="utf-8"))
            base = self.raw(data["parent"]) if "parent" in data else {}
            self._raw[name] = {**base, **{k: v for k, v in data.items() if k != "parent"},
                               "textures": {**base.get("textures", {}), **data.get("textures", {})},
                               "display": {**base.get("display", {}), **data.get("display", {})}}
        return self._raw[name]

    def __call__(self, name: str) -> Model:
        if name not in self._models:
            raw = self.raw(name)
            textures, ao = raw["textures"], raw.get("ambientocclusion", True)

            def find(key):
                value, forced = key, False
                for _ in range(20):
                    if isinstance(value, dict):
                        value, forced = value["sprite"], forced or value.get("force_translucent", False)
                    if not value.startswith("#"):
                        return (value if ":" in value else "minecraft:" + value), forced
                    value = textures.get(value[1:])
                    if value is None:
                        return None, False
                raise ValueError(f"{name}: {key} dreht sich im Kreis")

            elements = []
            for e in raw.get("elements", ()):
                lo, hi = tuple(map(float, e["from"])), tuple(map(float, e["to"]))
                shade = e.get("shade", True) and "shade_direction_override" not in e
                own_ao = ao and e.get("neoforge_data", {}).get("ambient_occlusion", True)
                faces = {}
                for side, f in e["faces"].items():
                    texture, forced = find(f["texture"])
                    if texture is None:
                        self.ctx.warn(f"Blockmodell {name}: Textur {f['texture']} fehlt")
                        continue
                    glow = max(e.get("light_emission", 0), f.get("neoforge_data", {}).get("light_emission", 0)) > 0
                    faces[side] = Face((Layer(texture, f.get("tintindex", -1), glow, forced),), tuple(map(float, f.get("uv") or natural_uv(side, lo, hi))),
                                       f.get("rotation", 0), f.get("cullface"), shade, own_ao)
                element = Element(lo, hi, faces)
                r = e.get("rotation")
                if r:
                    axis = {r["axis"]: r["angle"]} if "axis" in r else {k: r.get(k, 0) for k in "xyz"}
                    m = rotation(axis.get("x", 0), axis.get("y", 0), axis.get("z", 0))
                    if not np.allclose(m, np.eye(3), atol=1e-7):
                        element.origin, element.turn = tuple(map(float, r["origin"])), m
                        if r.get("rescale"):      # der Kasten wird so gestreckt, dass er gedreht wieder bis an den Rand reicht
                            for axis_, factor in enumerate(1 / np.abs(m).max(axis=0)):
                                o = element.origin[axis_]
                                element.lo = _put(element.lo, axis_, o + (element.lo[axis_] - o) * factor)
                                element.hi = _put(element.hi, axis_, o + (element.hi[axis_] - o) * factor)
                elements.append(element)
            particle = find("#particle")[0] if "particle" in textures else None
            self._models[name] = Model(elements, particle, raw.get("display", {}))
        return self._models[name]


def _put(t: tuple, i: int, value: float) -> tuple:
    return tuple(value if k == i else v for k, v in enumerate(t))


def turned(element: Element, x: int, y: int, lock: bool) -> Element:
    """Dreht einen Kasten um die Blockmitte, wie es die Zustandsdatei in Java verlangt (Grad im Uhrzeigersinn). `lock`: Die Bilder bleiben
    an der Welt ausgerichtet, statt sich mitzudrehen."""
    if not x and not y:
        return element
    m = np.rint(rotation(-x, -y, 0))

    def move(p):
        return m @ (np.array(p, float) - 8) + 8

    a, b = move(element.lo), move(element.hi)
    lo, hi = tuple(np.minimum(a, b)), tuple(np.maximum(a, b))
    out = Element(lo, hi, {}, tuple(move(element.origin)), None if element.turn is None else m @ element.turn @ m.T)
    unit = {}
    for side, face in element.faces.items():
        normal = tuple(int(v) for v in np.rint(m @ np.array(NORMALS[side])))
        target = next(s for s, n in NORMALS.items() if n == normal)
        # welche Ecke der neuen Seite war welche Ecke der alten?
        places = [tuple(np.rint(m @ (np.array(c) - 0.5) + 0.5).astype(int)) for c in CORNERS[side]]
        points = corner_uv(face.uv, face.turn)
        if lock:
            points = [_lock(p, side, target, places) for p in points]
        order = [places.index(c) for c in CORNERS[target]]
        uv, spin = fit_uv([points[i] for i in order])
        cull = None
        if face.cull:
            n = tuple(int(v) for v in np.rint(m @ np.array(NORMALS[face.cull])))
            cull = next(s for s, k in NORMALS.items() if k == n)
        unit[target] = replace(face, uv=uv, turn=spin, cull=cull)
    out.faces = {side: unit[side] for side in NORMALS if side in unit}
    return out


def _lock(point, side: str, target: str, places) -> tuple:
    """Bildpunkt auf der gedrehten Seite, wenn das Bild an der Welt hängen bleibt."""
    old = corner_uv((0, 0, 16, 16), 0)
    where = CORNERS[target]
    new = [old[where.index(p)] for p in places]      # Ecke i der alten Seite liegt jetzt auf diesem Bildpunkt der neuen
    # Abbildung alt -> neu aus drei Ecken: oben links, unten links (v), oben rechts (u)
    u, v = point[0] / 16, point[1] / 16
    return tuple(new[0][k] + (new[3][k] - new[0][k]) * u + (new[1][k] - new[0][k]) * v for k in range(2))


def stacked(elements: list, joinable) -> list:
    """Legt Kästen, die genau aufeinander liegen (Grundbild und Leuchtbild), zu einem mit mehreren Bildern zusammen. Geht das nicht, weil ein
    Bild von Minecraft darunter ist oder die Ausschnitte verschieden sind, wird der obere um eine Haaresbreite größer – sonst flimmert es."""
    out = []
    for e in elements:
        below = next((o for o in out if o.lo == e.lo and o.hi == e.hi and _same_turn(o, e)), None)
        if below is None:
            out.append(Element(e.lo, e.hi, dict(e.faces), e.origin, e.turn))
            continue
        rest = {}
        for side, face in e.faces.items():
            base = below.faces.get(side)
            if base is None:
                below.faces[side] = face
            elif joinable(base, face):
                below.faces[side] = replace(base, layers=base.layers + face.layers, shade=base.shade and face.shade, ao=base.ao and face.ao)
            else:
                rest[side] = face
        if rest:
            grow = 0.08 * (1 + sum(o.origin == e.origin and abs(o.lo[1] - e.lo[1]) < 0.3 and abs(o.hi[0] - e.hi[0]) < 0.3 for o in out))
            lo = tuple(v - (grow if a != b else 0) for v, a, b in zip(e.lo, e.lo, e.hi))
            hi = tuple(v + (grow if a != b else 0) for v, a, b in zip(e.hi, e.lo, e.hi))
            flat = [i for i in range(3) if e.lo[i] == e.hi[i]]
            if flat:      # eine Fläche wird nicht dicker, sie rückt je Seite ein wenig vor
                for side, face in rest.items():
                    shift = grow * NORMALS[side][flat[0]]
                    out.append(Element(_put(e.lo, flat[0], e.lo[flat[0]] + shift), _put(e.hi, flat[0], e.hi[flat[0]] + shift), {side: face}, e.origin, e.turn))
            else:
                out.append(Element(lo, hi, rest, e.origin, e.turn))
    return out


def _same_turn(a: Element, b: Element) -> bool:
    if a.turn is None or b.turn is None:
        return a.turn is None and b.turn is None
    return a.origin == b.origin and np.allclose(a.turn, b.turn)


# ==================================================================================================================== Bedrock
def _n(v: float):
    v = round(float(v), 4) + 0.0
    return int(v) if v == int(v) else v


def cube(element: Element, slot) -> dict:
    """Ein Kasten in Bedrocks Schreibweise. `slot(face)` nennt das Material der Seite (None = das allgemeine „*“)."""
    lo, hi = element.lo, element.hi
    out = {"origin": [_n(8 - hi[0]), _n(lo[1]), _n(lo[2] - 8)], "size": [_n(hi[i] - lo[i]) for i in range(3)]}
    if element.turn is not None:
        x, y, z = angles(element.turn)
        o = element.origin
        out["pivot"] = [_n(8 - o[0]), _n(o[1]), _n(o[2] - 8)]
        out["rotation"] = [_n(-x), _n(-y), _n(z)]
    out["uv"] = {}
    for side, face in element.faces.items():
        size = {"d": (0, 2), "u": (0, 2), "n": (0, 1), "s": (0, 1), "w": (2, 1), "e": (2, 1)}[side[0]]
        if any(hi[i] - lo[i] < 1e-6 for i in size):
            continue      # eine Kante hat keine Fläche
        u0, v0, u1, v1 = face.uv
        if side in ("up", "down"):      # Bedrock legt oben und unten um 180 Grad gedreht auf
            u0, v0, u1, v1 = u1, v1, u0, v0
        entry = {"uv": [_n(u0), _n(v0)], "uv_size": [_n(u1 - u0), _n(v1 - v0)]}
        if face.turn:
            entry["uv_rotation"] = face.turn
        name = slot(face)
        if name:
            entry["material_instance"] = name
        out["uv"][side] = entry
    return out


def corners(element: Element) -> np.ndarray:
    """Die acht Ecken eines Kastens nach seiner Drehung."""
    points = np.array([[(element.lo, element.hi)[c >> i & 1][i] for i in range(3)] for c in range(8)], float)
    if element.turn is not None:
        o = np.array(element.origin)
        points = (points - o) @ element.turn.T + o
    return points


def digest(value) -> str:
    return hashlib.sha1(json.dumps(value, sort_keys=True).encode()).hexdigest()[:12]
