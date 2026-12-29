"""
Bauteile, die mehrere Herrscher benutzen (seit 2.0): erhabene Zeichnungen (Wappen, Gravuren, Schnallen – echte 3D-Pixel statt
Malerei), Reife mit Zinnen, der Leib unter der Rüstung.
"""
from __future__ import annotations

from ..geometry import Model


def rectangles(art) -> list[tuple[str, int, int, int, int]]:
    """Zerlegt eine Zeichnung in möglichst große Rechtecke gleicher Zeichen: (Zeichen, Spalte, Zeile, Breite, Höhe)."""
    rows = [list(r) for r in art]
    w = max(len(r) for r in rows)
    for r in rows:
        r.extend("." * (w - len(r)))
    done = [[c == "." or c == " " for c in r] for r in rows]
    out = []
    for y in range(len(rows)):
        for x in range(w):
            if done[y][x]:
                continue
            c = rows[y][x]
            best = (0, 0, 0)
            maxw = 0
            while x + maxw < w and not done[y][x + maxw] and rows[y][x + maxw] == c:
                maxw += 1
            width = maxw
            h = 0
            while y + h < len(rows):
                k = 0
                while k < width and not done[y + h][x + k] and rows[y + h][x + k] == c:
                    k += 1
                if k == 0:
                    break
                width = k
                h += 1
                if width * h > best[0]:
                    best = (width * h, width, h)
            _, rw, rh = best
            for j in range(rh):
                for i in range(rw):
                    done[y + j][x + i] = True
            out.append((c, x, y, rw, rh))
    return out


def relief(m: Model, bone: str, art, kinds: dict, center, px: float = 0.5, depth: float = 0.4, plane: str = "front", sink: float = 0.15):
    """
    Setzt eine Zeichnung als erhabene Quader auf eine Fläche. ``kinds``: Zeichen → Material oder (Material, Höhe);
    ``center`` = Mitte der Zeichnung auf der Fläche (Knochen-lokal); ``plane``: front (−z), back (+z), west (−x), east (+x), top (−y).
    Die Spalten laufen so, wie man die Fläche von außen sieht (von links nach rechts).
    """
    w = max(len(r) for r in art) * px
    h = len(art) * px
    cx, cy, cz = center
    for c, i, j, rw, rh in rectangles(art):
        k = kinds.get(c)
        if k is None:
            continue
        mat, d = k if isinstance(k, tuple) else (k, depth)
        a0, b0 = -w / 2 + i * px, -h / 2 + j * px
        sw, sh = rw * px, rh * px
        t = d + sink
        if plane == "front":
            m.cube(bone, (cx + a0, cy + b0, cz - d), (sw, sh, t), mat)
        elif plane == "back":
            m.cube(bone, (cx - a0 - sw, cy + b0, cz - sink), (sw, sh, t), mat)
        elif plane == "west":
            m.cube(bone, (cx - d, cy + b0, cz - a0 - sw), (t, sh, sw), mat)
        elif plane == "east":
            m.cube(bone, (cx - sink, cy + b0, cz + a0), (t, sh, sw), mat)
        elif plane == "top":
            m.cube(bone, (cx + a0, cy - d, cz + b0), (sw, t, sh), mat)
        else:
            raise ValueError(plane)


def box(m: Model, bone: str, x0, x1, y0, y1, z0, z1, mat, inflate: float = 0.0, faces=None):
    """Ein Quader von … bis (gerade Maße bleiben scharf auf der Textur)."""
    return m.cube(bone, (x0, y0, z0), (x1 - x0, y1 - y0, z1 - z0), mat, inflate=inflate, faces=faces)


def mirror(fn):
    """Ruft ``fn(seite, vorzeichen)`` für rechts (−x) und links (+x)."""
    for side, sx in (("r", -1), ("l", 1)):
        fn(side, sx)


def sbox(m: Model, bone: str, sx: int, x0, x1, y0, y1, z0, z1, mat, inflate: float = 0.0):
    """Wie :func:`box`, für ``sx = −1`` an der Mitte gespiegelt (x von innen nach außen gezählt)."""
    a, b = (x0, x1) if sx > 0 else (-x1, -x0)
    return box(m, bone, a, b, y0, y1, z0, z1, mat, inflate)


#: Turm (Eisenmark)
TOWER = (
    "XX.XXX.XX",
    "XX.XXX.XX",
    "XXXXXXXXX",
    "oXXXXXXXo",
    ".XXXXXXX.",
    ".XXXoXXX.",
    ".XXXoXXX.",
    ".XXXXXXX.",
    ".XXoooXX.",
    ".XoooooX.",
    ".XoooooX.",
    "XXoooooXX",
)
#: Rabe (Rabenstein), nach links gewandt, sitzend
RAVEN = (
    "....XXX......",
    "...XXXXX.....",
    "BBBXoXXX.....",
    "..BXXXXXX....",
    "....XXXXXX...",
    "...XXXXxXXX..",
    "...XXXXxxXXX.",
    "...XXXXXxxXXX",
    "....XXXXXxXXX",
    ".....XXXXXXXX",
    "......XXX.XXX",
    "......X.X..XX",
    ".....XX.XX...",
)
#: Sonne (Dornfels) mit Gesicht
SUN = (
    "......X......",
    ".X....X....X.",
    "..X..XXX..X..",
    "...XXXXXXX...",
    "...XXXXXXX...",
    "..XXoXXXoXX..",
    "XXXXXXoXXXXXX",
    "..XXXXXXXXX..",
    "...XXoooXX...",
    "...XXXXXXX...",
    "..X..XXX..X..",
    ".X....X....X.",
    "......X......",
)
#: Schwan (Silberau), nach links schwimmend
SWAN = (
    "..XXX...........",
    ".XXoXX..........",
    "BB.XXX..........",
    "....XXX......X..",
    "....XXX...XXXX.X",
    "...XXX...XXXXXXX",
    "...XX...XXXXXXX.",
    "..XXX..XXXXXXXX.",
    "..XXXXXxXXXXXXXX",
    "..XXXXXXxxXXXXX.",
    "...XXXXXXXxxxX..",
    "....XXXXXXXXX...",
)
