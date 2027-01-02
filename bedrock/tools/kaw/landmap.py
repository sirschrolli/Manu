"""Die Landkarte des Kartentischs aus Bildzeichen (scripts/town/landmap.js): ein Formular kann kein Bild zeigen, das erst im Spiel entsteht, wohl aber Text. Also ist jedes
Zeichen ein Stück Karte: vier Bildpunkte breit und sechzehn hoch, oben eine Landschaft, unten eine – jede mit jeder, 256 Zeichen, genau eine Seite (rp/font/glyph_E9.png).
Farben, Papier und Tinte sind die der Java-Mod (client/trade/MapTableTexture), ebenso die Zeichen für Dörfer, Lager, Tisch und Windrose
(textures/gui/map_table_icons.png): Sie liegen auf zwei weiteren Seiten (glyph_EB.png, glyph_EC.png), jedes auf dem Grund jeder Landschaft, damit kein Loch in der Karte bleibt."""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
from PIL import Image

from .common import MOD

STEP = 54
PAPER, INK = (0xE9, 0xDC, 0xB8), (0x4E, 0x3B, 0x27)
#: So breit ist ein Zeichen (dahinter rückt das Spiel einen Punkt weiter), und so breit ein Bild, das den Platz von dreien nimmt
WIDE, ICON = 4, 14
#: Name, Farbe (in Java COLORS), Muster
LANDS = [("deep", 0x5C8294, "sea"), ("sea", 0x7DA2AE, "sea"), ("magic", 0xA79BC2, "dots"), ("beach", 0xE6D5A2, "sand"), ("plains", 0xBFC27C, "grass"), ("forest", 0x8EA666, "trees"),
         ("dark", 0x6D8A50, "wood"), ("taiga", 0x7E9A74, "wood"), ("jungle", 0x6C9A4A, "wood"), ("swamp", 0x7B8A5F, "trees"), ("savanna", 0xCDBC76, "grass"), ("desert", 0xE6D194, "sand"),
         ("badlands", 0xC98E5F, "bands"), ("snow", 0xF2F0E8, "hills"), ("mountain", 0xA39A88, "hills"), ("gloom", 0x8A8275, "dots")]
WET = {"deep", "sea"}
#: Wo die Zeichen auf Javas Blatt liegen (links, oben, breit, hoch): fünf Bauarten von Dörfern, der Ring um das gewählte, das Fähnchen des Tischs, gekreuzte Klingen, die Windrose
SPOTS = {"village": [(i * 9, 0, 9, 9) for i in range(5)], "ring": (30, 9, 13, 13), "flag": (22, 9, 7, 11), "camp": (44, 9, 9, 9), "rose": (0, 24, 21, 21)}


def mix(a, b, t):
    return tuple(x * (1 - t) + y * t for x, y in zip(a, b))


def field(kind: int, wide: int, high: int, seed: int) -> np.ndarray:
    """Ein Stück Landschaft, wie Java sie malt: das Papier scheint durch, Bäume sind Tüpfel, Berge haben Licht und Schatten."""
    name, color, look = LANDS[kind]
    base = mix(((color >> 16) & 255, (color >> 8) & 255, color & 255), PAPER, 0.26)
    dice = np.random.default_rng(seed * 97 + kind * 31 + 5)
    light = 1 + (dice.random((high, wide)) - 0.5) * 0.036
    spot = dice.random((high, wide))
    rows = np.arange(high)[:, None] + np.zeros((1, wide))
    if look == "trees":
        light = np.where(spot < 0.22, light * 0.84, light)
    elif look == "wood":
        light = np.where(spot < 0.36, light * 0.84, light)
    elif look == "sand":
        light = np.where(spot < 0.1, light * 0.94, light)
    elif look == "grass":
        light = np.where(spot < 0.12, light * 0.92, light)
    elif look == "dots":
        light = np.where(spot < 0.18, light * 0.88, np.where(spot > 0.9, light * 1.07, light))
    elif look == "bands":
        light = np.where((rows + (spot < 0.3)) % 4 == 1, light * 0.86, light)
    elif look == "hills":
        light = np.where(spot < 0.2, light * 0.82, np.where(spot > 0.74, light * 1.09, light))
    elif look == "sea":
        light = np.where((spot < 0.05) & (rows % 3 == 1), light * 1.06, light)
    return np.clip(np.array(base)[None, None, :] * light[..., None], 0, 255)


