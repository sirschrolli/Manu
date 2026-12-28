"""Das Fenster der Fortschritte, wie man es aus Java kennt: ein grauer Rahmen, darüber und darunter die Reiter mit ihren Bildern, darin auf gemustertem Grund der Baum – jeder Fortschritt
ein Bild im Rahmen (eckig: Aufgabe, bauchig: Ziel, gezackt: Herausforderung; golden: geschafft), verbunden mit weißen Linien; über jeder Gruppe steht, wie viel davon man hat. Unter der
Maus sagt ein Schildchen, wie der Fortschritt heißt und was zu tun ist. In Java zieht man den Baum mit der Maus herum, hier blättert man ihn mit zwei Pfeilen.

    grid(player, { page: PAGES.feats, title, cells })        progress/window.js; die Plätze stehen in FEATS (data/windows.js)

Der Baum ist ein Raster aus COLUMNS mal ROWS Plätzen. Jeder hat zwei Fächer: vorn der Fortschritt (sein Bild; vor dem Text §a§2: geschafft, §a§3: offen), ROWS * COLUMNS weiter sein Rahmen
samt den Linien links davon, fertig gemalt („z1_5“: Ziel, geschafft, Linien 1 + 4)."""
import json

from PIL import Image, ImageDraw

from .common import MOD
from .hero_ui import FLAT, save
from .lock_ui import corner, shown
from .progress import NEW, OLD
from .tarot_ui import picture, place

HOME, ART = "textures/kaw/gui/fenster", "textures/kaw/gui/fortschritt"
#: Kennzeichen: für die Wurzel (window_ui.pages) und für das Script (data/windows.js, PAGES)
MARKS = {"feats": "§i§3"}
PAGES = {MARKS["feats"]: "kaw_fortschritte.fortschritte"}
COLUMNS, ROWS, TABS, ABOVE = 8, 6, 16, 8
#: Maße wie in Java: ein Fach des Baums, das Fenster (hier zwei Reihen höher), sein Inneres, ein Reiter; so weit ragen die Reiter hinaus, so viel Rand haben die Schildchen links und rechts
CELL, INSIDE, HOLE = (28, 27), (234, 166), (9, 18)
WINDOW, TAB, OUT, MARGIN = (252, HOLE[1] + INSIDE[1] + 9), (28, 32), 28, 54
SIZE = (WINDOW[0] + 2 * MARGIN, WINDOW[1] + 2 * OUT)
FIRST = (MARGIN + HOLE[0] + 4, OUT + HOLE[1] + 2)
PLACES = {"entries": 0, "frames": COLUMNS * ROWS, "captions": 2 * COLUMNS * ROWS, "tabs": 2 * COLUMNS * ROWS + ROWS, "ground": 2 * COLUMNS * ROWS + ROWS + TABS}
PLACES.update({name: PLACES["ground"] + 1 + i for i, name in enumerate(("up", "down", "page", "count"))})
GOLD, STEEL = [0.706, 0.506, 0.106], [0.024, 0.341, 0.533]
#: Linien eines Fachs: vom linken Nachbarn, zum eigenen Rahmen, nach oben, nach unten
WEST, EAST, UP, DOWN = 1, 2, 4, 8


# ------------------------------------------------------------------------------------------------------------ Bilder
def shape(kind: str) -> Image.Image:
    """Der Umriss eines Rahmens, 24 mal 24 Punkte: eckig, bauchig oder gezackt."""
    mask = Image.new("L", (24, 24))
    pen = ImageDraw.Draw(mask)
    if kind == "a":
        pen.rectangle((1, 0, 22, 23), fill=255)
        pen.rectangle((0, 1, 23, 22), fill=255)
    elif kind == "z":
        for y, inset in enumerate((6, 4, 2, 1)):
            for row in (y, 23 - y):
                pen.line((inset, row, 23 - inset, row), fill=255)
        pen.rectangle((0, 4, 23, 19), fill=255)
    else:
        pen.polygon([(0, 0), (6, 3), (17, 3), (23, 0), (20, 6), (20, 17), (23, 23), (17, 20), (6, 20), (0, 23), (3, 17), (3, 6)], fill=255)
    return mask


