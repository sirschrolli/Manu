"""Die Burgen der Reiche und ihre Wachtürme, schöner als in Java: Sockel, Gurtgesims, Lisenen und Kragsteine an den Mauern, ein Tor mit Portal, Löwen und
Feuerkörben, ein Hof mit Brunnen, Garten, Bäumen und Übungsplatz, ein Thronsaal mit Säulen, Kronleuchtern und Tafel, eingerichtete Kammern und Türme.

Alles richtet sich nach dem, was der Baumeister in Java hingestellt hat: Mauern werden am Umriss erkannt, freie Plätze am Abstand zum nächsten Hindernis.
Das Tor zeigt während der Arbeit nach Süden."""
from __future__ import annotations

import re

import numpy as np

from .pflege import (_noise_at as _noise, AIR, BACK, CHAIN, K, M, SIDES, STEP, Pattern, Work, cone, is_air, is_full, is_soft, lantern, ring_stair, rule, slab, stairs)


# ---------------------------------------------------------------------------------------------------------------- Baustile
def _style(wall, worn, mossy, wall_stairs, wall_slab, post, base, base_stairs, trim, trim_stairs, trim_slab, roof, roof_stairs, wood, floor, path, window):
    return dict(wall=wall, worn=worn, mossy=mossy, wall_stairs=wall_stairs, wall_slab=wall_slab, post=post, base=base, base_stairs=base_stairs, trim=trim,
                trim_stairs=trim_stairs, trim_slab=trim_slab, roof=roof, roof_stairs=roof_stairs, wood=wood, floor=floor, path=path, window=window)


#: Mauerstein und Dach -> Baustil (war/CastleStyle.java)
STYLES = {
    ("medieval_stone", "dark_slate_shingles"): _style(K + "medieval_stone", K + "weathered_stone_bricks", K + "mossy_wall_stones", K + "medieval_stone_stairs",
        K + "medieval_stone_slab", K + "medieval_stone_wall", K + "rough_fieldstone", K + "rough_fieldstone_stairs", M + "polished_andesite", M + "polished_andesite_stairs",
        M + "polished_andesite_slab", K + "dark_slate_shingles", K + "dark_slate_shingle_stairs", "spruce", M + "stone_bricks", M + "gravel", M + "glass_pane"),
    ("deepslate_bricks", "red_nether_bricks"): _style(M + "deepslate_bricks", M + "cracked_deepslate_bricks", M + "deepslate_tiles", M + "deepslate_brick_stairs",
        M + "deepslate_brick_slab", M + "deepslate_brick_wall", M + "cobbled_deepslate", M + "cobbled_deepslate_stairs", M + "polished_blackstone_bricks",
        M + "polished_blackstone_brick_stairs", M + "polished_blackstone_brick_slab", M + "red_nether_bricks", M + "red_nether_brick_stairs", "dark_oak",
        M + "polished_deepslate", M + "coarse_dirt", M + "red_stained_glass_pane"),
    ("hewn_sandstone", "red_roof_tiles"): _style(K + "hewn_sandstone", M + "sandstone", M + "smooth_sandstone", K + "hewn_sandstone_stairs", K + "hewn_sandstone_slab",
        K + "hewn_sandstone_wall", M + "sandstone", M + "sandstone_stairs", M + "cut_sandstone", M + "sandstone_stairs", M + "cut_sandstone_slab", K + "red_roof_tiles",
        K + "red_roof_tile_stairs", "jungle", M + "cut_sandstone", M + "packed_mud", M + "orange_stained_glass_pane"),
    ("limestone_bricks", "waxed_oxidized_cut_copper"): _style(K + "limestone_bricks", M + "polished_diorite", K + "mossy_wall_stones", K + "limestone_brick_stairs",
        K + "limestone_brick_slab", K + "limestone_brick_wall", M + "polished_andesite", M + "polished_andesite_stairs", M + "smooth_quartz", M + "smooth_quartz_stairs",
        M + "smooth_quartz_slab", M + "waxed_oxidized_cut_copper", M + "waxed_oxidized_cut_copper_stairs", "birch", M + "smooth_stone", M + "gravel",
        M + "lime_stained_glass_pane"),
    ("rough_fieldstone", "wooden_shingles"): _style(K + "rough_fieldstone", M + "cobblestone", M + "mossy_cobblestone", K + "rough_fieldstone_stairs",
        K + "rough_fieldstone_slab", K + "rough_fieldstone_wall", M + "cobbled_deepslate", M + "cobbled_deepslate_stairs", M + "stone_bricks", M + "stone_brick_stairs",
        M + "stone_brick_slab", K + "wooden_shingles", K + "wooden_shingle_stairs", "oak", M + "stone_bricks", M + "coarse_dirt", M + "glass_pane"),
    ("tuff_bricks", "brown_roof_tiles"): _style(M + "tuff_bricks", M + "tuff", M + "mossy_stone_bricks", M + "tuff_brick_stairs", M + "tuff_brick_slab",
        M + "tuff_brick_wall", M + "cobbled_deepslate", M + "cobbled_deepslate_stairs", M + "polished_tuff", M + "polished_tuff_stairs", M + "polished_tuff_slab",
        K + "brown_roof_tiles", K + "brown_roof_tile_stairs", "spruce", M + "tuff_bricks", M + "gravel", M + "glass_pane"),
    ("bricks", "waxed_weathered_cut_copper"): _style(M + "bricks", M + "terracotta", M + "bricks", M + "brick_stairs", M + "brick_slab", M + "brick_wall",
        M + "stone_bricks", M + "stone_brick_stairs", M + "polished_diorite", M + "polished_diorite_stairs", M + "polished_diorite_slab",
        M + "waxed_weathered_cut_copper", M + "waxed_weathered_cut_copper_stairs", "dark_oak", M + "smooth_stone", M + "gravel", M + "glass_pane"),
    ("limestone_bricks", "dark_prismarine"): _style(K + "limestone_bricks", M + "polished_diorite", M + "diorite", K + "limestone_brick_stairs", K + "limestone_brick_slab",
        K + "limestone_brick_wall", M + "stone_bricks", M + "stone_brick_stairs", M + "polished_andesite", M + "polished_andesite_stairs", M + "polished_andesite_slab",
        M + "dark_prismarine", M + "dark_prismarine_stairs", "dark_oak", M + "smooth_stone", M + "gravel", M + "light_blue_stained_glass_pane"),
    ("deepslate_bricks", "dark_slate_shingles"): _style(M + "deepslate_bricks", M + "cracked_deepslate_bricks", M + "cobbled_deepslate", M + "deepslate_brick_stairs",
        M + "deepslate_brick_slab", M + "deepslate_brick_wall", M + "cobblestone", M + "cobblestone_stairs", M + "polished_deepslate", M + "polished_deepslate_stairs",
        M + "polished_deepslate_slab", K + "dark_slate_shingles", K + "dark_slate_shingle_stairs", "spruce", M + "polished_deepslate", M + "gravel", M + "glass_pane"),
    ("mud_bricks", "light_roof_tiles"): _style(M + "mud_bricks", M + "packed_mud", M + "mud_bricks", M + "mud_brick_stairs", M + "mud_brick_slab", M + "mud_brick_wall",
        M + "polished_granite", M + "polished_granite_stairs", M + "smooth_sandstone", M + "smooth_sandstone_stairs", M + "smooth_sandstone_slab", K + "light_roof_tiles",
        K + "light_roof_tile_stairs", "dark_oak", M + "packed_mud", M + "coarse_dirt", M + "glass_pane"),
    ("red_sandstone", "polished_blackstone_bricks"): _style(M + "red_sandstone", M + "cut_red_sandstone", M + "smooth_red_sandstone", M + "red_sandstone_stairs",
        M + "red_sandstone_slab", M + "red_sandstone_wall", M + "polished_blackstone", M + "polished_blackstone_stairs", M + "smooth_red_sandstone",
        M + "smooth_red_sandstone_stairs", M + "smooth_red_sandstone_slab", M + "polished_blackstone_bricks", M + "polished_blackstone_brick_stairs", "dark_oak",
        M + "cut_red_sandstone", M + "coarse_dirt", M + "glass_pane"),
}