def pair(top: int, bottom: int) -> np.ndarray:
    """Oben eine Landschaft, unten eine: Die Grenze dazwischen verläuft unruhig, und wo Land ans Meer stößt, zieht die Feder das Ufer nach."""
    dice, out = np.random.default_rng(top * 16 + bottom), field(top, WIDE, 16, top + bottom)
    under = field(bottom, WIDE, 16, top * 3 + bottom + 40)
    if top == bottom:
        return out
    edge = [8, 8 + dice.integers(-1, 2), 8 + dice.integers(-1, 2), 8]              # (an den Seiten immer gleich hoch: So geht die Linie von Zeichen zu Zeichen weiter)
    coast = (LANDS[top][0] in WET) != (LANDS[bottom][0] in WET)
    for x in range(WIDE):
        out[edge[x]:, x] = under[edge[x]:, x]
        if coast:
            land = edge[x] if LANDS[top][0] in WET else edge[x] - 1
            out[land, x] = mix(INK, out[land, x], 0.45)
            water = land - 1 if LANDS[top][0] in WET else land + 1
            out[water, x] = np.clip(out[water, x] * 1.08, 0, 255)
    return out


def sheet(cells: dict) -> Image.Image:
    page = np.zeros((256, 256, 4), np.uint8)
    for i, picture in cells.items():
        high, wide = picture.shape[:2]
        y, x = i // 16 * 16, i % 16 * 16
        page[y:y + high, x:x + wide, :3] = np.round(picture)
        page[y:y + high, x:x + wide, 3] = 255
    return Image.fromarray(page, "RGBA")


def icons(source: Path) -> dict:
    """Die Zeichen der Java-Mod (ihr Blatt), jedes auf einem durchsichtigen Feld: { Name: (Nummer der ersten von sechzehn, Bild) }"""
    art = np.asarray(Image.open(source).convert("RGBA")).astype(float)
    cut = lambda spot: art[spot[1]:spot[1] + spot[3], spot[0]:spot[0] + spot[2]]
    drawn = []

    def on(canvas, picture, left, top):
        high, wide = picture.shape[:2]
        part = canvas[top:top + high, left:left + wide]
        alpha = picture[..., 3:] / 255
        part[:] = part * (1 - alpha) + np.concatenate([picture[..., :3], picture[..., 3:]], 2) * alpha

    for ringed in (False, True):
        for spot in SPOTS["village"]:
            canvas = np.zeros((16, ICON, 4))
            if ringed:
                on(canvas, cut(SPOTS["ring"]), 0, 1)
            on(canvas, cut(spot), 2, 3)
            drawn.append((f"{'chosen' if ringed else 'village'}{SPOTS['village'].index(spot)}", canvas))
    for name, left, top in (("flag", 5, 1), ("camp", 2, 3)):
        canvas = np.zeros((16, ICON, 4))
        on(canvas, cut(SPOTS[name]), left, top)
        drawn.append((name, canvas))
    rose = np.zeros((32, 2 * ICON + 1, 4))
    on(rose, cut(SPOTS["rose"]), 4, 5)
    for i, (y, x) in enumerate(((0, 0), (0, ICON + 1), (16, 0), (16, ICON + 1))):      # die Spalte dazwischen ist der Abstand, den das Spiel lässt
        drawn.append((f"rose{i}", rose[y:y + 16, x:x + ICON]))
    return {name: (i * 16, canvas) for i, (name, canvas) in enumerate(drawn)}


