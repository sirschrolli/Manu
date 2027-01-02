"""Die Blütenranken der Hängenden Gärten (seit 2.0, Vorschau 36): vier Farben, je zwei Mittelstücke und zwei Enden, 16 × 16, gerechnet statt gemalt.

    python3 tools/ranken.py [--schau AUS.png]
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ZIEL = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures/block/garden"
LAUB = [(38, 62, 26), (54, 86, 34), (76, 114, 44), (104, 146, 58), (140, 178, 82)]
#: je Farbe fünf Töne, dunkel nach hell
FARBEN = {"purple": [(78, 42, 122), (112, 66, 168), (146, 98, 206), (182, 140, 232), (222, 196, 250)],
          "pink": [(150, 38, 92), (196, 62, 124), (230, 98, 156), (246, 148, 190), (255, 208, 226)],
          "white": [(150, 156, 148), (192, 196, 184), (222, 224, 212), (242, 242, 232), (255, 255, 250)],
          "yellow": [(164, 96, 18), (206, 136, 24), (238, 178, 40), (252, 212, 84), (255, 240, 160)]}


def traube(a, tiefe, r, x, y, hoch, breit, toene):
    """Eine hängende Blütentraube: oben breit, unten spitz, das Licht kommt von links oben."""
    for dy in range(hoch):
        t = dy / max(1, hoch - 1)
        halb = breit * (0.62 + 0.5 * np.sin(np.pi * min(1.0, t * 1.5 + 0.18))) * (1 - t ** 2.2) + 0.25
        for dx in range(-4, 5):
            if abs(dx) > halb:
                continue
            xx, yy = (x + dx) % 16, y + dy
            if not 0 <= yy < a.shape[0]:
                continue
            licht = 2.3 - dx * 0.75 - (t - 0.35) * 1.6 + r.normal(0, 0.55)
            if (dx + dy) % 2 and abs(dx) >= halb - 0.8 and r.random() < 0.5:
                continue                                                                          # ausgefranst
            a[yy, xx] = (*toene[int(np.clip(round(licht), 0, 4))], 255)
            tiefe[yy, xx] = 2


def blatt(a, tiefe, r, x, y, hell):
    for dx, dy, h in ((0, 0, 1), (1, 0, 0), (0, 1, 0), (-1, 0, 1), (0, -1, 1), (1, 1, -1)):
        if r.random() < 0.82:
            xx, yy = (x + dx) % 16, y + dy
            if 0 <= yy < a.shape[0] and tiefe[yy, xx] < 2:
                a[yy, xx] = (*LAUB[int(np.clip(hell + h, 0, 4))], 255)
                tiefe[yy, xx] = 1


def bild(name: str, saat: int, ende: bool) -> Image.Image:
    """Mittelstücke lassen sich senkrecht aneinanderhängen: Die Stängel laufen an festen Stellen oben hinein und unten hinaus."""
    r = np.random.default_rng(saat)
    a, tiefe = np.zeros((16, 16, 4), np.uint8), np.zeros((16, 16), int)
    toene = FARBEN[name]
    straenge = [1, 4, 7, 10, 13]
    laenge = {x: (int(r.integers(5, 15)) if ende else 16) for x in straenge}
    for x in straenge:
        weg = 0
        for y in range(laenge[x]):
            if 2 < y < 13 and r.random() < 0.3:
                weg = int(np.clip(weg + r.integers(-1, 2), -1, 1))
            if y >= 13 and not ende:
                weg = int(np.sign(weg)) * max(0, abs(weg) - (y - 12))
            xx = (x + weg) % 16
            a[y, xx] = (*LAUB[0 if r.random() < 0.6 else 1], 255)
            tiefe[y, xx] = 1
            if r.random() < 0.62:
                blatt(a, tiefe, r, xx + int(r.choice([-1, 1])), y, 1 + int(r.integers(0, 3)))
    # die Trauben
    wie_viele = 5 if not ende else 4
    plaetze = list(r.permutation(straenge))[:wie_viele]
    for k, x in enumerate(plaetze):
        hoch = int(r.integers(6, 10))
        oben = int(r.integers(0, 16 - hoch + 1)) if not ende else max(0, min(laenge[x] - 2, 15 - hoch + int(r.integers(-1, 2))))
        if ende and laenge[x] < 7:
            hoch = 5
            oben = max(0, laenge[x] - 3)
        traube(a, tiefe, r, int(x) + int(r.integers(0, 2)), oben, hoch, 1.7 + r.random() * 0.8, toene)
    # ein Saum: dunkle Töne unter jeder Traube, damit sie sich vom Laub abhebt
    saum = a.copy()
    for y in range(15):
        for x in range(16):
            if tiefe[y, x] == 2 and tiefe[y + 1, x] == 1:
                saum[y + 1, x] = (*LAUB[0], 255)
    return Image.fromarray(saum, "RGBA")


def modelle() -> None:
    """Zwei Vorlagen (gerade und gespiegelt: zwei Flächen hintereinander, damit es Tiefe hat), dazu je Farbe acht Modelle, die nur sagen, welches Bild vorn hängt."""
    import json
    ort = ZIEL.parents[2] / "models/block/garden"
    ort.mkdir(parents=True, exist_ok=True)
    for name, links, rechts in (("blossom_vine", 0, 16), ("blossom_vine_mirrored", 16, 0)):
        def flaeche(z, t):
            return {"from": [0, 0, z], "to": [16, 16, z], "faces": {"north": {"uv": [links, 0, rechts, 16], "texture": t}, "south": {"uv": [rechts, 0, links, 16], "texture": t}}}
        m = {"ambientocclusion": False, "textures": {"particle": "#front"}, "elements": [flaeche(15.3, "#back"), flaeche(13.5, "#front")]}
        (ort / f"{name}.json").write_text(json.dumps(m, indent=1) + "\n", encoding="utf8")
    for n in FARBEN:
        for teil, (a, b) in (("", ("1", "2")), ("end_", ("end1", "end2"))):
            for buchstabe, (vorn, hinten, vorlage) in zip("abcd", ((a, b, "blossom_vine"), (b, a, "blossom_vine"), (a, b, "blossom_vine_mirrored"), (b, a, "blossom_vine_mirrored"))):
                m = {"parent": f"kingdomsatwar:block/garden/{vorlage}", "textures": {"front": f"kingdomsatwar:block/garden/blossom_vine_{n}_{vorn}", "back": f"kingdomsatwar:block/garden/blossom_vine_{n}_{hinten}"}}
                (ort / f"{n}_blossom_vine_{teil}{buchstabe}.json").write_text(json.dumps(m) + "\n", encoding="utf8")


def main() -> None:
    bilder = []
    if "--schau" not in sys.argv:
        modelle()
    for i, n in enumerate(FARBEN):
        for teil, ende, saat in (("1", False, 11), ("2", False, 23), ("end1", True, 37), ("end2", True, 41)):
            im = bild(n, saat + i * 101, ende)
            bilder.append(im)
            if "--schau" not in sys.argv:
                ZIEL.mkdir(parents=True, exist_ok=True)
                im.save(ZIEL / f"blossom_vine_{n}_{teil}.png")
    if "--schau" in sys.argv:                                                                     # je Farbe eine Ranke von drei Stück, vor heller Wand
        b = Image.new("RGBA", (4 * 2 * 18 + 2, 16 * 3 + 4), (201, 197, 178, 255))
        for i in range(4):
            for s, (m1, m2, e) in enumerate(((0, 1, 2), (1, 0, 3))):
                for k, teil in enumerate((m1, m2, e)):
                    b.alpha_composite(bilder[i * 4 + teil], (2 + (i * 2 + s) * 18, 2 + k * 16))
        b.resize((b.width * 9, b.height * 9), Image.NEAREST).convert("RGB").save(sys.argv[sys.argv.index("--schau") + 1])
    print(len(bilder), "Bilder")


if __name__ == "__main__":
    main()
