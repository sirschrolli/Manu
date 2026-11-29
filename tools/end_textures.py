#!/usr/bin/env python3
"""
Die Texturen der End-Biome (2.0):

  * Enderholz   – violettschwarze Rinde mit tealfarben leuchtenden Adern (wie die Farbe der Enderperlen), helle,
                  fliederfarbene Stirnseiten, rauchviolette Bretter mit tealfarbenen Maserstrichen, Laub in Perlenteal mit
                  hellen Knospen; Türen und Falltüren mit rundem Fenster und Purpurrand (Holzsatz wie bei den Meereshölzern,
                  siehe tools/sea_wood_textures.py);
  * Endermoos   – ein tealfarbenes Moos auf Endstein (oben das Moos, an den Seiten ein überhängender Saum über dem
                  Endstein von Minecraft, der zur Laufzeit darunterliegt);
  * Chorusmoos  – dasselbe in Flieder und Purpur, im Chorusdickicht;
  * Enderfarn   – tealfarbene, gebogene Wedel;
  * Enderglocke – ein dunkler Stiel mit zwei leuchtend blassblauen Glockenblüten.

Wird von tools/generate_textures.py aufgerufen (build(put)); allein: python3 tools/end_textures.py [--preview DATEI]
schreibt nur diese Texturen.
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))

import item_style as st  # noqa: E402
import pixelart as pa  # noqa: E402
import sea_wood_textures as swt  # noqa: E402
import vanilla_style as vs  # noqa: E402
from pixelart import hexc  # noqa: E402

N = 16
CLEAR = (0, 0, 0, 0)

ENDER = swt.Wood("enderwood", 93100,
                 bark=vs.tones("#2e2440", 6, spread=0.36, cool=285, warm=300, hue=10, sat=0.05),
                 wood=vs.tones("#9a86b4", 6, spread=0.22, cool=270, warm=300, hue=8, sat=0.04),
                 stripped=vs.tones("#806c9c", 5, spread=0.22, cool=270, warm=300, hue=8, sat=0.04),
                 planks=vs.tones("#6c5a84", 7, spread=0.27, cool=275, warm=300, hue=10, sat=0.05),
                 leaf=[hexc("#0a3c44"), hexc("#0f6068"), hexc("#18898c"), hexc("#34bdb4"), hexc("#b2fbf2")],
                 accent=[hexc("#27c9a6"), hexc("#7cf7dc"), hexc("#e2fff7")],
                 metal=[hexc("#3e2452"), hexc("#9064b0"), hexc("#e0c4f2")],
                 specks=[hexc("#36dcbc"), hexc("#9af6e2")])

MOSS = st.ramp("#2b8a75", dark=0.24, light=0.9, cool=200, chroma_dark=1.1)
CHORUS = st.ramp("#8a5aa8", dark=0.24, light=0.9, cool=290, chroma_dark=1.1)
STEM = st.ramp("#3a2a4a", dark=0.14, light=0.62, cool=290)
BELL = st.ramp("#8fd6f0", dark=0.4, light=1.0, cool=230)


def moss_top(ramp: st.Ramp, seed: int, sparkle: st.Color) -> Image.Image:
    """Moos von oben: weiche Polster (dunklere Furchen dazwischen), einzelne helle Spitzen."""
    img = Image.new("RGBA", (N, N), CLEAR)
    for y in range(N):
        for x in range(N):
            n = st.smooth_noise(seed, x, y, 3.0) + 0.45 * st.smooth_noise(seed + 5, x, y, 1.6)
            lvl = 4 if n > 0.15 else 3 if n > -0.45 else 2
            if n > 0.75:
                lvl = 5
            img.putpixel((x, y), ramp[lvl])
    rnd = st.seeded(seed + 9)
    for _ in range(7):
        x, y = rnd.randrange(N), rnd.randrange(N)
        img.putpixel((x, y), ramp[6] if rnd.random() < 0.7 else sparkle)
    return img


def moss_side(ramp: st.Ramp, seed: int) -> Image.Image:
    """Der Saum an der Seite: oben voll, darunter hängen ungleich lange Fransen (durchsichtig, darunter der Endstein)."""
    img = Image.new("RGBA", (N, N), CLEAR)
    rnd = st.seeded(seed)
    depth = [2 + rnd.randrange(3) for _ in range(N)]
    for x in range(N):
        if rnd.random() < 0.22:
            depth[x] += 2 + rnd.randrange(3)  # eine lange Franse
    for x in range(N):
        for y in range(depth[x]):
            lvl = 4 if y == 0 else 3 if y < depth[x] - 1 else 2
            if y == 0 and rnd.random() < 0.3:
                lvl = 5
            img.putpixel((x, y), ramp[lvl])
    return img


FERN = [
    "................",
    "..........H.....",
    ".........Hh.....",
    "..h.....Hh..h...",
    "..Hh....h..Hh...",
    "...hH..Hh.Hh....",
    "....h..h..h.....",
    "..h.hH.h.Hh.h...",
    "..Hh.h.hHh.hH...",
    "...hHhHhh.Hh....",
    "....hhHhHhh.....",
    ".....hhghh......",
    "......ggh.......",
    ".......g........",
    "......gg........",
    "................",
]

ENDER_BELL = [
    "................",
    "........ss......",
    ".......s..s.....",
    "......s....s....",
    "....bBb.....s...",
    "...bBBBb....s...",
    "...bBWBb...bBb..",
    "...bBBBb..bBBBb.",
    "...cbbbc..bBWBb.",
    "....c.c...bBBBb.",
    "..........cbbbc.",
    ".......l...c.c..",
    "......lsl.......",
    ".......s........",
    ".......s........",
    "................",
]


def fern() -> Image.Image:
    return pa.sprite(FERN, {"h": MOSS[3], "H": MOSS[5], "g": STEM[3]})


def bell() -> Image.Image:
    return pa.sprite(ENDER_BELL, {"s": STEM[3], "l": MOSS[3], "b": BELL[3], "B": BELL[5], "W": BELL[6], "c": BELL[2]})


# --- Sternquarzklüfte und Enderpilzwald (seit 2.0) ---
QUARTZ = st.ramp("#7ec8e8", dark=0.3, light=1.0, cool=215)
MYCEL = st.ramp("#8a3e96", dark=0.22, light=0.86, cool=300, chroma_dark=1.1)
CAP = st.ramp("#5a2482", dark=0.2, light=0.8, cool=285, chroma_dark=1.15)
STALK = st.ramp("#c4b0dc", dark=0.45, light=1.0, cool=275)
GLOW = [hexc("#2a8c8a"), hexc("#5ee6cf"), hexc("#c8fff4")]


def star_quartz() -> Image.Image:
    """Sternquarz: Kristallflächen (Zellen eines verschobenen Gitters, je Fläche eine Helligkeit), dunkle Kanten, Glanzpunkte."""
    img = Image.new("RGBA", (N, N), CLEAR)
    rnd = st.seeded(94101)
    pts = []
    for gy in range(4):
        for gx in range(4):
            pts.append((gx * 4 + 0.5 + rnd.random() * 3.0, gy * 4 + 0.5 + rnd.random() * 3.0, rnd.randrange(3, 6)))
    for y in range(N):
        for x in range(N):
            best = []
            for (px, py, lvl) in pts:
                for ox in (-N, 0, N):
                    for oy in (-N, 0, N):
                        d = ((x + 0.5 - px - ox) ** 2 + (y + 0.5 - py - oy) ** 2) ** 0.5
                        best.append((d, lvl))
            best.sort()
            lvl = best[0][1]
            if best[1][0] - best[0][0] < 0.7:
                lvl = max(1, lvl - 2)          # Kante zwischen zwei Flächen
            img.putpixel((x, y), QUARTZ[lvl])
    for _ in range(6):
        x, y = rnd.randrange(N), rnd.randrange(N)
        img.putpixel((x, y), QUARTZ[6])
    return img


STAR_CLUSTER = [
    "................",
    "........W.......",
    ".......oWo......",
    ".......oBo......",
    "..W....oBo......",
    ".oWo...oBbo..W..",
    ".oBo..obBbo.oWo.",
    ".oBbo.obBbo.oBo.",
    ".obBo.obBbo.oBbo",
    "..obBoobBbo.obBo",
    "..obBoobBbooobBo",
    "...obBbbBbbobBo.",
    "...oobbBbbbbbo..",
    ".....obbbbbbo...",
    "......oooooo....",
    "................",
]


def star_cluster() -> Image.Image:
    return pa.sprite(STAR_CLUSTER, {"o": QUARTZ[1], "b": QUARTZ[3], "B": QUARTZ[5], "W": QUARTZ[6]})


def mushroom_cap() -> Image.Image:
    """Der Hut: tiefes Violett, fleckig, mit leuchtenden türkisen Tupfen (und ein paar rosafarbenen)."""
    img = Image.new("RGBA", (N, N), CLEAR)
    for y in range(N):
        for x in range(N):
            n = st.smooth_noise(94201, x, y, 3.2) + 0.35 * st.smooth_noise(94202, x, y, 1.4)
            lvl = 4 if n > 0.35 else 3 if n > -0.35 else 2
            img.putpixel((x, y), CAP[lvl])
    spots = [(3, 3), (10, 2), (13, 8), (6, 9), (2, 13), (11, 13)]
    for i, (x, y) in enumerate(spots):
        glow = GLOW if i % 3 else [hexc("#8c3c8a"), hexc("#e48ef2"), hexc("#ffe0ff")]
        img.putpixel((x, y), glow[2])
        for dx, dy in ((1, 0), (0, 1), (-1, 0), (0, -1)):
            img.putpixel(((x + dx) % N, (y + dy) % N), glow[1])
        img.putpixel(((x + 1) % N, (y + 1) % N), glow[0])
    return img


def mushroom_stem() -> Image.Image:
    """Der Stiel: blasses Flieder mit senkrechten Fasern."""
    img = Image.new("RGBA", (N, N), CLEAR)
    rnd = st.seeded(94301)
    cols = [rnd.choice((3, 4, 4, 5)) for _ in range(N)]
    for y in range(N):
        for x in range(N):
            lvl = cols[x]
            if st.smooth_noise(94302, x, y, 2.0) > 0.55:
                lvl = max(2, lvl - 1)
            img.putpixel((x, y), STALK[lvl])
    for _ in range(5):
        x, y = rnd.randrange(N), rnd.randrange(N)
        img.putpixel((x, y), STALK[6])
    return img


ENDER_SHROOM = [
    "................",
    "................",
    "....cCCc........",
    "...cCGCCc.......",
    "..cCCCCGCc......",
    "..cdddddc...cCc.",
    "....sS.....cGCCc",
    "....sS.....cdddc",
    "....sS.......sS.",
    "....sS.......sS.",
    "...sSS.......sS.",
    "...sS.......sSS.",
    "....sS......sS..",
    "....sS.......sS.",
    "...sSSs.....sSs.",
    "................",
]


def shroom() -> Image.Image:
    return pa.sprite(ENDER_SHROOM, {"c": CAP[2], "C": CAP[4], "G": GLOW[2], "d": CAP[1], "s": STALK[3], "S": STALK[5]})


def build(put: Callable[[str, Image.Image], None]) -> None:
    w = ENDER
    n = w.name
    put(f"block/{n}_log", swt.log(w))
    put(f"block/{n}_log_top", swt.log_top(w))
    put(f"block/stripped_{n}_log", swt.stripped(w))
    put(f"block/stripped_{n}_log_top", swt.stripped_top(w))
    put(f"block/{n}_planks", swt.planks(w))
    put(f"block/{n}_leaves", swt.leaves(w))
    put(f"block/{n}_sapling", swt.sapling(w))
    top, bottom, item = swt.door(w)
    put(f"block/{n}_door_top", top)
    put(f"block/{n}_door_bottom", bottom)
    put(f"item/{n}_door", item)
    put(f"block/{n}_trapdoor", swt.trapdoor(w))
    put("block/ender_moss_top", moss_top(MOSS, 93201, w.accent[2]))
    put("block/ender_moss_side_overlay", moss_side(MOSS, 93202))
    put("block/chorus_moss_top", moss_top(CHORUS, 93301, hexc("#f6dcff")))
    put("block/chorus_moss_side_overlay", moss_side(CHORUS, 93302))
    put("block/ender_fern", fern())
    put("block/ender_bell", bell())
    put("block/star_quartz", star_quartz())
    put("block/star_quartz_cluster", star_cluster())
    put("block/ender_mycelium_top", moss_top(MYCEL, 94401, GLOW[2]))
    put("block/ender_mycelium_side_overlay", moss_side(MYCEL, 94402))
    put("block/ender_mushroom_cap", mushroom_cap())
    put("block/ender_mushroom_stem", mushroom_stem())
    put("block/ender_shroom", shroom())


def main() -> None:
    root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--dry" not in sys.argv:
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(f"{len(images)} Texturen geschrieben")
    if "--preview" in sys.argv:
        out = Path(sys.argv[sys.argv.index("--preview") + 1])
        keys = list(images)
        cols = 9
        zoom = 8
        rows = (len(keys) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * (N * zoom + 6), rows * (N * zoom + 6)), (60, 70, 90, 255))
        for i, key in enumerate(keys):
            img = images[key].resize((N * zoom, N * zoom), Image.NEAREST)
            sheet.alpha_composite(img, ((i % cols) * (N * zoom + 6) + 3, (i // cols) * (N * zoom + 6) + 3))
        sheet.save(out)
        print("Vorschau:", out)


if __name__ == "__main__":
    main()
