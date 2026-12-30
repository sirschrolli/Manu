"""
bauen.py – macht aus der Tafel Bilder und Modelle.

    bauen.py bogen AUS.png [NAME…]     Bilder fürs Inventar, groß nebeneinander (ohne Namen: alle, die noch keinen fertigen Stand haben)
    bauen.py modelle AUS.png [NAME…]   die 3D-Modelle
    bauen.py setzen [NAME…]            schreibt Bilder, Texturen und Modelle ins Projekt
"""
from __future__ import annotations

import json
import os
import sys
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

os.environ.setdefault("OMP_NUM_THREADS", "1")
sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
from PIL import Image, ImageDraw, ImageFont  # noqa: E402

import tafel  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets"


def ein_bild(name: str):
    import bild
    e = tafel.laden()[name]
    t = time.time()
    try:
        return name, bild.zeichne(e.bau(), neigung=e.neigung, drehung=e.drehung, kontrast=e.kontrast), time.time() - t
    except Exception as x:  # noqa: BLE001
        import traceback
        return name, traceback.format_exc()[-700:], time.time() - t


def ein_modell(name: str):
    import voxel
    e = tafel.laden()[name]
    t = time.time()
    try:
        return name, voxel.modell(e.bau()), time.time() - t
    except Exception as x:  # noqa: BLE001
        import traceback
        return name, traceback.format_exc()[-700:], time.time() - t


def alle(f, namen):
    with ProcessPoolExecutor(2) as p:
        for name, was, dauer in p.map(f, namen):
            if isinstance(was, str):
                print("FEHLER", name, was, flush=True)
                continue
            yield name, was, dauer


def bogen(aus: str, namen, spalten: int = 8, f: int = 5) -> None:
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 12)
    z = 32 * f
    b = list(alle(ein_bild, namen))
    m = Image.new("RGB", (spalten * (z + 6) + 6, ((len(b) + spalten - 1) // spalten) * (z + 20) + 6), (139, 139, 139))
    d = ImageDraw.Draw(m)
    for i, (n, x, _) in enumerate(b):
        g = x.resize((z, z), Image.NEAREST)
        px, py = 6 + (i % spalten) * (z + 6), 4 + (i // spalten) * (z + 20)
        m.paste(g, (px, py), g)
        d.text((px + 2, py + z + 2), n, font=font, fill=(20, 20, 20))
    m.save(aus)
    print(m.size, len(b), "langsam:", [(n, round(t, 1)) for n, _, t in sorted(b, key=lambda e: -e[2])[:4]])


def modelle(aus: str, namen, spalten: int = 8, B: int = 220, H: int = 190) -> None:
    import schau
    b = []
    for n, m, t in alle(ein_modell, namen):
        hoch = max(e["to"][1] for e in m.elemente)
        breit = max(max(abs(e["from"][0] - 8), abs(e["to"][0] - 8), abs(e["from"][2] - 8), abs(e["to"][2] - 8)) for e in m.elemente)
        b.append((n, len(m.elemente), m.textur.size, schau.zeige(m.elemente, m.textur, groesse=(B, H), mass=B / 24.0 * min(1.25, 7.4 / max(breit, hoch * 0.75)) * 1.35, mitte=(8, hoch * 0.42, 8))))
    m = Image.new("RGB", (spalten * (B + 4) + 4, ((len(b) + spalten - 1) // spalten) * (H + 4) + 4), (40, 34, 30))
    d = ImageDraw.Draw(m)
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 13)
    for i, (n, q, s, x) in enumerate(b):
        px, py = 4 + (i % spalten) * (B + 4), 4 + (i // spalten) * (H + 4)
        m.paste(x, (px, py))
        d.text((px + 6, py + 4), f"{n} {q}", font=font, fill=(230, 220, 200))
    m.save(aus)
    print(m.size, "Flächen im Mittel", round(np.mean([q for _, q, _, _ in b])), "höchstens", max((q, n) for n, q, _, _ in b))


if __name__ == "__main__":
    t = tafel.laden()
    was, *rest = sys.argv[1:]
    if was in ("bogen", "modelle"):
        aus, *namen = rest
        namen = [n for x in namen for n in ([x] if x in t else [k for k in t if t[k].bau.__module__ == x])] or list(t)
        (bogen if was == "bogen" else modelle)(aus, namen)
