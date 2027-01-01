"""
Die Bilder der Beute Schrollis im Inventar (seit Vorschau 29), von Hand gesetzt, 16 × 16: Flügelreif, Muskelpanzer, Kriegsrock, Flügelstiefel, Himmelsspeer,
Lichtklinge und Weltkugel.

    python3 tools/schoepfer_bilder.py            schreibt sie nach textures/item
    python3 tools/schoepfer_bilder.py BILD.png   zeigt sie nur, groß nebeneinander
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

ZIEL = Path(__file__).resolve().parent.parent / "src/main/resources/assets/kingdomsatwar/textures/item"

FARBEN = {
    ".": None,
    # Gold, von der Kante bis zum Glanz
    "k": "#4a2c08", "b": "#7e4e10", "h": "#b87a1e", "g": "#e0a838", "G": "#ffd870", "y": "#fff2b0",
    # Marmor
    "o": "#4a465c", "d": "#8c889c", "s": "#bcb8c6", "w": "#e4e2ea", "W": "#ffffff",
    # Nachtblau
    "m": "#0c1438", "n": "#1a2a68", "N": "#3450a8", "l": "#6c8ce0",
    # Sonnenstein und Sternenlicht
    "t": "#1c6ea8", "c": "#48bcf4", "C": "#c4f2ff",
    # Land und Meer
    "u": "#0e3a80", "U": "#2068b8", "v": "#4aa4dc", "f": "#2f6a2a", "F": "#5c9c3c", "e": "#9cc860",
}

BILDER = {
    "creator_diadem": """
................
.o............o.
owo....hh....owo
oWwo...yG...owWo
owWwo.hyGh.owWwo
.owWwohyGhowWwo.
.oswWwoGGowWwso.
..oswWgyygWwso..
..ooswGWWGwsoo..
.kbhgGyWWyGghbk.
.kGyGgGyyGgGyGk.
.khgcGghhgGcghk.
..kbhggGGgghbk..
....kkbbbbkk....
................
................
""",
    "creator_cuirass": """
................
..oWo......oWo..
.ohGgo....ogGho.
kGyGhgbkkbghGyGk
ogcGgWgGGgWgGcgo
oWwwhWwyywWhwwWo
owssowGWWGwosswo
ohggowwGGwwogghk
.kk.oswwwwso.kk.
....owGddGwo....
....oswwwwso....
....owGddGwo....
....oswwwwso....
....khGggGhk....
....kgyCcygk....
.....kkkkkk.....
""",
    "creator_kilt": """
................
..kkkkkkkkkkkk..
..kGyGhyyhGyGk..
..khghgWWghghk..
..oWwWwGGwWwWo..
..owswsnnswswo..
.oWwWwGnNGwWwWo.
.owswsGnnGswswo.
.mnGnNGNnGNnGnm.
.mNnNnGnWGnNnNm.
.mnNnNGnnGNnNnm.
.mNnGnGnNGnGnNm.
.kGkgkGnnGkgkGk.
..k.k.hyyh.k.k..
......GhhG......
......k..k......
""",
    "creator_greaves": """
................
......kkkkkkk...
oo....kyGGghk...
oWoo..oWwwwso...
owWwo.oWwwwso...
.owWwooWcCwso...
.oswWwoWtcwso...
..owWWwoWwwso...
..oswwWoWwwso...
...ooswoWwwwgk..
.....oooWwwwyGk.
......oWwwwwwgGk
......khgggggghk
......kkkkkkkkk.
................
................
""",
    "heaven_spear": """
............kkCC
.........hkkhCCC
.........hGhcCCt
......kk.hGcCct.
.......hGGGcct..
.......hhgyghhk.
........hyGGGGh.
.......khghgh.k.
......knk.hgk...
.....knNk..k....
....kgyk........
...khgk.........
..knNk..........
.knnk...........
tCkk............
Ct..............
""",
    "light_blade": """
.............yyy
............yWWy
...........yWWy.
..........yWWy..
.........yWWy...
........yWWy....
..k....yWWy.....
..kGk.yWWy......
...kGhWWy.......
...kghgy........
....kChG........
...mNkghGk......
..mNnkk.kGGk....
.knnk.....kk....
tCkk............
Ctt.............
""",
    "world_orb": """
................
.....uuuuuu.....
...uuvWWWvUuu...
..uUvWWwveFfUu..
..uvWWveeeFfUu..
.uUvvvUeeFFfUUu.
.uUvUUUveFfUUUuG
.uveFUUUvFUUUUGg
.GGeFfUUUUUGGGh.
ghGGGGGGGGGGhhu.
.hhFFfUUvFFfUu..
..uUfUUUUFfUUu..
..uUUUUWWvUUu...
...uuUwWWwuu....
.....uuuuuu.....
................
""",
}


def bild(name: str) -> Image.Image:
    zeilen = BILDER[name].strip("\n").split("\n")
    assert len(zeilen) == 16 and all(len(z) == 16 for z in zeilen), (name, [len(z) for z in zeilen])
    im = Image.new("RGBA", (16, 16))
    for y, zeile in enumerate(zeilen):
        for x, z in enumerate(zeile):
            f = FARBEN[z]
            if f:
                im.putpixel((x, y), (int(f[1:3], 16), int(f[3:5], 16), int(f[5:7], 16), 255))
    return im


if __name__ == "__main__":
    if len(sys.argv) > 1:
        brett = Image.new("RGB", (len(BILDER) * 200, 250), (139, 139, 139))
        for i, n in enumerate(BILDER):
            b = bild(n)
            gross = b.resize((192, 192), 0)
            brett.paste(gross, (i * 200 + 4, 4), gross)
            klein = b.resize((32, 32), 0)
            brett.paste(klein, (i * 200 + 84, 208), klein)
        brett.save(sys.argv[1])
    else:
        for n in BILDER:
            bild(n).save(ZIEL / f"{n}.png")
            print(n)