def frame(kind: str, done: bool) -> Image.Image:
    """Ein Rahmen: schwarzer Rand, oben und links ein Licht, unten und rechts ein Schatten."""
    mask, light, face, dark = shape(kind), *(((214, 164, 44), (176, 127, 24), (132, 90, 12)) if done else ((255, 255, 255), (214, 214, 214), (150, 150, 150)))
    out, inside = Image.new("RGBA", (24, 24)), lambda x, y: 0 <= x < 24 and 0 <= y < 24 and mask.getpixel((x, y)) > 0
    edge = {(x, y) for x in range(24) for y in range(24) if inside(x, y) and not all(inside(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))}
    for x in range(24):
        for y in range(24):
            if inside(x, y):
                near = lambda a, b: (x + a, y + b) in edge  # noqa: E731
                out.putpixel((x, y), (*((12, 9, 6) if (x, y) in edge else light if near(-1, 0) or near(0, -1) else dark if near(1, 0) or near(0, 1) else face), 255))
    return out


def cell(kind: str, done: bool, lines: int) -> Image.Image:
    """Ein Fach des Baums: Linien (weiß, schwarz gesäumt) und darüber der Rahmen."""
    out = Image.new("RGBA", CELL)
    pen = ImageDraw.Draw(out)
    for grow, tint in ((1, (0, 0, 0, 255)), (0, (255, 255, 255, 255))):
        for bit, (x0, y0, x1, y1) in ((WEST, (0, 13, 2, 13)), (EAST, (2, 13, 4, 13)), (UP, (2, 0, 2, 13)), (DOWN, (2, 13, 2, 26))):
            if lines & bit:
                pen.rectangle((x0 - (grow if x0 == x1 else 0), y0 - (grow if y0 == y1 else 0), x1 + (grow if x0 == x1 else 0), y1 + (grow if y0 == y1 else 0)), fill=tint)
    if kind:
        out.alpha_composite(frame(kind, done), (4, 1))
    return out


def plate(size: tuple, face: tuple, cut="") -> Image.Image:
    """Graue Fläche mit abgeschrägtem Rand; `cut`: Seiten, an denen sie offen ist (dort geht ein Reiter ins Fenster über)."""
    wide, high = size
    out = Image.new("RGBA", size)
    pen = ImageDraw.Draw(out)
    pen.rounded_rectangle((0, 0, wide - 1, high - 1), 3, fill=(0, 0, 0, 255), corners=("o" not in cut, "o" not in cut, "u" not in cut, "u" not in cut))
    top, low = 0 if "o" in cut else 1, high - 1 if "u" in cut else high - 2
    pen.rounded_rectangle((1, top, wide - 2, low), 2, fill=(*face, 255), corners=("o" not in cut, "o" not in cut, "u" not in cut, "u" not in cut))
    bright, deep = (255, 255, 255, 255), (85, 85, 85, 255)
    for i in (1, 2):
        pen.line((i, 3 if "o" not in cut else 0, i, high - 4 if "u" not in cut else high - 1), fill=bright)
        pen.line((wide - 1 - i, 3 if "o" not in cut else 0, wide - 1 - i, high - 4 if "u" not in cut else high - 1), fill=deep)
        if "o" not in cut:
            pen.line((3, i, wide - 4, i), fill=bright)
        if "u" not in cut:
            pen.line((3, high - 1 - i, wide - 4, high - 1 - i), fill=deep)
    return out


def arrow(up: bool, lit: bool) -> Image.Image:
    out = plate((16, 13), (222, 222, 222) if lit else (170, 170, 170))
    pen = ImageDraw.Draw(out)
    for i in range(4):
        y = 4 + i if up else 8 - i
        pen.line((7 - i, y, 8 + i, y), fill=(255, 226, 120, 255) if lit else (50, 50, 50, 255))
    return out


def grounds(ctx) -> dict:
    """Reiter -> Muster seines Grunds (so nennt es die Wurzel des Reiters)."""
    root = lambda tab: json.loads(ctx.source(f"data/{MOD}/advancement/{tab}/root.json").read_text(encoding="utf-8"))  # noqa: E731
    return {tab: root(tab)["display"]["background"].split("/")[-1] for tab in (*OLD, *NEW)}


