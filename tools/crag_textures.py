#!/usr/bin/env python3
"""
Texturen zu den wilden Drachen (seit 2.0), im Stil von Minecraft:

  * coin_pile: ein Haufen Goldmünzen, dicht an dicht und übereinander, dazwischen eine aus Silber; nahtlos kachelbar
  * coin_pile_loose: die Teile, die obenauf liegen (Münzen von oben, ihr Rand, ein Edelstein, ein Kelch) – ihre Lage steht in datagen/HoardModels
  * wild_lair_core: der verborgene Kern unter dem Nest

Aufruf: python3 tools/crag_textures.py [AUSGABEORDNER]; auch von tools/generate_textures.py (build(put)).
"""
from __future__ import annotations

import random
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

RGB = tuple[int, int, int]
GOLD: list[RGB] = [(92, 52, 12), (142, 86, 18), (193, 128, 26), (232, 172, 42), (252, 212, 82), (255, 242, 168)]
SILVER: list[RGB] = [(66, 68, 78), (104, 108, 120), (146, 150, 162), (186, 190, 200), (218, 222, 230), (246, 248, 252)]
RUBY: list[RGB] = [(74, 10, 22), (128, 16, 32), (186, 28, 44), (226, 58, 66), (250, 128, 122), (255, 214, 206)]

# eine liegende Münze (Nummern: 0 dunkel … 5 hell), schräg von oben gesehen
COIN = [
    ".344.",
    "35543",
    "34432",
    "23321",
    ".110.",
]
SMALL = [
    ".45.",
    "3542",
    "2431",
    ".10.",
]
# auf der Kante stehend
EDGE = [
    ".454.",
    "24432",
    ".110.",
]


def stamp(px, art: list[str], x: int, y: int, ramp: list[RGB]) -> None:
    for j, row in enumerate(art):
        for i, c in enumerate(row):
            if c != ".":
                px[(x + i) % 16, (y + j) % 16] = ramp[int(c)] + (255,)


def coin_pile() -> Image.Image:
    im = Image.new("RGBA", (16, 16), GOLD[1] + (255,))
    px = im.load()
    rng = random.Random(7)
    for y in range(16):
        for x in range(16):
            px[x, y] = GOLD[0 if rng.random() < 0.55 else 1] + (255,)
    spots = [(gx * 4 + rng.randint(-1, 1), gy * 3 + (gx % 2) * 2 + rng.randint(0, 1)) for gy in range(6) for gx in range(4)]
    rng.shuffle(spots)
    for i, (x, y) in enumerate(spots):
        art = COIN if i % 5 < 3 else SMALL if i % 5 == 3 else EDGE
        stamp(px, art, x, y, SILVER if i == 17 else GOLD)
    return im


def loose() -> Image.Image:
    """Links oben je 4 x 4: Goldmünze, Silbermünze, Rand gold, Rand silber; darunter Stein und Kelch."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    face = ["3443", "4543", "4332", "3221"]
    for k, ramp in enumerate((GOLD, SILVER)):
        for j, row in enumerate(face):
            for i, c in enumerate(row):
                px[k * 4 + i, j] = ramp[int(c)] + (255,)
        for i in range(4):
            px[8 + k * 4 + i, 0] = ramp[(3, 4, 3, 2)[i]] + (255,)
            px[8 + k * 4 + i, 1] = ramp[1] + (255,)
    # der Stein (4 x 4) und der Kelch: Außenseite (5 x 4), Fuß (4 x 4), innen dunkel (4 x 4)
    gem = ["2443", "4532", "3321", "2110"]
    for j, row in enumerate(gem):
        for i, c in enumerate(row):
            px[i, 4 + j] = RUBY[int(c)] + (255,)
    cup = ["35543", "24432", "24332", "13221"]
    for j, row in enumerate(cup):
        for i, c in enumerate(row):
            px[4 + i, 4 + j] = GOLD[int(c)] + (255,)
    foot = ["2332", "3443", "2332", "1221"]
    for j, row in enumerate(foot):
        for i, c in enumerate(row):
            px[i, 8 + j] = GOLD[int(c)] + (255,)
            px[4 + i, 8 + j] = GOLD[0 if 0 < i < 3 and 0 < j < 3 else 2] + (255,)
    return im


def core() -> Image.Image:
    im = Image.new("RGBA", (16, 16), (52, 44, 40, 255))
    px = im.load()
    rng = random.Random(3)
    for y in range(16):
        for x in range(16):
            v = rng.choice((-8, -4, 0, 4))
            px[x, y] = (52 + v, 44 + v, 40 + v, 255)
    # drei Krallenspuren, in denen es golden glimmt
    for k in range(3):
        for t in range(11):
            x = 3 + k * 4 + t // 4
            y = 2 + t
            px[x, y] = GOLD[4 if 2 < t < 8 else 2] + (255,)
            px[x + 1, y] = GOLD[1] + (255,)
    return im


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/coin_pile.png", coin_pile())
    put("block/coin_pile_loose.png", loose())
    put("block/wild_lair_core.png", core())


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures"

    def save(name: str, im: Image.Image) -> None:
        (out / name).parent.mkdir(parents=True, exist_ok=True)
        im.save(out / name)

    build(save)