#: Für die Karten, die zu einem Ort führen (finds/maps.js): das rote Kreuz und der Zeiger
PENS = {"k": (43, 27, 18), "R": (200, 40, 30), "w": (250, 248, 242)}
DRAWN = {
    "cross": """
..............
..............
.kk........kk.
.kRk......kRk.
..kRRk..kRRk..
...kRRkkRRk...
....kRRRRk....
.....kRRk.....
....kRRRRk....
...kRRkkRRk...
..kRRk..kRRk..
.kRk......kRk.
.kk........kk.
..............
..............
..............""",
}
#: Wer die Karte hält, ist ein Zeiger, der dorthin zeigt, wohin er schaut – wie auf jeder Karte des Spiels: nach Norden und nach Nordosten gezeichnet, die übrigen sechs gedreht
POINTER = ("""
......k......
.....kwk.....
.....kwk.....
....kwwwk....
....kwwwk....
...kwwwwwk...
...kwwwwwk...
..kwwwwwwwk..
..kwwwkwwwk..
.kwwwk.kwwwk.
.kwwk...kwwk.
.kkk.....kkk.
.............""", """
.............
..........k..
.......kkkwk.
.....kkwwwk..
..kkkwwwwwk..
.kwwwwwwwwk..
..kwwwwwwk...
...kkkwwwk...
.....kwwk....
.....kwwk....
......kwk....
.......k.....
.............""")


def painted(name: str, art: str, wide: int, high: int) -> np.ndarray:
    rows, canvas = art.strip("\n").split("\n"), np.zeros((high, wide, 4))
    if len(rows) != high or any(len(row) != wide for row in rows):
        raise ValueError(f"{name} ist nicht {wide} × {high}: {[len(row) for row in rows]}")
    for y, row in enumerate(rows):
        for x, pen in enumerate(row):
            if pen != ".":
                canvas[y, x] = (*PENS[pen], 255)
    return canvas


