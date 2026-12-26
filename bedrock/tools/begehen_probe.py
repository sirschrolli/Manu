#!/usr/bin/env python3
"""Macht aus einem Probenpaket (build.py --proben begehbar) eines, das begehen.py nachmisst: Mojangs Server zeigt, ob die Blöcke dort wirklich die Form haben, mit der
begehen.py rechnet, und ein Probenspieler geht die Wege, die es gefunden hat.

    begehen_probe.py PAKET [--wege site/crypt/0,watch/eisenmark_square,…]

Legt in PAKET ab: scripts/tests/lib/begehbar_daten.js (Formen und Wege) und entities/lot.json (ein winziges Ding, das nur fällt). Nie auf ein Paket anwenden, das hinausgeht."""
from __future__ import annotations

import argparse
import json
import sys
from collections import Counter
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import begehen as b  # noqa: E402
from kaw import structures  # noqa: E402
from kaw.common import MOD  # noqa: E402
from kaw.vanillastates import parse, translate  # noqa: E402

#: Was man nicht hinstellt: Es brennt, fließt, verschwindet oder meldet sich als Ort an
NOT = ("fire", "lava", "water", "campfire", "bubble_column", "air", "jigsaw", "portal", "site_anchor", "site_hush", "tnt", "magma", "cactus", "spawner", "vault", "frame", "dragon_lair_core",
       "shadow_throne_core", "kraken_core", "atoll_core", "pendulum", "sculk", "seal", "dungeon_gate", "rift", "trap", "vent", "arena", "crystal", "waystone", "creator", "error", "core", "starstone")
POINTS = (1.6, 8, 14.4)
#: Bauwerke mit Treppen und Leitern: Name -> was der Probenspieler dort tut
WAYS = {
    "tower/fire/0": "Magierturm hinauf ins Heiligtum", "watch/eisenmark_square": "Wachturm bis auf die Zinnen", "special/clock_tower/0": "Uhrturm hinauf", "site/crypt/0": "Gruft hinab",
    "site/serpent_temple/0": "Schlangentempel hinauf", "shadow/moon_temple/0": "Mondtempel", "site/shadow_library/0": "Schattenbibliothek", "site/void_beacon/0_0": "Leuchtfeuer der Leere hinauf",
    "site/starwatch/0": "Sternwarte hinauf", "site/buried_abbey/0": "Verschüttetes Kloster, Schacht hinab", "castle/eisenmark": "Burg Eisenmark, höchster Boden", "site/hunting_lodge/0": "Jagdhütte, Dachboden",
}
#: Wege zu einem bestimmten Ort: Name -> (was, Beginn, Rechteck des Ziels)
LEGS = {
    "site/chain_keep/0": ("Kettenburg, über die Leiter aufs Dach", (-1, 11, 0), (-2, 2, -3, 2)),
    "site/robber_castle/0": ("Raubritterburg, aus dem Saal in den Eckturm", (8, 1, -3), (9, 11, -11, -9)),
}


def heights(solid) -> list:
    """Höhe der Kollision an neun Stellen (x läuft zuerst), für ein Lot von einem Zehntelblock."""
    out = []
    for z in POINTS:
        for x in POINTS:
            out.append(round(max([box[4] for box in solid if box[0] < x + .8 and box[3] > x - .8 and box[2] < z + .8 and box[5] > z - .8] or [0]), 1))
    return out


def forms(judge: "b.Judge") -> list:
    """Jeder Block, der in einem Bauwerk oder Haus steht: jeder Name einmal in seinem häufigsten Zustand, jede Form zweimal."""
    ctx, count = judge.forms.ctx, Counter()
    for source in judge.muster.sources[:1]:
        for name, read in source.files.items():
            if name.endswith(".json"):
                for state in json.loads(read())["palette"]:
                    count[state] += 1
    town = b.Town(judge.pack.folder.parents[2])
    for data in town.export.values():
        for piece in json.loads(data)["palette"]:
            count.update(piece["states"][:1])
    seen, shapes, out = set(), Counter(), []
    for java, _ in count.most_common():
        block = translate(ctx, java)
        name = block.name.split(":")[1]
        if any(word in name for word in NOT) or block.key in seen:
            continue
        seen.add(block.key)
        solid = judge.forms.of(judge.pack.state(*block.key), True)[0]
        if name.endswith(("door", "fence_gate")) and not name.endswith("trapdoor"):
            continue                    # (die gelten beim Gehen als offen; eine halbe Tür steht nicht allein)
        shape, family = (tuple(solid), name.rsplit("_", 1)[-1], block.name.startswith(MOD)), solid in ((), b.FULL)
        first = block.name not in shapes
        shapes[block.name] += 1
        if not first and (family or shapes[shape] >= 2):
            continue
        shapes[shape] += 1
        tops = heights(solid)
        out.append([block.name, dict(block.states), [tops[0], tops[4]] if family else tops])
    return sorted(out, key=lambda row: (len(row[2]), row[0]))


