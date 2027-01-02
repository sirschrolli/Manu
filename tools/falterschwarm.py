"""
Die Tafel für den Schwarm in den Hängenden Gärten (seit Vorschau 36): von jeder der sechs Falterarten der Mod eine Flügelhälfte (vorn und hinten zusammen, oben die Oberseite, darunter die
Unterseite), dazu ein Leib und ein Glühwürmchen. Gezeichnet wird daraus in client/renderer/gardens/ButterfliesRenderer.

    python3 tools/falterschwarm.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

T = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures/entity"
ARTEN = ("peacock", "brimstone", "swallowtail", "blue", "admiral", "monarch")


def main() -> None:
    aus = Image.new("RGBA", (256, 128), (0, 0, 0, 0))
    for k, art in enumerate(ARTEN):
        i = Image.open(T / f"butterfly/{art}.png").convert("RGBA")
        for reihe, (vorn, hinten) in enumerate((((96, 0), (144, 40)), ((128, 0), (168, 40)))):     # Ober- und Unterseite: wo sie in der Textur des Falters liegen
            x, y = 1 + k * 34, 1 + reihe * 42
            hinter = i.crop((hinten[0], hinten[1], hinten[0] + 24, hinten[1] + 24))
            vorder = i.crop((vorn[0], vorn[1], vorn[0] + 32, vorn[1] + 24))
            if reihe:
                # die Unterseiten sind in der Natur oft fast schwarz: Im Schwarm sieht man die Farbe der Oberseite durchscheinen
                oben_h = i.crop((144, 40, 168, 64))
                oben_v = i.crop((96, 0, 128, 24))
                hinter = Image.blend(hinter, oben_h, 0.62)
                vorder = Image.blend(vorder, oben_v, 0.62)
            aus.paste(hinter, (x, y), hinter)
            aus.paste(vorder, (x, y + 15), vorder)
    # der Leib: ein dunkler Strich mit zwei Fühlern
    for y in range(20):
        for x in range(4):
            if y < 15 and 0 < x < 3 or y >= 15 and x in (0, 3):
                aus.putpixel((210 + x, 42 + y), (46, 36, 34, 255))
    # das Glühwürmchen: ein weicher Fleck
    yy, xx = np.mgrid[0:32, 0:32]
    r = np.hypot(xx - 15.5, yy - 15.5) / 15.5
    kern = np.clip(1.0 - r, 0, 1)
    rund = r < 0.192                                                                                 # (6×6 ohne die vier Ecken: wirklich rund)
    a = np.clip(kern ** 2.4 * 200 + rund * 255, 0, 255)
    farbe = np.stack([210 + 45 * rund, 255 * np.ones_like(r), 120 + 110 * rund, a], -1)
    aus.paste(Image.fromarray(farbe.clip(0, 255).astype(np.uint8), "RGBA"), (208, 0))
    ziel = T / "gardens/butterflies.png"
    ziel.parent.mkdir(parents=True, exist_ok=True)
    aus.save(ziel, optimize=True)
    print("Falter", aus.size, ziel.stat().st_size)


if __name__ == "__main__":
    main()