def drawn(first: int) -> dict:
    """Das Kreuz und acht Zeiger (here0 nach Norden, dann im Uhrzeigersinn)."""
    out = {name: painted(name, art, ICON, 16) for name, art in DRAWN.items()}
    for way in range(8):
        canvas = np.zeros((16, ICON, 4))
        canvas[1:14, :13] = np.rot90(painted("Zeiger", POINTER[way % 2], 13, 13), -(way // 2))
        out[f"here{way}"] = canvas
    return {name: (first + i * 16, canvas) for i, (name, canvas) in enumerate(out.items())}


#: Eigene Baupläne (scripts/town/planart.js): Ansicht und Grundriss auf Blaupausen-Papier. Ein Zeichen ist sieben Punkte breit und trägt zwei Felder übereinander: 0 und 1 sind Papier
#: (ohne und mit senkrechter Linie; die waagrechte liegt immer am oberen Feld), 2 bis 15 diese Farben. Papier und Linien sind die der Java-Mod (client/architect/PlanTextures).
BLUE, RULE = (0x1D, 0x3A, 0x66), 0.18
INKS = [0xE9E5DB, 0xAAA9A5, 0x7D7D7B, 0x4F4F52, 0x26242B, 0xD6C48F, 0xA8874F, 0x76562F, 0x482F18, 0x9C5B42, 0xAA342B, 0x5F8039, 0xE2B43C, 0x4F809F]


def plot(top: int, bottom: int) -> np.ndarray:
    ruled, out = mix(BLUE, (0xA9, 0xC8, 0xF0), RULE), np.zeros((16, 7, 3))
    for row, kind in ((0, top), (8, bottom)):
        cell = out[row:row + 8]
        if kind > 1:
            cell[:] = [INKS[kind - 2] >> 16, INKS[kind - 2] >> 8 & 255, INKS[kind - 2] & 255]
            continue
        cell[:] = BLUE
        if row == 0:
            cell[:2] = ruled
        if kind == 1:
            cell[:, :2] = ruled
    return out


def tints(ctx) -> dict:
    """Kartenfarbe der eigenen Blöcke, je Anteil eine Ziffer: { "faestone": "7a8" }"""
    return {name.split(":")[1]: block["map_color"][1::2] for name, block in sorted(ctx.blocks.items()) if block.get("map_color")}


def own_blueprint(ctx) -> None:
    """Ein eigener Bauplan ist in Java blau (models/item/blueprint_custom, je nach Angabe am Stück). Bedrock gibt einem Gegenstand nur ein Bild: Also ist er einer für sich, sonst wie der
    gewöhnliche (scripts/town/blueprint.js macht aus einem früher gezeichneten einen blauen, sobald ihn jemand in der Hand hat)."""
    item = json.loads((ctx.bp / "items/blueprint.json").read_text(encoding="utf-8"))
    full, inner = f"{MOD}:blueprint_custom", item["minecraft:item"]
    inner["description"] = {"identifier": full, "menu_category": {"category": "none"}}
    inner["components"]["minecraft:icon"] = {"textures": {"default": ctx.item_texture("blueprint_custom", ctx.copy_texture("item/blueprint_custom", "item/blueprint_custom"))}}
    inner["components"]["minecraft:display_name"] = {"value": f"item.{full}"}
    ctx.text(f"item.{full}", *(ctx.name(f"item.{MOD}.blueprint", code) for code in ("de_DE", "en_US")))
    ctx.write("bp", "items/blueprint_custom.json", item)


def run(ctx) -> None:
    own_blueprint(ctx)
    pages = {"E9": {top * 16 + bottom: pair(top, bottom) for top in range(16) for bottom in range(16)}, "EB": {}, "EC": {}, "ED": {top * 16 + bottom: plot(top, bottom) for top in range(16) for bottom in range(16)}}
    marks = {}
    for name, (first, canvas) in {**icons(ctx.source("assets/kingdomsatwar/textures/gui/map_table_icons.png")), **drawn(256)}.items():
        marks[name] = first
        for kind in range(16):
            ground, alpha = field(kind, ICON, 16, first + 7), canvas[..., 3:] / 255
            pages["EB" if first < 256 else "EC"][first % 256 + kind] = ground * (1 - alpha) + canvas[..., :3] * alpha
    for name, cells in pages.items():
        target = ctx.rp / f"font/glyph_{name}.png"
        ctx._make_room(target)
        target.parent.mkdir(parents=True, exist_ok=True)
        sheet(cells).save(target, optimize=True)
    ctx.write("bp", "scripts/data/land_glyphs.js", "// Erzeugt von tools/kaw/landmap.py: die Landkarte aus Bildzeichen (rp/font/glyph_E9.png: 16 mal obere plus untere Landschaft; glyph_EB.png und _EC.png: Zeichen auf jedem Grund).\n"
              f"export const LANDS = {json.dumps([name for name, _, _ in LANDS])};\n"
              f"/** Erstes Zeichen der Kartenstücke; Zeichen für Dörfer, Lager, den Tisch und die Windrose: Name -> Abstand vom ersten, dazu die Landschaft. */\n"
              f"export const PIECE = 0xE900, MARK = 0xEB00, MARKS = {json.dumps(marks)};\n"
              f"/** Eigene Baupläne (town/planart.js, rp/font/glyph_ED.png): 16 mal oberes plus unteres Feld; 0 und 1 Papier, ab 2 diese Farben. Dazu die Kartenfarbe der eigenen Blöcke. */\n"
              f"export const PLAN = 0xED00, INKS = {json.dumps(INKS)};\nexport const TINT = {json.dumps(tints(ctx), separators=(',', ':'))};\n")
    ctx.report(f"{sum(map(len, pages.values()))} Zeichen")
