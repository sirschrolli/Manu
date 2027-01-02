"""
Der Ring der Elster (seit 2.0): 16 × 16 Punkte im Stil der anderen Ringe – ein silberner Reif, darauf ein Elsternkopf, der einen blauen Stein im Schnabel hält.
``python3 tools/diebe_ring.py`` schreibt ``textures/item/magpie_ring.png``.
"""
from pathlib import Path

from PIL import Image

FARBEN = {".": None, "k": "#0e1018", "s": "#23283a", "m": "#3a4464", "b": "#4f6fb8", "w": "#f2f4f8", "g": "#c3cbd8", "a": "#8f9bb2", "d": "#5c6780", "o": "#2c3346", "e": "#f0c040",
          "i": "#2f6fe0", "h": "#9fd0ff", "t": "#1c3f9a"}
BILD = """
.....kkkkk......
....kssmmsk.....
...kssmbmssk....
..kksweesssk....
.kaakswssswwk...
khiikkssswwwk...
tiiiksssswwgk...
.ttkkkssswgk....
..okkaggggako...
.oaggdoooodgao..
oagdo......oaao.
oado........oao.
oado........odo.
.oadoo....oodo..
..oaaddoodaado..
....oooooooo....
"""


def main() -> None:
    zeilen = BILD.strip("\n").split("\n")
    assert len(zeilen) == 16 and all(len(z) == 16 for z in zeilen), [len(z) for z in zeilen]
    bild = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, zeile in enumerate(zeilen):
        for x, z in enumerate(zeile):
            if FARBEN[z]:
                bild.putpixel((x, y), tuple(int(FARBEN[z][i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    bild.save(Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures/item/magpie_ring.png")


if __name__ == "__main__":
    main()
