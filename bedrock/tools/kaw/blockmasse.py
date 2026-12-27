"""Wie groß ein Blockmodell sein darf.

Drei Regeln prüft das Spiel, wenn es ein Blockmodell lädt – und verstößt auch nur EIN Modell eines Blocks dagegen (in irgendeinem seiner Zustände), zeigt es den ganzen Block
als Erdwürfel: im Gepäck, in der Hand und in der Welt. (So geschehen: Die Statuen und Formschnitte hatten oben ein „leeres“ Modell von einem Zehntel Bildpunkt. Auf dem Server
steht davon nichts im Protokoll, erst auf dem Gerät.)

1. höchstens 30 × 30 × 30 Bildpunkte, gedrehte Kästen mitgerechnet
2. nichts weiter als 30 Bildpunkte vom Ursprung und 14 über den Grundwürfel hinaus
3. auf jeder Achse mindestens ein Bildpunkt im Grundwürfel – flache Modelle (Blütenblätter, Teppiche) und unsichtbare brauchen dafür ein Stück, das man nicht sieht"""
import numpy as np

LIMIT, BEYOND = 30, 14
#: Der Grundwürfel in Bedrocks Zählung: Mitte unten ist der Ursprung
CELL = np.array([[-8, 0, -8], [8, 16, 8]], float)


def _turn(x: float, y: float, z: float) -> np.ndarray:
    a, b, c = np.radians([-x, -y, z])
    rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
    ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
    rz = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
    mirror = np.diag([-1.0, 1, 1])                 # Bedrock zählt x andersherum
    return mirror @ rz @ ry @ rx @ mirror


def _turned(points: np.ndarray, part: dict) -> np.ndarray:
    if not any(part.get("rotation") or ()):
        return points
    at = np.array(part.get("pivot", [0, 0, 0]), float)
    return (points - at) @ _turn(*part["rotation"]).T + at


def corners(cube: dict) -> np.ndarray:
    """Die acht Ecken eines fertigen Kastens."""
    grow = cube.get("inflate", 0)
    lo, size = np.array(cube["origin"], float) - grow, np.array(cube["size"], float) + 2 * grow
    return _turned(np.array([lo + size * [k >> i & 1 for i in range(3)] for k in range(8)]), cube)


def extent(bones: list) -> tuple | None:
    """(kleinste, größte Ecke) aller Kästen: `bones` wie in der Datei. None, wenn es keinen Kasten gibt."""
    known, out = {b["name"]: b for b in bones}, []
    for bone in bones:
        for cube in bone.get("cubes", []):
            points, part = corners(cube), bone
            while part:
                points, part = _turned(points, part), known.get(part.get("parent"))
            out.append(points)
    if not out:
        return None
    points = np.concatenate(out)
    return points.min(0), points.max(0)


def inside(lo: np.ndarray, hi: np.ndarray) -> float:
    """Wie viele Bildpunkte auf der knappsten Achse im Grundwürfel liegen."""
    return float((np.minimum(hi, CELL[1]) - np.maximum(lo, CELL[0])).min())


def faults(bones: list) -> list:
    """Was das Spiel an diesem Modell ablehnt."""
    box = extent(bones)
    if box is None:
        return ["hat keinen Kasten"]
    lo, hi = box
    out = []
    if (hi - lo).max() > LIMIT + .001:
        out.append(f"ist {(hi - lo).max():.2f} Bildpunkte groß (höchstens {LIMIT})")
    if (lo < CELL[0] - BEYOND - .001).any() or (hi > CELL[1] + BEYOND + .001).any():
        out.append(f"ragt zu weit hinaus ({lo.round(2).tolist()} bis {hi.round(2).tolist()})")
    if inside(lo, hi) < 1 - .001:
        out.append(f"hat nur {max(0.0, inside(lo, hi)):.2f} Bildpunkte im Grundwürfel (mindestens 1 auf jeder Achse)")
    return out


def hidden(material: str = "") -> dict:
    """Ein Kasten von zwei Bildpunkten mitten im Grundwürfel, ganz unten: Mit einem leeren Bild sieht man ihn nicht, und das Modell gilt."""
    face = {"uv": [0, 0], "uv_size": [1, 1], **({"material_instance": material} if material else {})}
    return {"origin": [-1, 0, -1], "size": [2, 2, 2], "uv": {side: dict(face) for side in ("north", "east", "south", "west", "up", "down")}}
