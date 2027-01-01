"""Meeresschnee (seit 2.0): feine Flocken, die in der Tiefe des Urmeers unaufhörlich herabrieseln – Flöckchen, Fäden und Klümpchen, jede ein wenig anders.

    python3 tools/tiefsee_flocken.py          # schreibt assets/kingdomsatwar/textures/particle/marine_snow_*.png und die Liste dazu
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ZIEL = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar"
WEISS = ((236, 244, 250), (206, 222, 234), (170, 192, 210))


def flocke(rng: random.Random, art: int) -> Image.Image:
    """Ein Bild von acht mal acht Punkten: innen dicht, am Rand durchscheinend."""
    im = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    dicht = {}
    if art == 2:                                            # ein Faden mit Knoten
        x, y, w = 1.5, 1.5 + rng.random() * 2, rng.uniform(0.3, 0.8)
        for _ in range(7):
            dicht[(round(x), round(y))] = 0.85
            x += math.cos(w)
            y += math.sin(w)
            w += rng.uniform(-0.7, 0.7)
    else:
        keime = [(3.5 + rng.uniform(-1, 1), 3.5 + rng.uniform(-1, 1), rng.uniform(1.0, 1.7) if art else rng.uniform(0.7, 1.1)) for _ in range(1 + art)]
        for j in range(8):
            for i in range(8):
                d = max(r - math.hypot(i - a, j - b) for a, b, r in keime)
                if d > -0.55:
                    dicht[(i, j)] = min(1.0, 0.45 + d * 0.5 + rng.uniform(-0.1, 0.1))
    for (i, j), k in dicht.items():
        if 0 <= i < 8 and 0 <= j < 8:
            r, g, b = WEISS[0] if k > 0.8 else WEISS[1] if k > 0.5 else WEISS[2]
            im.putpixel((i, j), (r, g, b, round(255 * max(0.18, k))))
    return im


def main() -> None:
    rng = random.Random(4711)
    bilder = [flocke(rng, art) for art in (0, 0, 1, 1, 2, 2)]
    for i, im in enumerate(bilder):
        im.save(ZIEL / f"textures/particle/marine_snow_{i}.png")
    (ZIEL / "particles/marine_snow.json").write_text(json.dumps({"textures": [f"kingdomsatwar:marine_snow_{i}" for i in range(len(bilder))]}, indent=2) + "\n")


if __name__ == "__main__":
    main()