def way(judge: "b.Judge", name: str, what: str) -> dict:
    """Der Weg vom Rand (oder vom Eingang) zu dem Boden im Bauwerk, der am weitesten oben oder unten liegt."""
    kind, variant, spec, ground = next(judge.pack.places([name]))
    _, place, _ = next(judge.tours(spec, ground))
    tour = b.Tour(judge.forms, place, True)
    walk, origin = tour.walk, place.origin
    solid = np.array([bool(judge.forms.of(s, True)[0]) for s in place.states])[place.cells]
    over = np.cumsum(solid[:, ::-1], axis=1)[:, ::-1]
    lo, hi = np.array(place.inner[:3]), np.array(place.inner[3:])

    def floors(spots) -> list:
        """Die Stellen mitten auf einem Block im Bauwerk, unter Dach und auf festem Boden: [(ix, iz, Höhe)]"""
        f = (spots & np.uint64(0xFFFFFFF)).astype(np.int64) - b.KEY_F
        ix, iz = (spots >> np.uint64(44)).astype(np.int64), (spots >> np.uint64(28) & np.uint64(0xFFFF)).astype(np.int64)
        cells = np.stack([ix // 2, (f + 16) // b.BLOCK, iz // 2], axis=1)
        good = np.flatnonzero((ix % 2 == 1) & (iz % 2 == 1) & ((cells >= lo) & (cells <= hi)).all(axis=1))
        x, y, z = cells[good].T
        good = good[(over[x, np.minimum(y + 2, solid.shape[1] - 1), z] > 0) & solid[x, np.maximum(y - 1, 0), z]]
        return list(zip(ix[good].tolist(), iz[good].tolist(), f[good].tolist()))

    def go(starts, goal, jumps=1) -> list:
        return walk.route(starts, lambda a, c, h: (a == goal[0]) & (c == goal[1]) & (h == goal[2]), jumps)

    def climb(start) -> list:
        """So hoch hinauf, wie er von hier aus kommt – wenn es sein muss, mit einem Sprung unter Dach."""
        starts = np.array([b.spot(*start)], np.uint64)
        for jumps in (1, 2):
            top = max(floors(walk.explore(starts, jumps)), key=lambda s: s[2])
            if top[2] > start[2] + 2 * b.BLOCK or jumps == 2:
                return go(starts, top, jumps)
    reached = floors(tour.easy)
    if tour.inside:                     # (schwebend oder hinter verschlossenem Tor: von dem Boden aus, von dem es am weitesten hinaufgeht)
        levels = [level for level, n in Counter(s[2] for s in reached).most_common(8) if n > 8]
        path = max((climb(next(s for s in reached if s[2] == level)) for level in levels), key=lambda p: p[-1][2] - p[0][2])
    else:
        start = np.median((tour.starts & np.uint64(0xFFFFFFF)).astype(np.int64) - b.KEY_F)
        path = go(tour.starts, max(reached, key=lambda s: abs(s[2] - start)))
        if path[-1][2] < path[0][2] - b.BLOCK:          # hinab: dann auch wieder hinauf
            path += climb(path[-1])[1:]
    return written(judge, name, what, kind, variant, spec, place, path)


def leg(judge: "b.Judge", name: str, what: str, start: tuple, area: tuple) -> dict:
    """Der Weg von einer Stelle im Bauwerk zur höchsten, die man in dem Rechteck (x0, x1, z0, z1) erreicht."""
    kind, variant, spec, ground = next(judge.pack.places([name]))
    _, place, _ = next(judge.tours(spec, ground))
    walk, (ox, oy, oz) = b.Walk(judge.forms, place, True), place.origin
    x, y, z = start[0] - ox, start[1] - oy, start[2] - oz
    starts = np.array([b.spot(2 * x + 1, 2 * z + 1, walk.stand(x, y, z))], np.uint64)
    spots = walk.explore(starts, 1)
    f = (spots & np.uint64(0xFFFFFFF)).astype(np.int64) - b.KEY_F
    ix, iz = (spots >> np.uint64(44)).astype(np.int64), (spots >> np.uint64(28) & np.uint64(0xFFFF)).astype(np.int64)
    a, c = ix // 2 + ox, iz // 2 + oz
    inside = np.flatnonzero((ix % 2 == 1) & (iz % 2 == 1) & (a >= area[0]) & (a <= area[1]) & (c >= area[2]) & (c <= area[3]))
    best = inside[int(f[inside].argmax())]
    path = walk.route(starts, lambda p, q, h: (p == ix[best]) & (q == iz[best]) & (h == f[best]), 1)
    return written(judge, name, what, kind, variant, spec, place, path)


def written(judge: "b.Judge", name: str, what: str, kind: str, variant: int, spec: dict, place, path: list) -> dict:
    """Der Weg, wie ihn die Probe braucht: Schritte ab dem Ursprung des Bauwerks, dazu der Boden, den dort die Landschaft gäbe."""
    origin = place.origin
    local = [[a + 2 * origin[0], c + 2 * origin[2], round(h / 16 + 100 * origin[1])] for a, c, h in path]
    fill = set()
    made = judge.pack.assemble(name, spec["tiles"], spec["box"])
    for a, c, h in path:
        px, pz, py = a // 2 + origin[0], c // 2 + origin[2], (h - 1) // b.BLOCK + origin[1]
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                at = (px + dx, py, pz + dz)
                cell = tuple(v - o for v, o in zip(at, made[0]))
                own = all(0 <= v < n for v, n in zip(cell, made[1].shape)) and made[1][cell] >= 0
                here = tuple(v - o for v, o in zip(at, origin))
                if not own and judge.forms.of(place.state(*here), True)[0]:
                    fill.add(at)
    return {"name": name, "kind": kind, "variant": variant, "box": spec["box"], "what": what, "start": local[0], "fill": sorted(fill), "path": local}


def village(judge: "b.Judge", name="village/stilt/haufendorf_0", house="tavern") -> dict:
    """Ein Weg im Pfahldorf: vom Land auf den Steg, durch die Haustür und hinauf in den obersten Raum des Hauses."""
    kind, variant, spec, ground = next(judge.pack.places([name]))
    _, place, _ = next(judge.tours(spec, ground))
    tour, origin = b.Tour(judge.forms, place, True), place.origin
    box = next(part["box"] for part in spec["parts"] if part["kind"] == house)
    f = (tour.easy & np.uint64(0xFFFFFFF)).astype(np.int64) - b.KEY_F
    ix, iz = (tour.easy >> np.uint64(44)).astype(np.int64), (tour.easy >> np.uint64(28) & np.uint64(0xFFFF)).astype(np.int64)
    x, z = ix // 2 + origin[0], iz // 2 + origin[2]
    solid = np.array([bool(judge.forms.of(s, True)[0]) for s in place.states])[place.cells]
    over = np.cumsum(solid[:, ::-1], axis=1)[:, ::-1]
    here = np.flatnonzero((ix % 2 == 1) & (iz % 2 == 1) & (x > box[0] + 1) & (x < box[3] - 1) & (z > box[2] + 1) & (z < box[5] - 1))
    here = here[over[ix[here] // 2, np.minimum((f[here] + 16) // b.BLOCK + 2, solid.shape[1] - 1), iz[here] // 2] > 0]
    best = here[int(f[here].argmax())]
    path = tour.walk.route(tour.starts, lambda a, c, h: (a == ix[best]) & (c == iz[best]) & (h == f[best]), 0)          # (ohne einen Sprung: über eine der Treppen)
    return {"kind": kind, "variant": variant, "path": [[a + 2 * origin[0], c + 2 * origin[2], round(h / 16 + 100 * origin[1])] for a, c, h in path]}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("paket", type=Path)
    parser.add_argument("--wege", default=",".join([*WAYS, *LEGS]))
    parser.add_argument("--ohne-formen", action="store_true", help="nur die Wege (die Formen dauern auf dem Server zwei Minuten)")
    args = parser.parse_args()
    judge = b.Judge(args.paket)
    shapes = [] if args.ohne_formen else forms(judge)
    ways = []
    town = village(judge)
    print(f"Pfahldorf: {len(town['path'])} Schritte, Höhe {town['path'][0][2] / 100:.1f} → {town['path'][-1][2] / 100:.1f}")
    for name in args.wege.split(","):
        found = leg(judge, name, *LEGS[name]) if name in LEGS else way(judge, name, WAYS.get(name, name))
        ways.append(found)
        rises = [h for _, _, h in found["path"]]
        up = sum(max(0, q - p) for p, q in zip(rises, rises[1:]))
        print(f"{name}: {len(found['path'])} Schritte, Höhe {rises[0] / 100:.1f} → {rises[-1] / 100:.1f} (von {min(rises) / 100:.1f} bis {max(rises) / 100:.1f}, zusammen {up / 100:.0f} hinauf), {len(found['fill'])} Blöcke Grund")
    target = args.paket / "bp/scripts/tests/lib/begehbar_daten.js"
    target.unlink(missing_ok=True)          # (vielleicht nur ein Verweis auf ein anderes Paket)
    plain = lambda value: json.dumps(value, ensure_ascii=False, separators=(",", ":"))  # noqa: E731
    target.write_text("export const FORMEN = [\n" + ",\n".join(map(plain, shapes)) + "];\nexport const WEGE = [\n" + ",\n".join(map(plain, ways))
                      + f"];\nexport const DORF = {plain(town)};\n", encoding="utf-8")
    (args.paket / "bp/entities/lot.json").write_text(plain({"format_version": "1.26.50", "minecraft:entity": {
        "description": {"identifier": f"{MOD}:lot", "is_spawnable": False, "is_summonable": True},
        "components": {"minecraft:collision_box": {"width": 0.1, "height": 0.1}, "minecraft:physics": {}, "minecraft:health": {"value": 20, "max": 20},
                       "minecraft:damage_sensor": {"triggers": [{"cause": "all", "deals_damage": "no"}]}}}}), encoding="utf-8")
    print(f"{len(shapes)} Zustände, {len(ways)} Wege → {target}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
