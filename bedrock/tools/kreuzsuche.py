#!/usr/bin/env python3
"""Sucht in den Bildern eines Pakets nach Kreuzen: Religiöse Zeichen zeigt die Mod nirgends.

    kreuzsuche.py PAKET [--tafel BILD.png] [--alle]

Ein Verdacht: vier gerade, gleichfarbige Arme um eine Mitte, die seitlichen gleich lang, der untere so lang wie der obere oder länger, und alles dazwischen deutlich anders gefärbt; ein oder
zwei Punkte breit. Das ist oft ein Funkeln, eine Naht oder ein Gitter – ansehen muss man es selbst (--tafel). Ohne --alle zählen nur Kreuze, die für sich stehen (nicht Muster aus vielen)."""
import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

#: so ähnlich ist dieselbe Farbe, so verschieden eine andere (Summe der drei Kanäle)
SAME, OTHER = 60, 100
LONG = 9


def shifted(a: np.ndarray, dy: int, dx: int, fill) -> np.ndarray:
    """Was dy Zeilen tiefer und dx Spalten weiter rechts steht; außerhalb: `fill`."""
    out = np.full_like(a, fill)
    h, w = a.shape[:2]
    if abs(dy) < h and abs(dx) < w:
        out[max(0, -dy):h - max(0, dy), max(0, -dx):w - max(0, dx)] = a[max(0, dy):h - max(0, -dy), max(0, dx):w - max(0, -dx)]
    return out


def crosses(a: np.ndarray) -> list:
    """[(Zeile, Spalte der Mitte, Länge der Arme, oben, unten)] für Balken von einem Punkt Breite."""
    rgb, on = a[..., :3].astype(np.int32), a[..., 3] > 60
    far = lambda dy, dx: np.where(shifted(on, dy, dx, False), np.abs(shifted(rgb, dy, dx, 9999) - rgb).sum(2), 9999)  # noqa: E731
    memo = {}

    def distance(dy, dx):
        if (dy, dx) not in memo:
            memo[dy, dx] = far(dy, dx)
        return memo[dy, dx]

    corners = on.copy()
    for dy, dx in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
        corners &= distance(dy, dx) > OTHER
    if not corners.any():
        return []
    runs = {}
    for name, (dy, dx) in {"up": (-1, 0), "down": (1, 0), "left": (0, -1), "right": (0, 1)}.items():
        length, going = np.zeros(on.shape, int), corners.copy()
        for k in range(1, LONG + 1):
            # der Arm geht weiter, solange die Farbe stimmt und links und rechts von ihm eine andere steht
            going = going & (distance(dy * k, dx * k) < SAME) & (distance(dy * k + dx, dx * k + dy) > OTHER) & (distance(dy * k - dx, dx * k - dy) > OTHER)
            length += going
        runs[name] = length
    good = corners & (runs["left"] == runs["right"]) & (runs["left"] >= 1) & (runs["up"] >= 1) & (runs["down"] >= runs["up"]) & (runs["left"] < LONG) & (runs["down"] < LONG)
    good &= (runs["down"] + runs["up"] >= 3) & (runs["left"] <= runs["down"] + 1) & (runs["down"] <= 3 * runs["left"] + 1)
    return [(int(y), int(x), int(runs["left"][y, x]), int(runs["up"][y, x]), int(runs["down"][y, x])) for y, x in np.argwhere(good)]


def halves(a: np.ndarray):
    """Dasselbe Bild in Feldern zu 2 x 2 gleichen Punkten, für Balken von zwei Punkten Breite: (Bild, Zeile, Spalte des Anfangs)."""
    for oy in (0, 1):
        for ox in (0, 1):
            b = a[oy:oy + (a.shape[0] - oy) // 2 * 2, ox:ox + (a.shape[1] - ox) // 2 * 2].astype(np.int32)
            if min(b.shape[:2]) < 6:
                continue
            four = np.stack([b[0::2, 0::2], b[0::2, 1::2], b[1::2, 0::2], b[1::2, 1::2]])
            mean = four.mean(0)
            even = np.abs(four - mean).sum(3).max(0) < SAME
            mean[~even, 3] = 0
            yield mean, oy, ox


def search(file: Path) -> list:
    with Image.open(file) as image:
        a = np.array(image.convert("RGBA"))
    found = [(y, x, 1, *rest) for y, x, *rest in crosses(a)]
    for small, oy, ox in halves(a):
        found += [(oy + 2 * y, ox + 2 * x, 2, *rest) for y, x, *rest in crosses(small)]
    return found


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("--tafel")
    p.add_argument("--alle", action="store_true")
    a = p.parse_args()
    home = a.paket / "rp/textures" if (a.paket / "rp/textures").is_dir() else a.paket
    files, hits = sorted(home.rglob("*.png")), []
    for file in files:
        found = search(file)
        if found and (a.alle or len(found) <= 4):
            hits.append((file, found))
    print(f"{len(files)} Bilder, {len(hits)} mit Verdacht")
    for file, found in hits:
        print(f"  {file.relative_to(home)}: " + ", ".join(f"({x}, {y}) Breite {t}, Arme {side}/{up}/{down}" for y, x, t, side, up, down in found[:4]))
    if a.tafel and hits:
        side, wide = 128, 14
        sheet = Image.new("RGB", (wide * (side + 6), -(-len(hits) // wide) * (side + 20)), (70, 80, 90))
        pen = ImageDraw.Draw(sheet)
        for i, (file, found) in enumerate(hits):
            y, x, t, *_ = found[0]
            with Image.open(file) as image:
                part = image.convert("RGBA").crop((x - 10 * t, y - 10 * t, x + 11 * t, y + 11 * t)).resize((side, side), Image.NEAREST)
            at = (i % wide * (side + 6), i // wide * (side + 20))
            sheet.paste(part, (at[0], at[1] + 14), part)
            pen.text(at, f"{i + 1} {file.stem}"[:22], fill=(255, 255, 220))
        sheet.save(a.tafel)
    sys.exit(0)


if __name__ == "__main__":
    main()
