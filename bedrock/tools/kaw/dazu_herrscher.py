"""Die Bossleiste der Herrscher (Java zeigt über ihnen die gewöhnliche rote des Spiels, die kein Script zeichnen kann): eine Burgmauer mit Zinnen, darunter
hängen Wappentücher mit goldener Raute, rechts eine Krone; im Medaillon sein Kopf mit Krone, aus der eigenen Bemalung. Gemalt mit den Werkzeugen der Java-Mod
(tools/bossbar_textures.py), Aufbau des Bilds wie bei allen Leisten; bossbars.py macht daraus den Bogen."""
from __future__ import annotations

from PIL import Image

from .common import MOD, ROOT
from .dazu import tools

tools(ROOT)
import bossbar_textures as bb  # noqa: E402
from pixelart import CLEAR  # noqa: E402

NAME = "realm_lord"
PALETTE = dict(m0="#1a1418", m1="#5c5258", m2="#cdc3ba", acc="#d23a28", glow="#ffd8b8", deep="#2c0806", f0="#3c0a08", f1="#9c1c16", f2="#dc4630", f3="#ffc49a", gold="#dca83c", gold_dark="#7e5614",
               gold_light="#ffe8a0", stone="#57525a", stone_light="#8a838c", stone_dark="#2e2a32", cloth="#b4241c", cloth_dark="#6e100e", cloth_light="#e85a40")
CROWN = ["#...#...#", "##.###.##", "#########", "####R####", "#########", "=========", "#########"]
DARK = (10, 8, 12, 255)


def wall(image: Image.Image, palette: dict) -> None:
    """Zinnen mit goldenem Deckel über der Leiste, vier Wappentücher darunter, rechts die Krone."""
    g, top, bottom = {key: bb.c(palette, key) for key in palette}, bb.BAR_Y - 3, bb.BAR_Y + bb.BAR_H + 2
    layer = Image.new("RGBA", (bb.FRAME_W, bb.FRAME_H), CLEAR)
    pixels = layer.load()
    put = lambda x, y, color: bb.put(pixels, layer, x, y, color)  # noqa: E731
    for left in range(bb.BAR_X + 4, bb.BAR_X + bb.BAR_W - 6, 12):
        if any(abs(left + 3 - (bb.BAR_X + round(bb.BAR_W * f))) < 9 for f in bb.GEMS):
            continue
        for y in range(top - 5, top):
            for x in range(6):
                rough = x == 5 or bb.hash01(left + x, y, 77) < 0.2
                put(left + x, y, g["gold" if x else "gold_light"] if y == top - 5 else g["stone_light"] if not x else g["stone_dark"] if rough else g["stone"])
    for left in (16, 60, 104, 148):
        left += bb.BAR_X
        for x in range(left - 2, left + 13):
            put(x, bottom + 1, g["gold" if x % 3 else "gold_light"])
        for y in range(10):
            half = min(5, 10 - y)
            for x in range(-half, half + 1):
                cloth = "gold_dark" if abs(x) == half else "cloth_light" if x < -2 else "cloth" if x < 3 else "cloth_dark"
                if abs(x) + abs(y - 4) <= 2:
                    cloth = "gold_light" if x + y < 4 else "gold"
                put(left + 5 + x, bottom + 2 + y, g[cloth])
    for y, row in enumerate(CROWN):
        for x, mark in enumerate(row):
            if mark != ".":
                put(bb.BAR_X + bb.BAR_W + 1 + x, bb.BAR_Y + y, g["acc" if mark == "R" else "gold_dark" if mark == "=" else "gold_light" if y < 2 or not x else "gold"])
    bb._outline(layer, bb.OUTLINE)
    image.alpha_composite(layer)


def head(skin: Image.Image) -> Image.Image:
    """Sein Kopf, ein wenig von der Seite, mit einer Krone aus Gold und roten Steinen."""
    out = Image.new("RGBA", (64, 64), CLEAR)
    pixels, left, top, size = out.load(), 11, 24, 4
    wide, deep, lean = 8 * size, int(8 * size * 0.42), 0.35
    lit = lambda color, k: (*(min(255, int(v * k)) for v in color[:3]), 255)  # noqa: E731
    for y in range(wide):
        for x in range(wide):
            face, beard = skin.getpixel((8 + x // size, 8 + y // size)), skin.getpixel((40 + x // size, 8 + y // size))
            pixels[left + x, top + y] = lit(beard if beard[3] > 150 else face, 1.12)
        for x in range(deep):
            pixels[left + wide + x, top + y - int(x * lean)] = lit(skin.getpixel((16 + min(7, int(x / size / 0.42)), 8 + y // size)), 0.72)
    gold, light, dark = (220, 168, 60, 255), (255, 232, 160, 255), (126, 86, 20, 255)
    spike = lambda t: max(0, 7 - 2 * abs(t % 8 - 4))  # noqa: E731
    for x in range(wide + 2):
        for y in range(-6 - spike(x), 2):
            pixels[left - 1 + x, top + y] = dark if y == 1 else light if y == -6 or not x or y < -6 and x % 8 < 4 else gold
    for x in range(deep + 1):
        for y in range(-6 - spike(int(x / 0.42)), 2):
            pixels[left + wide + 1 + x, top + y - int(x * lean)] = dark if y == 1 else lit(gold, 0.72)
    for x in (4, 12, 20, 28):
        for a, b in ((0, 0), (1, 0), (0, 1), (1, 1)):
            pixels[left + x - 1 + a, top - 4 + b] = (210, 40, 36, 255) if a + b else (255, 150, 130, 255)
    solid = {(x, y) for x in range(64) for y in range(64) if pixels[x, y][3]}
    for x, y in {(x + a, y + b) for x, y in solid for a in (-1, 0, 1) for b in (-1, 0, 1)} - solid:
        if 0 <= x < 64 and 0 <= y < 64:
            pixels[x, y] = DARK
    return out


def picture(skin: Image.Image) -> Image.Image:
    bb.ELEMENTS[NAME], bb.DECOS[NAME], bb.POST[NAME], bb.MINI_FILL[NAME] = PALETTE, wall, bb.post_robber_knight, "fire"
    bb.BANNER_COLORS[NAME] = dict(trim=PALETTE["gold"], trim_dark=PALETTE["gold_dark"], fabric="#3a0c0a")
    return bb.bossbar(NAME, (0.3,), head(skin))


def fill(d) -> None:
    skin = Image.open(ROOT / f"src/main/resources/assets/{MOD}/textures/entity/realm/eisenmark/lord_1.png").convert("RGBA")
    d.image(f"gui/boss_bar/{NAME}", picture(skin))
