"""
Die Bilder der Gegenstände rund um Drachen (32 × 32): Drachensattel und Satteltaschen. Geformt wie das Sattelzeug am Drachen (drachenzeug.py), gezeichnet wie die Speisen
(tools/kueche/bild.py).

    python3 drachen_bilder.py [schau AUS.png]
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import ei, kapsel, kasten, rauschen, schnitt, strang, vereint, weich, wo  # noqa: E402
from szene import Szene  # noqa: E402
from bild import zeichne  # noqa: E402
import drachenzeug as z  # noqa: E402

ZIEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar/textures/item"


def sattel() -> Szene:
    """Von der Seite: vorn der Knauf, zwei gepolsterte Sitze mit Lehnen, darunter die Decke mit Borte, ein Steigbügel am Riemen."""
    s = Szene()
    decke = schnitt(weich(0.5, kasten((0, -1.2, 0), (6.6, 2.4, 2.6), 0.8)), lambda p: p[..., 1] - 0.9)
    s(decke, z.TUCH.mit(flecken=(wo(lambda p, n: (p[..., 1] < -2.7) | (np.abs(np.abs(p[..., 0]) - 6.1) < 0.5), z.BORTE),)))
    for x, lg in ((-2.9, 2.5), (2.6, 2.4)):
        s(weich(0.4, ei((x, 1.0, 0), (lg, 1.15, 2.2))), z.LEDER_HELL.mit(muster=lambda p, n: (rauschen(p, 1.0, 5) - 0.5) * 1.0))
    for x, h, dx in ((-5.9, 3.4, -0.7), (-0.1, 3.0, -0.4), (5.6, 2.2, 0.5)):
        s(strang([(x, 0.4, 0), (x + dx * 0.5, 0.4 + h * 0.6, 0), (x + dx, 0.4 + h, 0)], 0.95, 0.75), z.LEDER)
    s(kapsel((6.1, 2.6, 0), (6.3, 3.5, 0), 0.55, 0.55), z.MESSING)
    s(ei((6.4, 4.0, 0), (1.05, 0.7, 1.05)), z.MESSING)
    s(kapsel((3.2, -0.4, 2.7), (3.4, -5.0, 2.9), 0.55, 0.5), z.LEDER_DUNKEL)
    s(kapsel((-3.0, 0.2, 2.7), (-3.0, -3.4, 2.8), 0.55, 0.55), z.LEDER_DUNKEL)
    s(strang([(3.4, -5.0, 2.9), (4.7, -6.2, 2.9), (4.8, -7.6, 2.9), (2.0, -7.6, 2.9), (2.1, -6.2, 2.9), (3.4, -5.0, 2.9)], 0.42, 0.42), z.STAHL)
    return s


def taschen() -> Szene:
    """Eine der beiden Taschen: bauchig, mit Klappe, zwei Schnallen und der gerollten Decke obenauf."""
    s = Szene()
    s(weich(0.5, kasten((0, -1.6, 0), (4.6, 3.8, 1.9), 1.2), ei((0, -2.6, 0.7), (4.4, 3.2, 2.2))), z.LEDER_HELL.mit(muster=lambda p, n: (rauschen(p, 1.1, 9) - 0.5) * 1.3))
    s(kasten((0, 1.3, 0.35), (5.1, 1.9, 2.3), 0.8), z.LEDER.mit(flecken=(wo(lambda p, n: np.abs(p[..., 1] + 0.15) < 0.24, z.NAHT),)))
    for x in (-2.5, 2.5):
        s(kasten((x, -0.6, 2.75), (0.62, 2.3, 0.35), 0.15), z.LEDER_DUNKEL)
        s(kasten((x, -1.6, 3.15), (0.95, 0.75, 0.35), 0.15), z.MESSING)
    rolle = schnitt(kapsel((-9, 4.4, 0.2), (9, 4.4, 0.2), 1.65, 1.65), lambda p: np.abs(p[..., 0]) - 5.6)
    s(rolle, z.FELL.mit(flecken=(wo(lambda p, n: np.abs(np.abs(p[..., 0]) - 4.4) < 0.45, z.TUCH),)))
    for x in (-2.5, 2.5):
        s(schnitt(kapsel((-9, 4.4, 0.2), (9, 4.4, 0.2), 1.95, 1.95), lambda p, x=x: np.abs(p[..., 0] - x) - 0.5), z.LEDER_DUNKEL)
    return s


DINGE = {"dragon_saddle": (sattel, 12.0, 14.0), "dragon_saddlebags": (taschen, 16.0, 22.0)}


def main() -> None:
    aus = []
    for name, (f, neigung, drehung) in DINGE.items():
        b = zeichne(f(), 32, neigung, drehung)
        aus.append(b)
        if len(sys.argv) < 2:
            b.save(ZIEL / f"{name}.png", optimize=True)
            print(name)
    if len(sys.argv) > 2:
        from PIL import Image
        t = Image.new("RGBA", (len(aus) * 330, 330), (60, 62, 70, 255))
        for i, b in enumerate(aus):
            g = b.resize((320, 320), Image.NEAREST)
            t.paste(g, (i * 330 + 5, 5), g)
        t.save(sys.argv[2])


if __name__ == "__main__":
    main()
