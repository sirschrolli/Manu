"""Kleinigkeiten für Minecrafts kahle Landschaften (nur in Bedrock): Treibholz am Strand und zugefrorene Teiche in den Schneeebenen. Wo sie liegen, sagt newlands.py."""
import math
from random import Random

from .common import MOD
from .trees import Tree

M, K = "minecraft:", MOD + ":"
#: Holz, das lange im Meer trieb: ohne Rinde. (Die Blasseiche sähe auf hellem Sand aus wie Marmor.)
BARE = "minecraft:stripped_spruce_"


def driftwood(n: int) -> Tree:
    """Ein angeschwemmter Stamm, halb im Sand, ein Ende oft gehoben; manchmal steht noch ein Aststumpf davon ab."""
    rng = Random(f"driftwood {n}")
    along, length, cells = "xz"[n % 2], 3 + n % 3, {}
    at = lambda s, y=0, side=0: (s, y, side) if along == "x" else (side, y, s)  # noqa: E731
    lift = n % 3 == 1
    for s in range(length):
        cells[at(s - length // 2, 1 if lift and s == length - 1 else 0)] = f"{BARE}log[axis={along}]"
    if lift:                                                                   # das gehobene Ende ruht auf dem Knick
        cells[at(length - 2 - length // 2)] = f"{BARE}wood[axis={along}]"
        cells[at(length - 1 - length // 2)] = f"{M}sand"
    else:                                                                      # der Aststumpf, nahe dem Ende (nie in der Mitte: Es soll kein Kreuz werden)
        cells[at(-(length // 2), 0, rng.choice((-1, 1)))] = f"{BARE}log[axis={'z' if along == 'x' else 'x'}]"
    return Tree(f"driftwood_{n}", cells)


def ice_pond(n: int) -> Tree:
    """Ein zugefrorener Teich: Eis mit helleren Schollen, darunter ein Block Wasser, ringsum verschneites Gras."""
    rng = Random(f"ice pond {n}")
    p, q, base, cells = rng.random() * math.tau, rng.random() * math.tau, 3.6 + rng.random() * 1.3, {}
    for x in range(-7, 8):
        for z in range(-7, 8):
            far, angle = math.hypot(x, z), math.atan2(z, x)
            edge = base + 0.9 * math.sin(2 * angle + p) + 0.6 * math.sin(3 * angle + q)
            if far < edge:
                thick = math.sin(x * 0.9 + p * 3) + math.sin(z * 1.1 + q * 3) > 0.9
                cells[x, -1, z] = f"{M}packed_ice" if thick else f"{M}ice"
                cells[x, -2, z] = f"{M}water[level=0]" if far < edge - 0.8 else f"{M}dirt"
                cells[x, -3, z] = f"{M}gravel" if far < edge - 0.8 else f"{M}dirt"
            elif far < edge + 1.4:
                cells[x, -1, z], cells[x, -2, z] = f"{M}grass_block[snowy=true]", f"{M}dirt"
            else:
                continue
            for y in range(3):
                cells[x, y, z] = f"{M}air"
    return Tree(f"ice_pond_{n}", cells)