#: Der grelle rote Sandstein mit schwarzen Dächern wird zur Roten Burg: warmer Granit und Terrakotta, helle Kanten, Schieferdach
RED = {"red_sandstone": None, "cut_red_sandstone": M + "polished_granite", "smooth_red_sandstone": M + "smooth_sandstone", "red_sandstone_stairs": M + "granite_stairs",
       "red_sandstone_slab": M + "granite_slab", "red_sandstone_wall": M + "granite_wall", "smooth_red_sandstone_stairs": M + "smooth_sandstone_stairs",
       "smooth_red_sandstone_slab": M + "smooth_sandstone_slab", "polished_blackstone_bricks": K + "dark_slate_shingles",
       "polished_blackstone_brick_stairs": K + "dark_slate_shingle_stairs", "polished_blackstone_brick_slab": K + "dark_slate_shingle_slab",
       "polished_blackstone": M + "polished_granite", "polished_blackstone_stairs": M + "polished_granite_stairs", "cut_red_sandstone_slab": M + "smooth_sandstone_slab"}


def recolor(work: Work, style: dict) -> dict:
    """Rotsand -> Rote Burg. Gibt den neuen Baustil zurück."""
    for i, state in enumerate(list(work.java)):
        name, _, props = state.partition("[")
        new = RED.get(name.removeprefix(M))
        if new and (work.cells == i).any():
            work.cells[work.cells == i] = work.number(new + ("[" + props if props else ""))
    reds = work.cells == work.index.get(M + "red_sandstone", -9)
    for x, y, z in np.argwhere(reds):
        # in Flecken, wie Mauerwerk altert
        patch, n = _noise(x // 3, y // 2, z // 3), _noise(x, y, z)
        work.cells[x, y, z] = work.number(M + ("terracotta" if n < 0.45 + 0.35 * patch else "granite" if n < 0.93 else "polished_granite"))
    return {**style, "wall": M + "terracotta", "worn": M + "granite", "mossy": M + "granite", "wall_stairs": M + "granite_stairs", "wall_slab": M + "granite_slab",
            "post": M + "granite_wall", "base": M + "polished_granite", "base_stairs": M + "polished_granite_stairs", "trim": M + "smooth_sandstone",
            "trim_stairs": M + "smooth_sandstone_stairs", "trim_slab": M + "smooth_sandstone_slab", "roof": K + "dark_slate_shingles",
            "roof_stairs": K + "dark_slate_shingle_stairs", "floor": M + "polished_granite"}


# ---------------------------------------------------------------------------------------------------------------- Umriss
_THIN = re.compile(r"torch|banner|vine|lichen|lantern|chain|flower|carpet|ladder|water|grass$|fern|leaves|sign|button|lever|web")


def _closed(state: str) -> bool:
    """Gehört das zur Mauer (auch Stufen, Fenster, Türen, Gitter)?"""
    return bool(state) and not is_soft(state) and not _THIN.search(state.partition("[")[0])


def flood(free: np.ndarray, seed: np.ndarray) -> np.ndarray:
    """Alles, was in der Ebene von `seed` aus über `free` zusammenhängt."""
    seen = seed & free
    while True:
        grow = seen.copy()
        grow[1:] |= seen[:-1]
        grow[:-1] |= seen[1:]
        grow[:, 1:] |= seen[:, :-1]
        grow[:, :-1] |= seen[:, 1:]
        grow &= free
        if (grow == seen).all():
            return seen
        seen = grow


class Outline:
    """Was außen ist, was Mauer, was Hof – in den Feldern von `work.cells`."""

    def __init__(self, work: Work):
        self.work, self.closed = work, work.table(_closed)
        rim = np.zeros(self.closed.shape[::2], bool)
        rim[[0, -1], :] = rim[:, [0, -1]] = True
        self.floor = -work.o[1]
        self.outside = np.zeros(self.closed.shape, bool)
        for y in range(self.floor, self.closed.shape[1]):
            self.outside[:, y] = flood(~self.closed[:, y], rim)

    def out(self, x, y, z) -> bool:
        c = self.work.cell(x, y, z)
        return c is None or bool(self.outside[c])

    def wall(self, x, y, z) -> bool:
        c = self.work.cell(x, y, z)
        return c is not None and bool(self.closed[c])

    def runs(self, least: int):
        """Gerade Mauerstücke, die nach draußen zeigen: (Seite, [(x, z), …], Höhe der niedrigsten Säule)."""
        ox, _, oz = self.work.o
        level = self.closed[:, self.floor + 1] & self.closed[:, self.floor + 2]
        for side, (dx, dz) in STEP.items():
            shifted = np.zeros_like(level)
            source = self.outside[:, self.floor + 1]
            xs, zs = np.nonzero(level)
            for x, z in zip(xs, zs):
                a, c = x + dx, z + dz
                shifted[x, z] = not (0 <= a < level.shape[0] and 0 <= c < level.shape[1]) or source[a, c]
            along = 0 if dx == 0 else 1
            for line in range(level.shape[1 - along]):
                row = shifted[:, line] if along == 0 else shifted[line, :]
                start = None
                for k in range(len(row) + 1):
                    if k < len(row) and row[k]:
                        start = k if start is None else start
                        continue
                    if start is not None and k - start >= least:
                        cells = [(j + ox, line + oz) if along == 0 else (line + ox, j + oz) for j in range(start, k)]
                        yield side, cells, min(self.top(x, z) for x, z in cells)
                    start = None

    def top(self, x, z) -> int:
        """Die oberste Schicht der Mauersäule (Schießscharten zählen nicht als Ende)."""
        cx, _, cz = self.work.cell(x, 0, z)
        column, gap, high = self.closed[cx, self.floor:, cz], 0, 0
        for y, wall in enumerate(column):
            if wall:
                high, gap = y, 0
            else:
                gap += 1
                if gap > 2:
                    break
        return high


# ---------------------------------------------------------------------------------------------------------------- Mauern
def walls(work: Work, s: dict, gate, banner=None) -> None:
    """Sockel, Gurtgesims, Lisenen, Rundbogenfries und Kragsteine unter der Brüstung; in den Feldern dazwischen Banner und Laternen."""
    outline, masonry = Outline(work), {s["wall"], s["worn"], s["mossy"], s["base"]}

    def stone(x, y, z):
        n = _noise(x, y, z)
        return s["worn"] if n > 0.86 else s["wall"]

    def road(x, z):
        """vor dem Tor bleibt es frei"""
        return gate and abs(x - gate[0]) <= gate[2] + 1 and z > gate[1] - 2

    def swap(x, y, z, state):
        if work.at(x, y, z) in masonry:
            work.put(x, y, z, state, True)

    for side, cells, low in list(outline.runs(3)):
        dx, dz = STEP[side]
        inward = BACK[side]
        crown = low - 1                 # so hoch liegt der Wehrgang: darüber die Brüstung
        if crown < 4:
            continue
        for x, z in cells:
            if work.name(x, 0, z).endswith("door") or work.name(x, 1, z).endswith("door"):
                continue
            swap(x, 0, z, s["base"])
            swap(x, 1, z, s["base"])
            swap(x, 2, z, s["trim"])
            if not road(x + dx, z + dz) and work.full(x, 0, z) and work.full(x, 1, z):
                work.put(x + dx, 0, z + dz, stairs(s["base_stairs"], inward))
        # Kragsteine unter der Brüstung
        battlement = any(outline.wall(x, low + 1, z) for x, z in cells) and any(not outline.wall(x, low + 1, z) for x, z in cells)
        if battlement:
            for x, z in cells:
                if work.full(x, crown, z):
                    work.put(x + dx, crown, z + dz, stairs(s["trim_stairs"], inward, "top"))
        if len(cells) < 11 or not battlement:
            continue
        # Lisenen: schmale Pfeiler in gleichem Abstand, dazwischen ein Bogenfries
        last, pillars = -9, []
        for k in range(2, len(cells) - 2):
            x, z = cells[k]
            a, c = x + dx, z + dz
            if k - last < 5 or road(a, c) or not all(work.full(x, y, z) and (work.free(a, y, c) or y == 0) for y in range(crown)):
                continue
            last = k
            pillars.append(k)
            for y in range(crown):
                work.put(a, y, c, s["base"] if y < 2 else s["trim"] if y in (2, crown - 1) else stone(a, y, c), True)
        tangent = (abs(dz), abs(dx))
        for k in pillars:
            x, z = cells[k]
            for way in (-1, 1):
                a, c = x + dx + way * tangent[0], z + dz + way * tangent[1]
                if 0 <= k + way < len(cells) and work.full(a - dx, crown - 1, c - dz):
                    toward = next(name for name, step in STEP.items() if step == (-way * tangent[0], -way * tangent[1]))
                    work.put(a, crown - 1, c, stairs(s["trim_stairs"], toward, "top"))
        for number, (k, next_) in enumerate(zip(pillars, pillars[1:])):
            x, z = cells[(k + next_) // 2]
            a, c = x + dx, z + dz
            if road(a, c) or not all(work.full(x, y, z) for y in range(crown - 3, crown + 1)):
                continue
            if banner and crown >= 6 and (side == "south" or number % 2):
                hang(work, banner, a, crown - 1, c, side)
            elif not number % 2 and work.name(a, crown, c).endswith("_stairs") and work.free(a, crown - 1, c):
                work.put(a, crown, c, s["trim"], True)
                work.put(a, crown - 1, c, lantern(True))


def hang(work: Work, banner, x, y, z, side: str) -> bool:
    """Hängt ein Banner des Reichs an die Wand (Farbe, Muster)."""
    if not (work.free(x, y, z) and work.free(x, y - 1, z)):
        return False
    color, nbt = banner
    work.put(x, y, z, f"{M}{color}_wall_banner[facing={side}]")
    work.data(x, y, z, {**nbt})
    return True


def windows(work: Work, s: dict) -> None:
    """Jedes Fenster nach draußen bekommt eine Bank und ein Gesims darüber – so werfen die Wände Schatten."""
    closed = work.table(_closed)
    open_above = np.ones(closed.shape, bool)
    open_above[:, :-1] = ~np.logical_or.accumulate(closed[:, ::-1], axis=1)[:, ::-1][:, 1:]
    panes = [i for i, state in enumerate(work.java) if re.search(r"glass_pane|stained_glass$|:glass$", state.partition("[")[0])]
    mask = np.isin(work.cells, panes)
    for cx, cy, cz in np.argwhere(mask):
        if mask[cx, cy - 1, cz]:
            continue
        high = cy
        while mask[cx, high + 1, cz]:
            high += 1
        x, y, z = cx + work.o[0], cy + work.o[1], cz + work.o[2]
        top = y + high - cy
        for side, (dx, dz) in STEP.items():
            far = [work.cell(x + k * dx, y, z + k * dz) for k in (2, 3, 4)]
            if not any(c is None or open_above[c] and not closed[c] for c in far) or not all(work.free(x + dx, k, z + dz) for k in range(y - 1, top + 2)):
                continue
            ledge = s["trim_slab"]
            if "planks" in work.at(x, y - 1, z) or "planks" in work.at(x, top + 1, z):        # am Fachwerk aus Holz
                ledge = f"{M}{s['wood']}_slab"
            if work.full(x, y - 1, z):
                work.put(x + dx, y - 1, z + dz, slab(ledge, "top"))
            if work.full(x, top + 1, z):
                work.put(x + dx, top + 1, z + dz, slab(ledge, "bottom"))


# ---------------------------------------------------------------------------------------------------------------- das Tor
def find_gate(work: Work):
    """(Mitte x, z der Gitter, halbe Breite, Höhe der Durchfahrt, vorderste Mauerschicht) – das Tor zeigt nach Süden."""
    bars = [c for c in work.find(r"iron_bars") if c[1] == 0]
    if not bars:
        return None
    z = max(c[2] for c in bars)
    xs = [c[0] for c in bars if c[2] == z]
    x, half = (min(xs) + max(xs)) // 2, (max(xs) - min(xs)) // 2
    high = 1
    while not work.full(x, high, z + 1) and high < 9 and not work.name(x, high, z).endswith("stairs") and work.name(x, high, z) == "iron_bars":
        high += 1
    front = z
    while work.full(x - half - 1, 1, front + 1) and front < z + 14:
        front += 1
    return x, z, half, high, front


def portal(work: Work, s: dict, gate, great: bool, banner=None) -> None:
    """Ein Portal vor der Durchfahrt: Gewände und Bogen aus Zierstein, darüber ein Giebel mit dem Banner, daneben Laternen – davor Löwen auf Sockeln oder
    Feuerkörbe."""
    x, _, half, high, front = gate
    z, wide = front + 1, half + 1
    head = high
    while work.free(x, head, front) and head < high + 3:
        head += 1
    for side in (-1, 1):
        inner, outer = ("east", "west") if side < 0 else ("west", "east")
        for y in range(head + 1):
            work.put(x + side * wide, y, z, s["base"] if y == 0 else s["trim"], True)
        work.put(x + side * half, head - 1, z, stairs(s["trim_stairs"], outer, "top", "straight"))
        work.put(x + side * wide, head + 1, z, stairs(s["roof_stairs"], inner, "bottom", "straight"), True)
        # Laternen an Auslegern
        a = x + side * (wide + 1)
        if work.free(a, 3, z) and work.free(a, 2, z):
            work.put(a, 3, z, s["trim"])
            work.put(a, 2, z, lantern(True))
    for dx in range(-half, half + 1):
        work.put(x + dx, head, z, s["trim"], True)
        for k in range(wide - abs(dx) + 1):
            top = k == wide - abs(dx)
            state = s["trim"] if not top else s["roof"] if dx == 0 else stairs(s["roof_stairs"], "west" if dx > 0 else "east", "bottom", "straight")
            work.put(x + dx, head + 1 + k, z, state, True)
    work.put(x, head + 2 + wide, z, s["post"] + "[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    if banner:
        hang(work, banner, x, head + wide, z + 1, "south")
    place = z + 2
    for side in (-1, 1):
        a = x + side * (wide + 1)
        if great:
            for k, state in enumerate((K + "statue_pedestal", K + "lion_statue[facing=south,half=lower]", K + "lion_statue[facing=south,half=upper]")):
                work.put(a, k, place, state)
            brazier(work, s, a, place + 3)
        else:
            brazier(work, s, a, place)


def brazier(work: Work, s: dict, x, z, y=0) -> bool:
    """Ein Feuerkorb auf einem Pfeiler."""
    if not all(work.free(x, y + k, z) for k in range(3)):
        return False
    work.put(x, y, z, s["trim"])
    work.put(x, y + 1, z, s["post"] + "[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    work.put(x, y + 2, z, M + "campfire[facing=south,lit=true,signal_fire=false,waterlogged=false]")
    return True


# ---------------------------------------------------------------------------------------------------------------- der Hof
LEGEND = {
    "_": AIR, "t": "{trim}", "b": "{base}", "f": "{floor}", "w": "{wall}", "h": "{trim_slab}[type=bottom,waterlogged=false]", "p": "{path}",
    "W": M + "water[level=0]", "P": "{post}[east=none,north=none,south=none,up=true,waterlogged=false,west=none]", "G": M + "grass_block[snowy=false]",
    "D": M + "coarse_dirt", "r": K + "garden_rose", "l": K + "lavender", "c": K + "topiary_cone[facing=south,half=lower]", "C": K + "topiary_cone[facing=south,half=upper]",
    "o": K + "topiary_ball", "q": K + "statue_pedestal", "k": K + "king_statue[facing=south,half=lower]", "K": K + "king_statue[facing=south,half=upper]",
    "n": K + "knight_statue[facing=south,half=lower]", "N": K + "knight_statue[facing=south,half=upper]", "H": M + "hay_block[axis=y]", "x": M + "hay_block[axis=x]",
    "T": M + "target[power=0]", "B": M + "barrel[facing=up,open=false]", "v": M + "barrel[facing=south,open=false]", "s": "{wood}_slab[type=bottom,waterlogged=false]",
    "S": "{wood}_slab[type=top,waterlogged=false]", "z": "{wood}_fence[east=false,north=false,south=false,waterlogged=false,west=false]", "j": M + "carved_pumpkin[facing=south]",
    "L": "{log}[axis=x]", "M": "{log}[axis=z]", "Y": "{log}[axis=y]", "1": K + "wagon_wheel[face=wall,facing=west]", "2": K + "wagon_wheel[face=wall,facing=east]",
    "m": M + "melon", "u": M + "pumpkin", "i": M + "lantern[hanging=false,waterlogged=false]", "3": K + "oak_bench[facing=south]", "4": K + "oak_bench[facing=north]",
    "5": K + "oak_bench[facing=west]", "6": K + "oak_bench[facing=east]", "g": M + "composter[level=5]", "y": M + "chiseled_stone_bricks",
}

FOUNTAIN = Pattern(["""
 .fffff.
 ftttttf
 ftWWWtf
 ftWtWtf
 ftWWWtf
 ftttttf
 .fffff.""", """
 ???????
 ??hhh??
 ?h...h?
 ?h.y.h?
 ?h...h?
 ??hhh??
 ???????""", """
 .......
 .......
 .......
 ...k...
 .......
 .......
 .......""", """
 .......
 .......
 .......
 ...K...
 .......
 .......
 ......."""], LEGEND, -1)

SMALL_FOUNTAIN = Pattern(["""
 .fff.
 ftWtf
 fWtWf
 ftWtf
 .fff.""", """
 ?????
 ?h.h?
 ?.P.?
 ?h.h?
 ?????""", """
 .....
 .....
 ..i..
 .....
 ....."""], LEGEND, -1)

STATUE = Pattern(["""
 fffff
 fGfGf
 fffff
 fGfGf
 fffff""", """
 ?????
 ?r?r?
 ??q??
 ?r?r?
 ?????""", """
 .....
 .....
 ..n..
 .....
 .....""", """
 .....
 .....
 ..N..
 .....
 ....."""], LEGEND, -1)

GARDEN = Pattern(["""
 fffffff
 fGGfGGf
 fGGfGGf
 fffffff
 fGGfGGf
 fGGfGGf
 fffffff""", """
 ???????
 ?cl?lc?
 ?lr?rl?
 ???????
 ?lr?rl?
 ?cl?lc?
 ???3???""", """
 .......
 .C...C.
 .......
 .......
 .......
 .C...C.
 ......."""], LEGEND, -1)

BED = Pattern(["""
 GGG
 GGG
 GGG""", """
 lrl
 rcr
 lrl""", """
 ...
 .C.
 ..."""], LEGEND, -1)

TRAINING = Pattern(["""
 DDDDD
 DDDDD
 DDDDD
 DDDDD""", """
 x?z?x
 ?????
 ?????
 ?????""", """
 T.H.T
 .....
 .....
 .....""", """
 ..j..
 .....
 .....
 ....."""], LEGEND, -1)

CART = Pattern(["""
 ?????
 ?1s2?
 ?1s2?
 ??z??""", """
 .....
 ..x..
 ..B..
 ....."""], LEGEND, 0)

STACK = Pattern(["""
 BvH
 xB?""", """
 .B.
 H.."""], LEGEND, 0)

WOODPILE = Pattern(["""
 LLL
 LLL
 ??Y""", """
 LLL
 ...
 ..."""], LEGEND, 0)

HARVEST = Pattern(["""
 DDDD
 DDDD""", """
 umgB
 mu?x"""], LEGEND, -1)


def tree(work: Work, x, z, kind: str, y=0) -> bool:
    """Ein Hofbaum: Stamm und eine Krone aus Laub, das nicht verfällt; ringsum eine Bank."""
    tall = 4 + work.random.randrange(2)
    leaves = f"{M}{kind}_leaves[distance=7,persistent=true,waterlogged=false]"
    crown = [(0, 1.6), (1, 2.5), (2, 2.4), (3, 1.4)] if kind != "spruce" else [(-1, 2.3), (0, 1.5), (1, 2.0), (2, 1.2), (3, 1.0), (4, 0.4)]
    if not all(work.free(x + a, y + tall - 1 + k, z + c) for k, r in crown for a in range(-2, 3) for c in range(-2, 3) if a * a + c * c <= r * r):
        return False
    if not all(work.free(x, y + k, z) for k in range(tall)):
        return False
    for k in range(tall + 1):
        work.put(x, y + k, z, f"{M}{kind}_log[axis=y]")
    for k, r in crown:
        for a in range(-2, 3):
            for c in range(-2, 3):
                if a * a + c * c <= r * r and (a or c or k > 1) and (a * a + c * c < 4 or work.random.random() < 0.8):
                    work.put(x + a, y + tall - 1 + k, z + c, leaves)
    work.put(x, y - 1, z, M + "rooted_dirt", True)
    return True


def yard(work: Work, s: dict, gate, climate: str, great: bool) -> None:
    """Der Hof: freie Flächen bekommen, was dort Platz hat – die größte zuerst."""
    outline, rng = Outline(work), work.random
    closed, floor = outline.closed, outline.floor
    path = {s["path"], M + "coarse_dirt"}
    ground = work.table(lambda t: re.match(r"minecraft:(grass_block|dirt|coarse_dirt|gravel|packed_mud|podzol|sand|mud)", t) is not None or t in path)[:, floor - 1]
    paved = work.table(lambda t: t in path)[:, floor - 1]
    lawn = work.table(lambda t: t.startswith("minecraft:grass_block"))[:, floor - 1]
    clear = work.table(lambda t: not t or is_soft(t))
    open_sky = ~closed[:, floor + 3:].any(axis=1)
    inside = ~outline.outside[:, floor] & ground & open_sky & clear[:, floor] & clear[:, floor + 1] & clear[:, floor + 2]
    # breite Wege bleiben frei: Pflaster, das auch ringsum Pflaster ist
    count = sum(np.roll(np.roll(paved, a, 0), c, 1).astype(int) for a in (-1, 0, 1) for c in (-1, 0, 1))
    road = paved & (count >= 6)
    road |= sum(np.roll(np.roll(road, a, 0), c, 1).astype(int) for a in (-1, 0, 1) for c in (-1, 0, 1)) >= 1
    usable = inside & ~road
    for x, y, z in work.busy:
        c = work.cell(x, 0, z)
        if c and y in (0, 1, 2):
            usable[max(0, c[0] - 1):c[0] + 2, max(0, c[2] - 1):c[2] + 2] = False
    # vor Türen, Leitern und Treppen bleibt Platz
    for x, y, z in work.find(r"(door\[.*half=lower|ladder\[|_stairs\[)"):
        c = work.cell(x, y, z)
        if y in (0, 1) and c:
            usable[max(0, c[0] - 2):c[0] + 3, max(0, c[2] - 2):c[2] + 3] = False
    if climate == "arid":               # im Süden wächst im Hof kein Rasen
        for cx, cz in np.argwhere(lawn & ~outline.outside[:, floor]):
            work.cells[cx, floor - 1, cz] = work.number(M + ("coarse_dirt" if _noise(cx // 2, 0, cz // 2) < 0.6 else "packed_mud"))
    else:                               # sonst: Rasen statt verstreuter Erdflecken
        for cx, cz in np.argwhere(paved & ~road & inside):
            work.cells[cx, floor - 1, cz] = work.number(M + "grass_block[snowy=false]")
    words = {**s, "wood": M + s["wood"], "log": f"{M}{s['wood']}_log"}
    kind = {"cold": "spruce", "arid": "acacia"}.get(climate, "oak")

    def distance(field):
        out, now, k = np.zeros(field.shape, np.int32), field.copy(), 0
        while now.any():
            k += 1
            out[now] = k
            next_ = now.copy()
            next_[1:] &= now[:-1]
            next_[:-1] &= now[1:]
            next_[:, 1:] &= now[:, :-1]
            next_[:, :-1] &= now[:, 1:]
            next_[1:, 1:] &= now[:-1, :-1]
            next_[:-1, :-1] &= now[1:, 1:]
            next_[1:, :-1] &= now[:-1, 1:]
            next_[:-1, 1:] &= now[1:, :-1]
            next_[[0, -1]] = False
            next_[:, [0, -1]] = False
            now = next_
        return out

    def settle(size: int, job, near=None) -> bool:
        """Sucht einen Platz für ein Quadrat mit halber Kante `size` (dazu ein Schritt ringsum) und baut dort."""
        far = distance(usable)
        spots = np.argwhere(far > size + 1)
        if not len(spots):
            return False
        order = sorted(spots.tolist(), key=lambda c: (-min(int(far[c[0], c[1]]), size + 3), _noise(c[0], 7, c[1])))
        for cx, cz in order[:24]:
            x, z = cx + work.o[0], cz + work.o[2]
            if job(x, z):
                usable[max(0, cx - size - 1):cx + size + 2, max(0, cz - size - 1):cz + size + 2] = False
                return True
        return False

    def stamp(pattern, over=None):
        return lambda x, z: work.stamp(pattern, x, 0, z, over if over is not None else rng.randrange(4), words)
    plan = [(3, stamp(FOUNTAIN, 0))] if great else []
    plan += [(3, stamp(GARDEN)), (2, lambda x, z: tree(work, x, z, kind)), (2, stamp(TRAINING)), (2, stamp(STATUE, 0)), (2, stamp(SMALL_FOUNTAIN, 0))]
    if not great:
        plan = [(2, stamp(SMALL_FOUNTAIN, 0)), (2, lambda x, z: tree(work, x, z, kind)), (2, stamp(TRAINING))] + plan
    for size, job in plan:
        settle(size, job)
    for _ in range(3 if great else 1):
        settle(2, lambda x, z: tree(work, x, z, kind))
    small = [CART, STACK, WOODPILE, BED, HARVEST, BED, STACK]
    rng.shuffle(small)
    for pattern in small[:7 if great else 4]:
        settle(2 if pattern is CART else 1, stamp(pattern))
    # entlang der breiten Wege: Kugelbüsche im Takt
    near = sum(np.roll(np.roll(road, a, 0), c, 1).astype(int) for a in (-1, 0, 1) for c in (-1, 0, 1)) >= 1
    for cx, cz in np.argwhere(near & usable):
        if (cx + cz) % 4 == 0 and not dry_spot(climate):
            work.put(cx + work.o[0], 0, cz + work.o[2], K + "topiary_ball")
            usable[cx, cz] = False
    # am Fuß der Mauern und Häuser: Büsche und Blumen, dazwischen freier Rasen
    foot = np.zeros(usable.shape, bool)
    full = closed[:, floor]
    foot[1:] |= full[:-1]
    foot[:-1] |= full[1:]
    foot[:, 1:] |= full[:, :-1]
    foot[:, :-1] |= full[:, 1:]
    plants = GROWTH[climate if climate in GROWTH else "temperate"]
    for cx, cz in np.argwhere(usable):
        n, patch = _noise(cx, 3, cz), _noise(cx // 3, 4, cz // 3)
        share = 0.62 if foot[cx, cz] and patch < 0.55 else 0.0 if foot[cx, cz] else 0.13
        if n < share:
            kinds = plants["foot"] if foot[cx, cz] else plants["lawn"]
            work.put(cx + work.o[0], 0, cz + work.o[2], kinds[int(_noise(cx, 5, cz) * len(kinds))])
            if work.name(cx + work.o[0], -1, cz + work.o[2]) not in ("grass_block", "coarse_dirt"):       # (auf Lehm hält keine Pflanze)
                work.put(cx + work.o[0], -1, cz + work.o[2], M + "coarse_dirt", True)


def dry_spot(climate: str) -> bool:
    return climate == "arid"


def _leaves(kind: str) -> str:
    return f"{M}{kind}_leaves[distance=7,persistent=true,waterlogged=false]"


#: Was am Mauerfuß und auf dem Rasen wächst
GROWTH = {
    "temperate": {"foot": [_leaves("oak"), _leaves("azalea"), _leaves("flowering_azalea"), K + "garden_rose", K + "lavender", M + "fern", M + "oxeye_daisy"],
                  "lawn": [M + "short_grass"] * 7 + [M + "poppy", M + "cornflower", M + "oxeye_daisy", M + "dandelion"]},
    "cold": {"foot": [_leaves("spruce"), _leaves("spruce"), M + "fern", K + "lavender", M + "sweet_berry_bush[age=1]"], "lawn": [M + "short_grass"] * 4 + [M + "fern"] * 3},
    "arid": {"foot": [_leaves("acacia"), M + "dead_bush", M + "terracotta", K + "lavender"], "lawn": [M + "short_dry_grass"]},
}


# ---------------------------------------------------------------------------------------------------------------- Türme
def turret(work: Work, s: dict, cx: int, cz: int, deck: int = 16) -> None:
    """Zwei der vier dicken Ecktürme tragen statt des Kegeldachs einen Zinnenkranz und darin einen schlanken Aufsatz mit spitzem Helm (Butterfassturm):
    So gleicht kein Turm dem Nachbarn. `deck`: Boden der Wehrplatte."""
    flag = next(((x, y, z) for x, y, z in work.find(r"_banner\[rotation") if (x, z) == (cx, cz) and y > deck), None)
    pole = (work.at(*flag), work.nbt(*flag)) if flag else None
    for x in range(-10, 11):
        for z in range(-10, 11):
            for y in range(deck + 4, deck + 32):
                c = work.cell(cx + x, y, cz + z)
                if c and x * x + z * z <= 100 and work.cells[c] >= 0:
                    work.cells[c] = -1
    if flag:
        work.sample.data["block_entities"] = [e for e in work.sample.data["block_entities"] if tuple(e["pos"]) != flag]
    for x in range(-8, 9):
        for z in range(-8, 9):
            d = float(np.hypot(x, z))
            if 6.0 < d <= 7.4:                      # der Zinnenkranz auf dem Wehrgang
                if int(np.floor((np.arctan2(z, x) + np.pi) * 24 / (2 * np.pi) + 0.25)) % 2:
                    work.put(cx + x, deck + 4, cz + z, s["wall"], True)
                else:
                    work.put(cx + x, deck + 4, cz + z, slab(s["wall_slab"]), True)
    high = deck + 13
    for x in range(-2, 3):
        for z in range(-2, 3):
            d = float(np.hypot(x, z))
            if d > 2.3:
                continue
            for y in range(deck + 1, high + 1):
                shell = d > 1.2
                window = shell and (x == 0 or z == 0) and y in (deck + 4, deck + 5, high - 3, high - 2)
                state = (s["window"] + "[east=false,north=false,south=false,waterlogged=false,west=false]" if window else s["trim"] if y in (deck + 8, high) else
                         s["base"] if y == deck + 1 else s["worn"] if _noise(cx + x, y, cz + z) > 0.86 else s["wall"]) if shell else AIR
                work.put(cx + x, y, cz + z, state, True)
    for y in (deck + 5, high - 2):
        work.put(cx, y - 1, cz, s["trim"], True)
        work.put(cx, y, cz, lantern(False), True)
    for x in range(-4, 5):
        for z in range(-4, 5):
            d = float(np.hypot(x, z))
            if 2.3 < d <= 3.3:
                work.put(cx + x, high, cz + z, ring_stair(s["trim_stairs"], "top", x, z, 3.3), True)
            if d <= 3.3:
                ring = d > 2.3
                work.put(cx + x, high + 1, cz + z, s["wall"] if ring else M + s["wood"] + "_planks", True)
                for y in (high + 2, high + 3):
                    gap = ring and y == high + 3 and (x == 0 or z == 0)
                    work.put(cx + x, y, cz + z, s["wall"] if ring and not gap else AIR, True)
    work.put(cx, high + 2, cz, lantern(False), True)
    peak = cone(work, cx, cz, high + 4, 4.1, s["roof"], s["roof_stairs"])
    fence = f"{M}{s['wood']}_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
    for y in (peak + 1, peak + 2):
        work.put(cx, y, cz, fence, True)
    if pole:
        work.put(cx, peak + 3, cz, pole[0], True)
        if pole[1]:
            work.data(cx, peak + 3, cz, pole[1])


# ---------------------------------------------------------------------------------------------------------------- Säle, Kammern, Türme innen
CANDLES = M + "candle[candles=3,lit=true,waterlogged=false]"
INSIDE = {
    **LEGEND, "a": M + "smithing_table", "e": M + "grindstone[face=floor,facing=south]", "d": M + "anvil[facing=south]", "E": M + "fletching_table",
    "Q": M + "bookshelf", "R": M + "lectern[facing=south,has_book=false,powered=false]", "O": M + "cartography_table", "I": K + "oak_table[east=false,north=false,south=false,west=false]",
    "7": K + "oak_chair[facing=south]", "8": K + "oak_chair[facing=north]", "9": K + "oak_chair[facing=west]", "0": K + "oak_chair[facing=east]", "V": CANDLES,
    "X": M + "campfire[facing=south,lit=true,signal_fire=false,waterlogged=false]", "Z": "{trim_stairs}[facing=west,half=top,shape=straight,waterlogged=false]",
    "J": "{trim_stairs}[facing=east,half=top,shape=straight,waterlogged=false]", "A": M + "brewing_stand[has_bottle_0=false,has_bottle_1=false,has_bottle_2=false]",
    "F": M + "water_cauldron[level=3]", "U": M + "cauldron", "$": K + "crystal_ball", "%": K + "cheese_wheel[facing=south,servings_eaten=0]",
    "&": K + "feast[facing=south,servings_eaten=0]", "+": M + "potted_fern", "*": M + "potted_poppy", "/": M + "cake[bites=0]", "#": M + "decorated_pot[cracked=false,facing=south,waterlogged=false]",
    "=": "{wood}_slab[type=top,waterlogged=false]", "~": M + "white_carpet", "!": M + "loom[facing=south]", "N": K + "knight_statue[facing=south,half=upper]",
    "n": K + "knight_statue[facing=south,half=lower]", "^": "sword", "<": "axe", ">": "bow", "(": "shield", ")": "crossbow",
}
#: Vorlagen an der Wand: Die oberste Zeile liegt an der Mauer, der Raum davor (die Vorderseite nach Süden)
WALL = {
    "fireplace": Pattern(["""
 tXt
 ???""", """
 t.t
 ???""", """
 JtZ
 ???""", """
 .w.
 ..."""], INSIDE, 0, wall=True),
    "armory": Pattern(["""
 aed
 ???""", """
 ^<(
 ???"""], INSIDE, 0, wall=True),
    "weapons": Pattern(["""
 BEB
 ???""", """
 >^)
 ???"""], INSIDE, 0, wall=True),
    "knight": Pattern(["""
 n
 ?""", """
 N
 ?"""], INSIDE, 0, wall=True),
    "books": Pattern(["""
 QQQ
 ???""", """
 QQQ
 ???""", """
 QVQ
 ..."""], INSIDE, 0, wall=True),
    "desk": Pattern(["""
 QIO
 ?8?""", """
 QV+
 ?.?"""], INSIDE, 0, wall=True),
    "stores": Pattern(["""
 vBH
 ???""", """
 v.H
 ???"""], INSIDE, 0, wall=True),
    "crops": Pattern(["""
 umg
 ???""", """
 u..
 ???"""], INSIDE, 0, wall=True),
    "alchemy": Pattern(["""
 QIU
 ???""", """
 QA.
 ???"""], INSIDE, 0, wall=True),
    "loom": Pattern(["""
 !#
 ??"""], INSIDE, 0, wall=True),
    "bench": Pattern(["""
 3
 ?"""], INSIDE, 0, wall=True),
}
MIDDLE = {
    "table": Pattern(["""
 ?????
 ?0I9?
 ?????""", """
 .....
 ..&..
 ....."""], INSIDE),
    "feast": Pattern(["""
 ?777?
 ?===?
 ?888?""", """
 .....
 .&V%.
 ....."""], INSIDE),
    "globe": Pattern(["""
 ???
 ?I?
 ???""", """
 ...
 .$.
 ..."""], INSIDE),
}
#: Was in einen Raum gehört
ROOMS = {
    "hall": ["feast", "feast", "knight", "knight", "bench", "bench", "bench", "bench"],
    "chamber": ["fireplace", "books", "desk", "knight", "loom"],
    "barracks": ["armory", "table", "weapons", "bench", "stores"],
    "stores": ["stores", "stores", "crops", "table", "weapons"],
    "armory": ["armory", "weapons", "knight", "table", "knight", "bench"],
    "library": ["books", "desk", "globe", "books", "bench"],
    "guard": ["fireplace", "table", "weapons", "bench", "stores"],
    "alchemy": ["alchemy", "globe", "books", "stores"],
}
ARMS = {"sword": "iron_sword", "axe": "iron_axe", "bow": "bow", "shield": "shield", "crossbow": "crossbow"}


def rooms(work: Work, outline: Outline):
    """Überdachte Räume: (y, Feld der freien Bodenzellen, lichte Höhe)."""
    clear = work.table(lambda t: not t or is_soft(t) or "carpet" in t)
    carpet = work.table(lambda t: "carpet" in t)
    ground = work.table(lambda t: bool(t) and (is_full(t) or "type=top" in t))
    covered = np.zeros(clear.shape, bool)
    covered[:, :-1] = np.logical_or.accumulate(outline.closed[:, ::-1], axis=1)[:, ::-1][:, 1:]
    stand = clear.copy()
    stand[:, 0] = False
    stand[:, 1:] &= ground[:, :-1]
    stand[:, :-1] &= clear[:, 1:]
    stand &= covered & ~outline.outside
    for y in range(outline.floor, stand.shape[1] - 3):
        rest = stand[:, y].copy()
        while rest.any():
            seed = np.zeros(rest.shape, bool)
            seed[tuple(np.argwhere(rest)[0])] = True
            room = flood(rest, seed)
            rest &= ~room
            if room.sum() < 12:
                continue
            heads = []
            for cx, cz in np.argwhere(room)[::3]:
                up = np.flatnonzero(outline.closed[cx, y:, cz])
                heads.append(int(up[0]) if len(up) else 99)
            yield y + work.o[1], room & ~carpet[:, y], int(np.median(heads)), room


def dais(work: Work, s: dict) -> None:
    """In Java liegt das Podest des Throns immer in der Mitte der Burg (CastleKit.throne rechnet mit x statt mit der Mitte des Bergfrieds): Steht der Bergfried
    seitlich, schwebt der Thron, und das Podest ragt durch die Mauer in den Hof. Hier kommt es unter den Thron."""
    seats = [(x, y, z) for x, y, z in work.find(rf"{s['wood']}_stairs\[facing=north,half=bottom") if y > 3 and work.at(x, y - 1, z) in ("", AIR)
             and work.name(x - 1, y, z).endswith("_stairs") and work.name(x + 1, y, z).endswith("_stairs")]
    for x, y, z in seats:
        reach = [next((k for k in range(1, 14) if work.full(x + way * k, y + 1, z) and work.full(x + way * k, y + 3, z)), 0) for way in (-1, 1)]
        for a in range(-3, 4):
            for c in (z, z + 1):
                if work.at(a, y - 1, c) != s["trim"] and not work.at(a, y - 1, c).startswith(s["trim_stairs"]):
                    continue
                wall = a in (x - reach[0], x + reach[1])
                work.put(a, y - 1, c, s["wall"] if wall else AIR, True)
        for a in range(-min(3, reach[0] - 1), min(3, reach[1] - 1) + 1):
            work.put(x + a, y - 1, z, s["trim"], True)
            work.put(x + a, y - 1, z + 1, stairs(s["trim_stairs"], "north"), True)


def chests(work: Work, make_room: bool = True) -> None:
    """Truhen, die gegen ein Fass oder eine Wand blicken, drehen sich dorthin, wo Platz ist (`make_room`: notfalls weicht ein leeres Fass)."""
    for x, y, z in work.find(r"minecraft:(trapped_)?chest\[.*type=single"):
        state = work.at(x, y, z)
        facing = re.search(r"facing=(\w+)", state)[1]
        ahead = {side: (x + dx, y, z + dz) for side, (dx, dz) in STEP.items()}
        if not is_full(work.at(*ahead[facing])):
            continue
        side = next((d for d, at in ahead.items() if work.free(*at)), None)
        if side is None and not make_room:
            continue
        if side is None:
            side = next((d for d, at in ahead.items() if work.name(*at) == "barrel" and "LootTable" not in (work.nbt(*at) or {}) and work.name(at[0], y + 1, at[2]) != "barrel"), None)
            if side is None:
                continue
            work.put(*ahead[side], AIR, True)
        work.put(x, y, z, state.replace(f"facing={facing}", f"facing={side}"), True)


def furnish(work: Work, s: dict, info: dict, great: bool) -> None:
    """Richtet die Räume ein: was dort steht, sagt, was für ein Raum es ist; leere Turmstuben bekommen der Reihe nach eine Aufgabe."""
    outline, rng = Outline(work), work.random
    words = {**s, "wood": M + s["wood"], "log": f"{M}{s['wood']}_log"}
    beds, stocks = work.find(r"_bed\[.*part=foot"), work.find(r"(chest|barrel)\[")

    def near(field):
        return sum(np.roll(np.roll(field, a, 0), c, 1).astype(int) for a in (-1, 0, 1) for c in (-1, 0, 1)) >= 1
    thrones = [(x, y, z) for x, y, z in work.find(rf"{s['wood']}_stairs\[") if work.name(x - 1, y, z).endswith("_stairs") or work.name(x, y, z - 1).endswith("_stairs")]
    empty = ["armory", "library", "stores", "guard", "alchemy", "guard", "stores", "armory"]
    doors = work.find(r"door\[.*half=lower") + work.find(r"ladder\[") + work.find(r"_trapdoor\[")
    shift = rng.randrange(8)
    for y, room, high, floor in list(rooms(work, outline)):
        cells = np.argwhere(floor)
        (x0, z0), (x1, z1) = cells.min(0), cells.max(0)
        inside = lambda at, grow=1: at[1] in (y, y + 1) and x0 - grow <= at[0] - work.o[0] <= x1 + grow and z0 - grow <= at[2] - work.o[2] <= z1 + grow  # noqa: E731,B023
        area, sleepers = int(floor.sum()), sum(inside(b) for b in beds)
        if high < 3 or area > 420:
            continue
        throne = any(inside(a) for a in thrones) and area > 50 and y > 3
        kind = ("hall" if throne else "barracks" if sleepers > 1 else "chamber" if sleepers else None)
        if kind is None:
            if area < 14 or area > 240 or min(x1 - x0, z1 - z0) < 3:
                continue
            kind = empty[shift % len(empty)] if not sum(inside(c) for c in stocks) or y > 2 else "stores"
            shift += 1
        usable = room.copy()
        # führt ein Weg hinein? (Tür, Leiter, Luke, offener Durchgang)
        wide = floor.copy()
        wide[1:] |= floor[:-1]
        wide[:-1] |= floor[1:]
        wide[:, 1:] |= floor[:, :-1]
        wide[:, :-1] |= floor[:, 1:]
        level = y - work.o[1]
        passage = wide & ~floor & ~outline.closed[:, level] & ~outline.closed[:, level + 1]
        if not passage.any() and not any(inside(d) for d in doors):
            continue
        for x, dy, z in doors:                    # vor Türen und Leitern bleibt es frei
            if dy in (y, y + 1, y - 1):
                a, c = x - work.o[0], z - work.o[2]
                usable[max(0, a - 1):a + 2, max(0, c - 1):c + 2] = False
        usable &= ~near(passage)
        for x, dy, z in stocks:                   # und vor Truhen
            facing = re.search(r"facing=(north|south|east|west)", work.at(x, dy, z))
            if facing and dy == y:
                a, c = x + STEP[facing[1]][0] - work.o[0], z + STEP[facing[1]][1] - work.o[2]
                usable[a, c] = False
        wanted = ROOMS[kind] + (ROOMS[kind][:3] if area > 110 and kind != "hall" else [])
        place(work, outline, words, usable, floor.copy(), y, high, wanted, rng)
    lights(work, s)


def lights(work: Work, s: dict) -> None:
    """Kein Raum bleibt finster: Wo die nächste Lampe weiter als sieben Schritte weg ist, kommt eine Fackel an die Wand oder ein Kronleuchter an die Decke."""
    outline = Outline(work)
    lamps = [at for at in work.find(r"lantern\[|torch|campfire\[.*lit=true|chandelier|candle\[.*lit=true|glowstone|lava|fire\[")]
    for y, _, high, floor in list(rooms(work, outline)):
        spots = [(int(a) + work.o[0], int(c) + work.o[2]) for a, c in np.argwhere(floor)]
        near = [at for at in lamps if y - 2 <= at[1] <= y + high]

        def far(x, z):
            return min((abs(x - a) + abs(z - c) + abs(b - y) for a, b, c in near), default=99)  # noqa: B023
        for _ in range(12):
            dark = sorted(((far(x, z), _noise(x, y, z), x, z) for x, z in spots), reverse=True)
            if not dark or dark[0][0] <= 8:
                break
            found = None
            for distance, _, x, z in dark:
                if distance <= 6:
                    break
                for side, (dx, dz) in STEP.items():
                    if high > 3 and work.free(x, y + 2, z) and work.full(x - dx, y + 2, z - dz) and not work.name(x - dx, y + 2, z - dz).endswith(("log", "leaves")):
                        found = (x, y + 2, z, f"{M}wall_torch[facing={side}]")
                        break
                if found is None and high >= 5 and work.full(x, y + high, z) and all(work.free(x, y + high - k, z) for k in (1, 2)):
                    work.put(x, y + high - 1, z, CHAIN)
                    found = (x, y + high - 2, z, K + "chandelier")
                if found:
                    break
            if not found:
                break
            work.put(*found)
            near.append(found[:3])
            lamps.append(found[:3])


def place(work, outline, words, usable, floor, y, high, wanted, rng) -> None:
    """Stellt die gewünschten Stücke an freie Wände oder in die Mitte; der Rest des Raums bleibt zusammenhängend begehbar."""
    def together(field):
        spots = np.argwhere(field)
        if not len(spots):
            return False
        seed = np.zeros(field.shape, bool)
        seed[tuple(spots[0])] = True
        return flood(field, seed).sum() == field.sum()

    def settle(pattern, x, z, quarter) -> bool:
        todo = list(pattern.cells(quarter, words))
        solid = {(x + a, z + c) for a, _, c, state, k in todo if state != "?" and k == 0}
        for a, b, c, state, _ in todo:
            cell = work.cell(x + a, y + b, z + c)
            if cell is None or b >= high or not work.free(x + a, y + b, z + c):
                return False
            if (b == 0 or state != "?") and not usable[cell[0], cell[2]]:
                return False
        if pattern.wall:                          # dahinter muss Mauer sein, kein Fenster
            dx, dz = STEP[BACK[SIDES[quarter]]]
            for a, b, c, state, _ in todo:
                if state != "?" and (x + a, z + c) in solid and (x + a + dx, z + c + dz) not in solid and not work.full(x + a + dx, y + b, z + c + dz):
                    return False
        after = floor.copy()
        for a, c in solid:
            after[a - work.o[0], c - work.o[2]] = False
        if not together(after):
            return False
        for a, b, c, state, _ in todo:
            if state == "?":
                continue
            if state in ARMS:                     # Waffen hängen in Rahmen an der Wand
                work.put(x + a, y + b, z + c, f"minecraft:frame[facing={SIDES[quarter]}]")
                work.data(x + a, y + b, z + c, {"id": "minecraft:frame", "Item": {"id": M + ARMS[state], "count": 1}, "ItemRotation": 0})
            else:
                work.put(x + a, y + b, z + c, state)
        floor[:] = after
        for a, _, c, _, _ in todo:
            usable[x + a - work.o[0], z + c - work.o[2]] = False
        return True

    for piece in wanted:
        pattern = WALL.get(piece) or MIDDLE[piece]
        spots = np.argwhere(usable).tolist()
        rng.shuffle(spots)
        if not pattern.wall:                      # Tische möglichst weit weg von den Wänden
            centre = np.argwhere(floor).mean(0) if floor.any() else (0, 0)
            spots.sort(key=lambda c: abs(c[0] - centre[0]) + abs(c[1] - centre[1]) if piece != "feast" else -abs(c[0] - centre[0]) * 0)
        done = False
        for cx, cz in spots[:160]:
            x, z = cx + work.o[0], cz + work.o[2]
            for quarter in range(4) if pattern.wall else (rng.randrange(4), 0, 1):
                if pattern.wall:
                    dx, dz = STEP[BACK[SIDES[quarter]]]
                    if not work.full(x + dx, y, z + dz):
                        continue
                if settle(pattern, x, z, quarter):
                    done = True
                    break
            if done:
                break


# ---------------------------------------------------------------------------------------------------------------- Burgen
def style_of(work: Work):
    """Der Baustil: Mauerstein und Dach, von denen am meisten verbaut ist."""
    ids, counts = np.unique(work.cells[work.cells >= 0], return_counts=True)
    used = {}
    for i, n in zip(ids, counts):
        name = work.java[i].partition("[")[0].partition(":")[2]
        used[name] = used.get(name, 0) + int(n)
    return max(((min(used.get(wall, 0), 9 * used.get(roof, 0)), style) for (wall, roof), style in STYLES.items()), key=lambda p: p[0])[1]


def gate_side(sample) -> int:
    """Um wie viele Vierteldrehungen muss die Burg gedreht werden, damit das Tor nach Süden zeigt?"""
    origin, cells = sample.merged()
    bars = [i for i, state in enumerate(sample.data["palette"]) if state.startswith("minecraft:iron_bars")]
    at = np.argwhere(np.isin(cells, bars)) + origin
    x, _, z = at[at[:, 1] == 0].mean(axis=0)
    side = ("east" if x > 0 else "west") if abs(x) > abs(z) else ("south" if z > 0 else "north")
    return -SIDES.index(side) % 4


@rule(r"castle/\w+")
def castle(sample):
    work = Work(sample, gate_side(sample))
    info, s = sample.info, style_of(work)
    great = info.get("seat") in ("stronghold", "fortress")
    if s["wall"] == M + "red_sandstone":
        s = recolor(work, s)
    gate = find_gate(work)
    color = info.get("field")
    pole = next((at for at in work.find(rf"{color}_wall_banner") if work.nbt(*at)), None)
    banner = (color, {k: v for k, v in work.nbt(*pole).items() if k not in ("x", "y", "z")}) if pole else None
    dais(work, s)
    chests(work)
    walls(work, s, gate, banner)
    if great and info["seat"] == "stronghold":
        for x, z in ((-30, -30), (30, 30)):
            turret(work, s, x, z)
    windows(work, s)
    portal(work, s, gate, great, banner)
    furnish(work, s, info, great)
    yard(work, s, gate, info.get("climate"), great)
    return work.done()


# ---------------------------------------------------------------------------------------------------------------- Wachtürme an den Grenzen
@rule(r"watch/\w+")
def watchtower(sample):
    origin, cells = sample.merged()
    door = next(state for state in sample.data["palette"] if "_door[" in state and "half=lower" in state)
    front = BACK[re.search(r"facing=(\w+)", door)[1]]
    work = Work(sample, -SIDES.index(front) % 4)
    s, round_ = style_of(work), sample.name.endswith("_round")
    if s["wall"] == M + "red_sandstone":
        s = recolor(work, s)
    x, y, z = next(at for at in work.find(r"_door\[.*half=lower"))
    # In Java steht hinter der Tür des runden Turms noch der dicke Sockel: Man kam nie hinein
    for k in range(1, 4):
        if not (work.at(x, y, z - k) and work.full(x, y, z - k)):
            break
        for b in (y, y + 1):
            work.put(x, b, z - k, AIR, True)
        work.put(x, y - 1, z - k, s["floor"], True)
    if work.full(x, y - 1, z + 1):                # die Schwelle: eine Stufe statt eines Klotzes
        work.put(x, y - 1, z + 1, stairs(s["base_stairs"], "north", "bottom", "straight"), True)
    top = max(b for _, b, _ in work.find(r"ladder\["))          # hier beginnt die Plattform
    if round_:
        for a in range(-5, 6):
            for c in range(-5, 6):
                d = float(np.hypot(a, c))
                if 3.2 < d <= 4.2 and not (c > 0 and abs(a) <= 1):
                    work.put(a, 0, c, ring_stair(s["base_stairs"], "bottom", a, c, 4.2))
                if 3.2 < d <= 4.2:
                    work.put(a, top - 1, c, ring_stair(s["trim_stairs"], "top", a, c, 4.2))
                if 2.2 < d <= 3.2 and work.at(a, top // 2 + 1, c) in (s["wall"], s["worn"]):
                    work.put(a, top // 2 + 1, c, s["trim"], True)
    else:
        for sx in (-1, 1):
            for sz in (-1, 1):                    # Eckpfeiler, auf denen die Plattform ruht
                for a, c in ((3 * sx, 2 * sz), (2 * sx, 3 * sz)):
                    for b in range(top - 1):
                        state = s["base"] if b < 2 else s["trim"] if b in (2, top - 3) else s["worn"] if _noise(a, b, c) > 0.86 else s["wall"]
                        if work.name(a, b, c) != "barrel":
                            work.put(a, b, c, state)
                    side = ("east" if a > 0 else "west") if abs(a) == 3 else ("south" if c > 0 else "north")
                    dx, dz = STEP[side]
                    work.put(a + dx, 0, c + dz, stairs(s["base_stairs"], BACK[side]))
        for side, (dx, dz) in STEP.items():       # Böschung und Gurtgesims an den Flächen dazwischen
            for k in (-1, 0, 1):
                a, c = 3 * dx + k * abs(dz), 3 * dz + k * abs(dx)
                if side != "south":
                    work.put(a, 0, c, stairs(s["base_stairs"], BACK[side]))
                if work.full(a - dx, top // 2, c - dz):
                    work.put(a, top // 2, c, slab(s["trim_slab"], "top"))
    windows(work, s)
    # neben der Tür: Laterne, Holz und Fässer
    for side in (-1, 1):
        a = x + side
        if work.free(a, y + 2, z + 1) and work.full(a, y + 2, z):
            work.put(a, y + 2, z + 1, f"{M}wall_torch[facing=south]")
    climate = "arid" if s["wall"] in (M + "mud_bricks", M + "terracotta", K + "hewn_sandstone") else "temperate"
    plants = GROWTH[climate]["foot"]
    for a in range(-6, 7):
        for c in range(-6, 7):
            d = max(abs(a), abs(c))
            if d in (4, 5) and not (c > 0 and abs(a) <= 2) and _noise(a // 2, 3, c // 2) < 0.4 and _noise(a, 4, c) < 0.6 and not any(work.at(a + i, 0, c + k) for i in (-1, 0, 1) for k in (-1, 0, 1)
                                                                                                                           if work.name(a + i, 0, c + k) in ("barrel", "ladder")):
                work.put(a, 0, c, plants[int(_noise(a, 5, c) * len(plants))])
    words = {**s, "wood": M + s["wood"], "log": f"{M}{s['wood']}_log"}
    for pattern, a, quarter in ((WOODPILE, -5, 3), (STACK, 5, 1)):
        work.stamp(pattern, a, 0, 1, quarter, words)
    lights(work, s)
    return work.done()
