"""Was man in der Hand hält, darf in eigener Sicht nicht im Weg sein.

Java hält manches so groß, dass ein Speer von unten bis über den oberen Rand reicht und ein Turmschild die halbe Sicht samt Fadenkreuz verdeckt. Hier wird
jeder Gegenstand so weit verkleinert (um die Stelle, an der man ihn greift), bis er die Grenzen unten einhält. Was frei im Bild schwebt (Rucksack) und jeder
Schild rückt stattdessen zum Rand. Gerechnet wird für ein Bild von 16:9 mit Sichtfeld 70 Grad; bei weiterem Sichtfeld wird alles kleiner. Was klein genug
ist, bleibt genau wie in Java."""
import math

import numpy as np
from PIL import Image, ImageDraw

from .attach import TO_JAVA, first_view
from .itemrender import move, scaled, turn

WIDE, HIGH = 192, 108
ZOOM = HIGH / 2 / math.tan(math.radians(35))
#: Höchstens so viel vom Bild (Anteil), so nah am Fadenkreuz (Bildhöhen), so hoch hinauf (0 = oberer Rand)
AREA, NEAR, TOP = .09, .36, .17
#: Was in der Zweithand steckt (Totems), hält man den ganzen Tag: Es darf nur gut halb so viel verdecken (Bild von der PS5, 27.12.2026)
AREA_OFF = .05
#: Schilde: in Ruhe schaut nur der obere Rand herein, von der Mitte weg (Anteil der Breite); gehoben bleibt das Fadenkreuz frei
SHIELD_REST, SHIELD_ASIDE, SHIELD_UP = .33, .07, .09
SIDES = ((0, 1, 3, 2), (4, 5, 7, 6), (0, 1, 5, 4), (2, 3, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5))


def boxes(model: dict) -> np.ndarray:
    """Die Ecken aller Quader eines Java-Modells im Gegenstandswürfel: (Anzahl, 8, 3)."""
    out = []
    for e in model["elements"]:
        lo, hi = np.array(e["from"], float), np.array(e["to"], float)
        at = np.array([[(lo, hi)[i >> 2][0], (lo, hi)[i >> 1 & 1][1], (lo, hi)[i & 1][2]] for i in range(8)])
        if r := e.get("rotation"):
            angles = {r["axis"]: r["angle"]} if "axis" in r else {k: r.get(k, 0) for k in "xyz"}
            m = turn("z", angles.get("z", 0)) @ turn("y", angles.get("y", 0)) @ turn("x", angles.get("x", 0))
            at = (at - r["origin"]) @ m[:3, :3].T + r["origin"]
        out.append(at)
    return np.array(out)


def seen(corners: np.ndarray, view: np.ndarray) -> tuple:
    """(Anteil des Bildes, Abstand zum Fadenkreuz, oberster, unterster, linker, rechter Punkt) – `view`: Java-Würfel -> Blöcke vor dem Auge."""
    p = corners @ view[:3, :3].T + view[:3, 3]
    picture = Image.new("L", (WIDE, HIGH))
    pen = ImageDraw.Draw(picture)
    for box in p:
        if (box[:, 2] > -.05).any():
            continue
        flat = [(WIDE / 2 + x / -z * ZOOM, HIGH / 2 - y / -z * ZOOM) for x, y, z in box]
        for side in SIDES:
            pen.polygon([flat[i] for i in side], fill=255)
    rows, columns = np.nonzero(np.asarray(picture))
    if not len(rows):
        return 0.0, 9.0, 1.0, 1.0, .5, .5
    return (len(rows) / (WIDE * HIGH), float(np.hypot(columns - WIDE / 2, rows - HIGH / 2).min() / HIGH), float(rows.min() / HIGH), float((rows.max() + 1) / HIGH),
            float(columns.min() / WIDE), float((columns.max() + 1) / WIDE))


def grip(corners: np.ndarray, view: np.ndarray) -> np.ndarray:
    """Wo der Gegenstand am unteren Bildrand verschwindet (oder sein tiefster Punkt): Dort hält ihn die Hand. Im Gegenstandswürfel von Java."""
    steps = np.linspace(0, 1, 9)
    inside = np.array([(box[0] + box[7]) / 2 + (a - .5) * (box[edge] - box[0]) for box in corners for edge in (4, 2, 1) for a in steps])
    p = inside @ view[:3, :3].T + view[:3, 3]
    front = p[:, 2] < -.05
    inside, p = inside[front], p[front]
    height = np.abs(HIGH / 2 - p[:, 1] / -p[:, 2] * ZOOM - HIGH * 1.02)
    return inside[np.argsort(height)[:max(3, len(height) // 40)]].mean(0)


def fit(model: dict, display: dict, side="right") -> np.ndarray:
    """Wie weit ein Gegenstand um seinen Griff schrumpft (Datei -> Datei, vor der Haltung anzuwenden)."""
    corners, view, most = boxes(model), first_view(display, side) @ np.linalg.inv(TO_JAVA), AREA if side == "right" else AREA_OFF
    hold = grip(corners, view)
    if seen(corners, view)[3] < .98:          # schwebt frei im Bild: dafür gibt es `lower`
        return np.eye(4)
    for size in np.arange(1.0, .38, -.04):
        smaller = move(*hold) @ scaled(size) @ move(*-hold)
        area, near, top, *_ = seen(corners, view @ smaller)
        if area <= most and near >= NEAR and top >= TOP:
            break
    return np.linalg.inv(TO_JAVA) @ smaller @ TO_JAVA


def lower(model: dict, view: np.ndarray, near: float, aside=0.0, side="right") -> np.ndarray:
    """Wie weit etwas zum Rand rückt: erst zur Seite, bis zwischen ihm und der Mitte `aside` frei bleibt (Anteil der Breite), dann hinab, bis es dem
    Fadenkreuz nicht näher kommt als `near` (Blöcke vor dem Auge; nach der Haltung anzuwenden)."""
    corners, down, away, s = boxes(model), 0.0, 0.0, 1 if side == "right" else -1
    look = lambda: seen(corners, move(s * away, -down, 0) @ view @ np.linalg.inv(TO_JAVA))  # noqa: E731
    while aside and away < 1 and (look()[4] < .5 + aside if s > 0 else look()[5] > .5 - aside):
        away += .02
    while look()[1] < near and down < 1:
        down += .02
    return move(s * away, -down, 0)


def shield_rest(model: dict, view: np.ndarray, side="right") -> np.ndarray:
    """Ein Schild in Ruhe: so weit zur Seite, dass von ihm noch etwas zu sehen ist, wenn er tief genug sinkt (Hörner am oberen Rand ragen sonst allein herein)."""
    for aside in np.arange(SHIELD_ASIDE, .3, .03):
        away = lower(model, view, SHIELD_REST, aside, side)
        if seen(boxes(model), away @ view @ np.linalg.inv(TO_JAVA))[0] > .05:
            break
    return away


def floats(model: dict, display: dict) -> bool:
    """Schwebt es ganz im Bild, statt aus dem unteren Rand zu ragen?"""
    return seen(boxes(model), first_view(display) @ np.linalg.inv(TO_JAVA))[3] < .98