def art(ctx) -> None:
    keep = lambda name, image: save(ctx, name, image, ART)  # noqa: E731
    for lines in range(16):
        for kind in ("", "a", "z", "h"):
            for done in (0, 1) if kind else (0,):
                if kind or lines:
                    keep(f"{kind or 'n'}{done}_{lines}", cell(kind, bool(done), lines))
    window = plate(WINDOW, (198, 198, 198))
    pen, (x, y), (wide, high) = ImageDraw.Draw(window), HOLE, INSIDE
    pen.rectangle((x - 1, y - 1, x + wide, y + high), fill=(255, 255, 255, 255))
    pen.rectangle((x - 1, y - 1, x + wide - 1, y + high - 1), fill=(55, 55, 55, 255))
    pen.rectangle((x, y, x + wide - 1, y + high - 1), fill=(0, 0, 0, 255))
    keep("fenster", window)
    for name, cut in (("oben", "u"), ("unten", "o")):
        keep(f"reiter_{name}", plate(TAB, (139, 139, 139), cut))
        keep(f"reiter_{name}_an", plate(TAB, (198, 198, 198), cut))
    for name, up in (("hoch", True), ("runter", False)):
        keep(name, arrow(up, False))
        keep(f"{name}_an", arrow(up, True))
    keep("zu", plate((16, 13), (110, 104, 100)))                                   # unter dem Kreuz: Es ist weiß
    for tile in sorted(set(grounds(ctx).values())):
        with Image.open(ctx.source(f"assets/{MOD}/textures/gui/advancements/backgrounds/{tile}.png")) as source:
            one, whole = source.convert("RGB"), Image.new("RGB", INSIDE)
        for left in range(0, wide, one.width):
            for top in range(0, high, one.height):
                whole.paste(one, (left, top))
        shade = Image.new("L", INSIDE, 255)                                        # am Rand liegt der Grund im Schatten des Rahmens
        for i, dim in enumerate((110, 160, 205, 235)):
            ImageDraw.Draw(shade).rectangle((i, i, wide - 1 - i, high - 1 - i), outline=dim)
        keep(f"grund_{tile}", Image.composite(whole, Image.new("RGB", INSIDE), shade).resize((wide * FLAT, high * FLAT), Image.Resampling.NEAREST))


# ------------------------------------------------------------------------------------------------------------ Oberfläche
WHITE = "textures/kaw/gui/szene/weiss"


def sign(left: bool) -> dict:
    """Das Schildchen neben einem Fortschritt: oben ein Band (golden: geschafft, blau: noch nicht) mit seinem Namen, darunter auf dunklem Grund, was zu tun ist."""
    side = {"anchor_from": "top_left", "anchor_to": "top_right", "offset": [-6, 8]} if left else {**corner, "offset": [30, 8]}
    band = lambda name, color, code: {name: picture(WHITE, ["100% + 10px", 20], layer=-1, color=color, anchor_from="top_middle", anchor_to="top_middle", offset=[0, -6],  # noqa: E731
                                                    bindings=shown(f"(('%.6s' * #form_button_text) = '{code}')"))}
    return {"schild@kaw_gitter.knopftext": {"size": [150, "default"], "layer": 24, **side, "controls": [
        {"rand": picture(WHITE, ["100% + 12px", "100% + 14px"], layer=-3, color=[0, 0, 0])}, {"flaeche": picture(WHITE, ["100% + 10px", "100% + 12px"], layer=-2, color=[0.12, 0.12, 0.13])},
        band("band_an", GOLD, "§a§2"), band("band_aus", STEEL, "§a§3")]}}


def entry(left: bool) -> dict:
    """Ein Fortschritt: sein Bild und, unter der Maus, das Schildchen. Ein Klick tut nichts, wie in Java."""
    return {"type": "panel", "size": [24, 24], **corner, "controls": [
        {"bild@kaw_gitter.knopfbild": {"size": [16, 16], "offset": [4, 4], "layer": 3}},
        {"taste@kaw_gitter.taste": {"button_mappings": [], "layer": 4, "controls": [{"hover": {"type": "panel", "size": ["100%", "100%"], "controls": [sign(left)]}}]}}]}


def tab(i: int) -> dict:
    above = i < ABOVE
    name, x, y = "oben" if above else "unten", MARGIN + 32 * (i % ABOVE), 0 if above else OUT + WINDOW[1] - 4
    tip = {"schild@kaw_gitter.knopftext": {"size": ["default", "default"], "layer": 30, "anchor_from": "bottom_middle" if above else "top_middle", "anchor_to": "top_middle" if above else "bottom_middle",
                                          "offset": [0, 8 if above else -8], "controls": [{"rand": picture(WHITE, ["100% + 10px", "100% + 8px"], layer=-2, color=[0.16, 0.02, 0.35])},
                                                                                         {"flaeche": picture(WHITE, ["100% + 8px", "100% + 6px"], layer=-1, color=[0.07, 0.01, 0.09])}]}}
    # (der gewählte liegt vor dem Fenster und geht in den Rahmen über, die anderen stecken dahinter)
    return place(f"reiter{i}", PLACES["tabs"] + i, (x, y), TAB,
                 {"aus": picture(f"{ART}/reiter_{name}", layer=1, bindings=shown("(('%.6s' * #form_button_text) = '§a§0')"))},
                 {"an": picture(f"{ART}/reiter_{name}_an", layer=4, bindings=shown("(('%.6s' * #form_button_text) = '§c§1')"))},
                 {"bild@kaw_gitter.knopfbild": {"size": [16, 16], "offset": [6, 9 if above else 6], "layer": 5}},
                 {"taste@kaw_gitter.taste": {"layer": 6, "controls": [{"hover": {"type": "panel", "size": ["100%", "100%"], "controls": [tip]}}]}})


