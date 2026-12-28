#!/usr/bin/env python3
"""Sucht in Bildern nach Runen, die die Nazis benutzt haben: Tyr (Pfeil), Algiz (Lebensrune) und kopfüber (Todesrune), Odal. Die Mod zeigt sie nirgends.

    runensuche.py PAKET|ORDNER [--tafel BILD.png] [--ohne TEIL,TEIL]

Gesucht werden die Formen selbst, gleichfarbig und ein Punkt breit, in jeder Größe ab fünf Punkten, auch auf dem Kopf stehend und liegend. Pfeile, Federn, Blattadern und Nähte sehen
genauso aus: Jeder Verdacht ist anzusehen (--tafel). Doppelte Blitze, Wolfsangel, schwarze Sonne und Sterne mit fünf oder sechs Zacken findet es nicht, die muss man selbst suchen."""
import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kreuzsuche import OTHER, SAME, shifted  # noqa: E402

MOST = 6


def runes(a: np.ndarray) -> list:
    """[(Name, Zeile, Spalte, Größe)] in aufrechter Stellung; Zeile und Spalte meinen den Punkt, an dem Arme und Stab zusammentreffen."""
    rgb, on, memo = a[..., :3].astype(np.int32), a[..., 3] > 60, {}

    def far(dy, dx):
        if (dy, dx) not in memo:
            memo[dy, dx] = np.where(shifted(on, dy, dx, False), np.abs(shifted(rgb, dy, dx, 9999) - rgb).sum(2), 9999)
        return memo[dy, dx]

    same, other = lambda dy, dx: far(dy, dx) < SAME, lambda dy, dx: far(dy, dx) > OTHER  # noqa: E731
    out = []

    def note(name, ok, size):
        out.extend((name, int(y), int(x), size) for y, x in np.argwhere(ok))

    def arms(way, n):
        """Zwei Arme schräg vom Punkt weg (way: 1 nach unten, -1 nach oben), n Punkte lang, dazwischen und außen eine andere Farbe."""
        ok = on.copy()
        for k in range(1, n + 1):
            ok &= same(way * k, k) & same(way * k, -k)
            if k > 1:
                ok &= other(way * k, k - 1) & other(way * k, 1 - k)
            ok &= other(way * k, k + 1) & other(way * k, -k - 1)
        return ok & ~(same(way * (n + 1), n + 1) | same(way * (n + 1), -n - 1))

    def stem(way, n):
        ok = on.copy()
        for k in range(1, n + 1):
            ok &= same(way * k, 0)
        return ok

    for n in range(2, MOST + 1):
        roof = arms(1, n)
        if roof.any():          # Tyr: ein Dach, darunter ein Stab, der weiter reicht
            note("Tyr", roof & stem(1, n + 2) & other(-1, 0) & other(n + 1, 1) & other(n + 1, -1), n)
        cup = arms(-1, n)
        if not cup.any():
            continue
        # Algiz: ein Stab, von dessen Mitte zwei Arme nach oben gehen, bis etwa zu seiner Spitze
        note("Algiz", cup & stem(-1, n) & ~same(-n - 2, 0) & stem(1, 2) & other(1, 1) & other(1, -1) & other(2, 1) & other(2, -1), n)
        # Odal: zwei Beine nach unten, zwei Arme nach oben, die sich oben wieder schließen (spitz oder mit einem Balken), unten offen
        legs = np.zeros(on.shape, bool)
        for m in range(2, MOST + 1):
            legs |= arms(1, m)
        body = cup & legs & other(1, 0) & other(-1, 0)
        if not body.any():
            continue
        for up in range(0, 4):
            sides = body.copy()
            for k in range(1, up + 1):
                sides &= same(-n - k, n) & same(-n - k, -n)
            point = sides.copy()
            for k in range(1, n + 1):
                point &= same(-n - up - k, n - k) & same(-n - up - k, k - n)
            bar = sides.copy()
            for x in range(-n + 1, n):
                bar &= same(-n - up - 1, x)
            note("Odal", point | bar, n)
    return out


def search(file: Path) -> list:
    with Image.open(file) as image:
        a = np.array(image.convert("RGBA"))
    if max(a.shape[:2]) > 1100:
        return []
    found = []
    for turned in range(4):          # wie es dasteht, liegend, kopfüber, liegend
        b = np.rot90(a, turned)
        for name, y, x, size in runes(b):
            h, w = b.shape[:2]
            for _ in range(turned):          # zurückgedreht
                y, x, h, w = x, h - 1 - y, w, h
            found.append((name, y, x, size, turned))
    return found


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("--tafel")
    p.add_argument("--ohne", default="")
    a = p.parse_args()
    home = a.paket / "rp/textures" if (a.paket / "rp/textures").is_dir() else a.paket
    left = [part for part in a.ohne.split(",") if part]
    files = [f for f in sorted(home.rglob("*.png")) if not any(part in str(f.relative_to(home)) for part in left)]
    hits = [(file, found) for file in files if (found := search(file))]
    print(f"{len(files)} Bilder, {len(hits)} mit Verdacht")
    for file, found in hits:
        print(f"  {file.relative_to(home)}: " + ", ".join(f"{name} ({x}, {y}) Größe {size}{'' if not turned else f', gedreht {turned * 90}'}" for name, y, x, size, turned in found[:4]))
    if a.tafel and hits:
        side, wide = 128, 14
        sheet = Image.new("RGB", (wide * (side + 6), -(-len(hits) // wide) * (side + 20)), (70, 80, 90))
        pen = ImageDraw.Draw(sheet)
        for i, (file, found) in enumerate(hits):
            name, y, x, size, _ = max(found, key=lambda hit: (hit[0] == "Odal", hit[0] == "Algiz", hit[3]))
            r = 10 + size
            with Image.open(file) as image:
                part = image.convert("RGBA").crop((x - r, y - r, x + r + 1, y + r + 1)).resize((side, side), Image.NEAREST)
            at = (i % wide * (side + 6), i // wide * (side + 20))
            sheet.paste(part, (at[0], at[1] + 14), part)
            pen.text(at, f"{name[0]} {file.stem}"[:22], fill=(255, 255, 220))
        sheet.save(a.tafel)


if __name__ == "__main__":
    main()
