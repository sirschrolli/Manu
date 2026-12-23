"""Abzeichen, die so klein sind, dass man sie für etwas anderes hält: Die Muschel am Hut der Pilger sieht aus vier Schritten Entfernung wie ein Kreuz aus.
Hier wird sie ein Fächer – oben breit, unten schmal, mit Rippen."""
import numpy as np
from PIL import Image

STEP = 50

#: Zeile, erste und letzte Spalte im Bild der Reisenden (Vorderseite der Hutkrone)
SHELL = ((24, 74, 77), (25, 74, 77), (26, 75, 76))


def run(ctx):
    count = 0
    for n in range(3):                                           # die drei Pilger stehen vorn (tools/kaw/faces.py: TRAVELER)
        file = ctx.rp / f"textures/kaw/entity/traveler/{n}.png"
        if not file.is_file():
            continue
        a = np.asarray(Image.open(file).convert("RGBA")).copy()
        light, felt = a[25, 75].copy(), a[24, 72].copy()
        a[24:27, 74:78] = felt
        for row, first, last in SHELL:
            for column in range(first, last + 1):
                a[row, column] = light
                if column % 2:
                    a[row, column, :3] = (light[:3] * 0.82).astype(np.uint8)
        ctx._make_room(file)
        Image.fromarray(a, "RGBA").save(file)
        count += 1
    ctx.report(f"{count} Pilgerhüte")