def screen() -> dict:
    middle, (x0, y0) = {"text_alignment": "center"}, FIRST
    at = lambda i: (x0 + CELL[0] * (i % COLUMNS), y0 + CELL[1] * (i // COLUMNS))  # noqa: E731
    right = MARGIN + WINDOW[0]
    caption = lambda i, name, color, code: {name: {"type": "panel", "size": ["100%", "100%"], "bindings": shown(f"(('%.6s' * #form_button_text) = '{code}')"), "controls": [  # noqa: E731
        {"wort@kaw_gitter.knopftext": {"size": ["default", "default"], "max_size": [190, "default"], "color": color, "layer": 3, **corner, "controls": [{"streifen": picture(WHITE, ["100% + 4px", "100% + 1px"], layer=-1, color=[0, 0, 0], alpha=0.56)}]}}]}}
    button = lambda name, x: place(name, PLACES["up" if name == "hoch" else "down"], (x, OUT + 3), (16, 13), {"taste@kaw_gitter.taste": {"layer": 5, "default_control": "default", "controls": [  # noqa: E731
        {"default": picture(f"{ART}/{name}", layer=1)}, {"hover": picture(f"{ART}/{name}_an", layer=1)}]}})
    return {"namespace": "kaw_fortschritte", "eintrag_links": entry(True), "eintrag_rechts": entry(False),
            "rahmen": {"type": "panel", "size": list(CELL), **corner, "controls": [{"bild@kaw_gitter.knopfbild": {"size": ["100%", "100%"], "layer": 1}}]},
            "fortschritte": {"type": "panel", "size": list(SIZE), "controls": [
                {"fenster": picture(f"{ART}/fenster", WINDOW, **corner, offset=[MARGIN, OUT], layer=3)},
                {"titel": {"type": "label", "text": "#title_text", "localize": False, "color": [0.25, 0.25, 0.25], "layer": 5, "size": [146, "default"], **corner, "offset": [MARGIN + 8, OUT + 6],
                           "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}},
                {"kreuz_grund": picture(f"{ART}/zu", (16, 13), **corner, offset=[right - 25, OUT + 3], layer=5)},
                {"kreuz": {"type": "panel", "size": [18, 18], **corner, "offset": [right - 22, OUT - 4], "layer": 6, "controls": [{"schliessen@kaw_gitter.schliessen": {"layer": 1}}]}},
                {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
                {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "controls": [
                    *map(tab, range(TABS)), button("hoch", right - 92), button("runter", right - 45), place("seite", PLACES["page"], (right - 76, OUT + 6), (31, 10), {"wort@kaw_gitter.knopftext": {
                        "size": ["100%", "default"], "color": [0.25, 0.25, 0.25], "layer": 5, **middle}}),
                    place("grund", PLACES["ground"], (MARGIN + HOLE[0], OUT + HOLE[1]), INSIDE, {"bild@kaw_gitter.knopfbild": {"size": ["100%", "100%"], "layer": 4}})]}},
                {"baum": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 6, "controls": [
                    *({f"r{i}@kaw_fortschritte.rahmen": {"collection_index": PLACES["frames"] + i, "offset": list(at(i))}} for i in range(COLUMNS * ROWS)),
                    *(place(f"gruppe{row}", PLACES["captions"] + row, (x0 + CELL[0] + 7, y0 + CELL[1] * row + 16), (190, 10), caption(row, "offen", [0.945, 0.902, 0.8], "§c§0"), caption(row, "voll", [1, 0.812, 0.29], "§c§1"))
                      for row in range(ROWS)),
                    *({f"e{i}@kaw_fortschritte.eintrag_{'links' if i % COLUMNS >= COLUMNS // 2 else 'rechts'}": {"collection_index": i, "offset": [at(i)[0] + 4, at(i)[1] + 1]}} for i in range(COLUMNS * ROWS))]}}]}}


def table(ctx) -> str:
    return ("/** Das Fenster der Fortschritte (tools/kaw/feats_ui.py): auf welchem Platz was steht, wie viele Spalten und Reihen eine Seite hat, wie viele Reiter, und der Grund jedes Reiters. */\n"
            f"export const FEATS = {json.dumps({**PLACES, 'columns': COLUMNS, 'rows': ROWS, 'tabs_most': TABS, 'art': ART, 'grounds': grounds(ctx)})};\n")
