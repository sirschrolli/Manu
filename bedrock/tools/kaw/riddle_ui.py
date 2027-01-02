"""Das Blatt der Rätselkarte, wie die Java-Mod es malt (client/riddle/RiddleScreen): vergilbt, mit Windrose und Siegel. Gelöste Hinweise sind abgehakt, der nächste steht als Vers in
kräftiger Tinte da, die übrigen sind noch verblasst. Ist der Schatz gehoben, prangt ein Stempel schräg über dem Blatt.

    grid(player, { page: PAGES.riddle, title, cells })        story/riddle.js; die Plätze stehen in LEAF (data/windows.js)

Schrift lässt sich in einem Fenster nicht drehen. Der Stempel und die beiden Himmelsgegenden, die längs an der Windrose stehen, sind darum Bilder, eins je Sprache: Das Blatt zeigt das,
dessen Wort auf dem Platz steht."""
import json

from PIL import Image, ImageDraw

from .hero_ui import FLAT, save
from .lock_ui import corner, shown
from .tarot_ui import picture, place

HOME = "textures/kaw/gui/fenster"
#: Kennzeichen: für die Wurzel (window_ui.pages) und für das Script (data/windows.js, PAGES)
MARKS = {"riddle": "§i§2"}
PAGES = {MARKS["riddle"]: "kaw_raetsel.raetsel"}
#: Maße wie in Java: das Blatt, die Mitte seiner Windrose und ihr Halbmesser, die Spalte der Ziffern, die der Verse und ihre Breite, der erste Hinweis, die Höhe einer Zeile
SIZE, ROSE, REACH, NUMERAL, LEFT, WIDE, TOP, ROW = (240, 212), (40, 40), 17, 24, 34, 186, 74, 15
CLUES = 3
#: abgehakt, eben gefunden, als Vers und verblasst (die Zeilen nach dem Vers), je eine Zeile pro Hinweis; dann die einzelnen
PLACES = {"old": 0, "now": 3, "verse": 6, "hidden": 9, "hint": 12, "start": 13, "stamp": 14, "rose": 15, "count": 19}
INK, BROWN, MUTED, RED, GREEN = (46, 32, 20), (92, 65, 40), (140, 118, 86), (142, 27, 18), (47, 107, 42)
FILLED = "(not (#form_button_text = ''))"
#: So fein sind die gemalten Wörter (Bildpunkte je Punkt der Oberfläche), so schräg sitzt der Stempel, so groß ist seine Schrift
SHARP, SLANT, STAMP = 4, 12, 2
#: Eigene Buchstaben für die gemalten Wörter
LETTERS = {
    "A": " ### |#   #|#   #|#####|#   #|#   #|#   #", "G": " ####|#    |#    |#  ##|#   #|#   #| ### ", "M": "#   #|## ##|# # #|# # #|#   #|#   #|#   #",
    "S": " ####|#    |#    | ### |    #|    #|#### ", "U": "#   #|#   #|#   #|#   #|#   #|#   #| ### ", "a": "     |     | ### |    #| ####|#   #| ####",
    "b": "#    |#    |# ## |##  #|#   #|#   #|#### ", "d": "    #|    #| ## #|#  ##|#   #|#   #| ####", "e": "     |     | ### |#   #|#####|#    | ####",
    "g": "     |     | ####|#   #|#   #| ####|    #|#### ", "h": "#    |#    |# ## |##  #|#   #|#   #|#   #", "i": "#| |#|#|#|#|#", "n": "     |     |#### |#   #|#   #|#   #|#   #",
    "o": "     |     | ### |#   #|#   #|#   #| ### ", "r": "     |     |# ## |##  #|#    |#    |#    ", "s": "     |     | ####|#    | ### |    #|#### ", "t": " # | # |###| # | # | # | ##",
    "u": "     |     |#   #|#   #|#   #|#   #| ####", "✔": "      #|     ##|    ## |#  ##  |####   | ##    "}


def tinted(color: tuple) -> list:
    return [round(c / 255, 3) for c in color]


def written(word: str) -> Image.Image:
    """Das Wort als Maske, ein Bildpunkt je Punkt der Schrift."""
    signs = [LETTERS[letter].split("|") for letter in word]
    image, x = Image.new("L", (sum(len(sign[0]) + 1 for sign in signs) - 1, 8)), 0
    for sign in signs:
        for y, row in enumerate(sign):
            for i, dot in enumerate(row):
                if dot == "#":
                    image.putpixel((x + i, y), 255)
        x += len(sign[0]) + 1
    return image.crop((0, 0, image.width, max(map(len, signs))))


def colored(mask: Image.Image, color: tuple) -> Image.Image:
    image = Image.new("RGBA", mask.size, (*color, 0))
    image.putalpha(mask)
    return image


def words(ctx, key: str) -> list:
    """Wie das Wort in den Sprachen der Mod heißt."""
    return list(dict.fromkeys(ctx.java_lang[code][f"riddle.kingdomsatwar.{key}"] for code in ("de_DE", "en_US")))


def stamp(word: str) -> Image.Image:
    """Schräg, in einem Rahmen, ein wenig durchscheinend; ein Bildpunkt der Schrift ist hier STAMP Punkte der Oberfläche groß."""
    zoom, text = STAMP * SHARP, written(word)
    image = Image.new("L", ((text.width + 9) * zoom, 15 * zoom))
    ImageDraw.Draw(image).rectangle((0, 0, image.width - 1, image.height - 1), outline=255, width=zoom)
    image.paste(text.resize((text.width * zoom, text.height * zoom), Image.Resampling.NEAREST), (4 * zoom + zoom // 2, 4 * zoom))
    return colored(image.rotate(SLANT, Image.Resampling.BICUBIC, expand=True).point(lambda a: a * 200 // 255), RED)


def art(ctx) -> None:
    sheet = Image.open(ctx.source("assets/kingdomsatwar/textures/gui/riddle_map.png")).convert("RGBA").crop((0, 0, *SIZE))
    line = Image.new("RGBA", SIZE)
    ImageDraw.Draw(line).line((80, 33, 197, 33), fill=(*BROWN, 0x70))
    save(ctx, "raetsel_blatt", Image.alpha_composite(sheet, line).resize((SIZE[0] * FLAT, SIZE[1] * FLAT), Image.Resampling.NEAREST), HOME)
    save(ctx, "raetsel_haken", colored(written("✔"), GREEN), HOME)
    for key, turn in (("west", Image.Transpose.ROTATE_90), ("east", Image.Transpose.ROTATE_270)):
        for i, word in enumerate(words(ctx, f"compass.{key}")):
            text = written(word)
            save(ctx, f"raetsel_{key}_{i}", colored(text.resize((text.width * SHARP, text.height * SHARP), Image.Resampling.NEAREST).transpose(turn), BROWN), HOME)
    for i, word in enumerate(words(ctx, "solved")):
        save(ctx, f"raetsel_stempel_{i}", stamp(word), HOME)


def painted(ctx, name: str, key: str, number: int, middle: tuple, size) -> list:
    """Ein gemaltes Wort je Sprache, um diese Mitte."""
    out = []
    for i, word in enumerate(words(ctx, key)):
        wide, high = size(word)
        out.append(place(f"{name}_{i}", number, (round(middle[0] - wide / 2, 2), round(middle[1] - high / 2, 2)), (wide, high),
                         {"bild": picture(f"{HOME}/raetsel_{name}_{i}", layer=2, bindings=shown(f"(#form_button_text = '{word}')"))}))
    return out


def text(name: str, number: int, at: tuple, size: tuple, color: tuple, scale=1.0, **more) -> dict:
    return place(name, number, at, size, {"wort@kaw_gitter.knopftext": {"size": ["100%", "default"], "font_scale_factor": scale, "color": tinted(color), "layer": 2, **corner, **more}})


def numeral(name: str, i: int, number: int, y: float, color: tuple) -> dict:
    """Die Ziffer eines Hinweises steht da, wenn auf seinem Platz etwas steht."""
    return place(name, number, (NUMERAL - 10, y), (20, 10), {"ziffer": {"type": "label", "text": ("I", "II", "III")[i], "localize": False, "size": ["100%", "default"], "font_scale_factor": 0.9,
                                                                           "text_alignment": "center", "color": tinted(color), "layer": 2, **corner, "bindings": shown(FILLED)}})


def clue(i: int) -> list:
    """Ein Hinweis: abgehakt an seinem festen Platz; oder als Vers, und darunter, was noch verblasst ist (wie hoch der Vers ist, weiß erst das Fenster)."""
    y, out = TOP + ROW * i, []
    for kind, color in (("old", MUTED), ("now", GREEN)):
        number = PLACES[kind] + i
        out += [numeral(f"{kind}_ziffer{i}", i, number, y + 1, MUTED), text(f"{kind}{i}", number, (LEFT + 11, y), (WIDE - 11, 10), color),
                place(f"{kind}_haken{i}", number, (LEFT, y + 1), (7, 6), {"bild": picture(f"{HOME}/raetsel_haken", layer=2, bindings=shown(FILLED))})]
    rest = [{f"rest{k}": {"type": "panel", "size": ["100%", ROW], "controls": [
        numeral(f"rest_ziffer{k}", k, PLACES["hidden"] + i, 1, MUTED), text(f"rest_wort{k}", PLACES["hidden"] + i, (LEFT, 0), (WIDE, 10), MUTED, 0.8)]}} for k in range(i + 1, CLUES)]
    out += [numeral(f"vers_ziffer{i}", i, PLACES["verse"] + i, y + 1, RED), {f"vers{i}": {
        "type": "stack_panel", "orientation": "vertical", "size": [SIZE[0], "100%c"], **corner, "offset": [0, y], "collection_name": "form_buttons", "controls": [
            {f"zeilen{i}": {"type": "panel", "size": ["100%", "100%c"], "collection_index": PLACES["verse"] + i, "controls": [
                {"wort@kaw_gitter.knopftext": {"size": [WIDE, "default"], "offset": [LEFT, 0], "color": tinted(INK), "layer": 2, **corner}}]}},
            {"luft": {"type": "panel", "size": ["100%", 6]}}, *rest]}}]
    return out


def screen(ctx) -> dict:
    middle, (x, y) = {"text_alignment": "center"}, ROSE
    along = lambda word: tuple(round(side * 0.6, 2) for side in reversed(written(word).size))  # noqa: E731
    slanted = lambda word: tuple(side / SHARP for side in stamp(word).size)  # noqa: E731
    return {"namespace": "kaw_raetsel",
            # die Seite ist um das Band mit dem Kreuz breiter als das Blatt
            "raetsel": {"type": "panel", "size": [SIZE[0] + 60, SIZE[1]], "controls": [{"blatt": {"type": "panel", "size": list(SIZE), "controls": [
                {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/raetsel_blatt", "layer": 1}},
                {"titel": {"type": "label", "text": "#title_text", "localize": False, "color": tinted(RED), "font_scale_factor": 1.6, **middle, "layer": 2, "size": [118, "default"], **corner,
                           "offset": [79, 15], "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}},
                {"kreuz": {"type": "panel", "size": [27, 24], **corner, "offset": [SIZE[0] - 7, 9], "layer": 5, "controls": [
                    {"band": picture(f"{HOME}/chronik_zu", (32, 23), **corner, offset=[-2, 1.5])}, {"schliessen@kaw_gitter.schliessen": {"layer": 1}}]}},
                {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
                {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 2, "controls": [
                    text("nord", PLACES["rose"], (x - 30, y - REACH - 7), (60, 6), BROWN, 0.6, **middle), text("sued", PLACES["rose"] + 1, (x - 30, y + REACH + 3), (60, 6), BROWN, 0.6, **middle),
                    *painted(ctx, "west", "compass.west", PLACES["rose"] + 2, (x - REACH - 5, y), along), *painted(ctx, "east", "compass.east", PLACES["rose"] + 3, (x + REACH + 5, y), along),
                    *(part for i in range(CLUES) for part in clue(i)),
                    *painted(ctx, "stempel", "solved", PLACES["stamp"], (SIZE[0] / 2 + 18, 147), slanted),
                    text("rat", PLACES["hint"], (LEFT, SIZE[1] - 33), (WIDE, 8), BROWN, 0.7), text("ort", PLACES["start"], (LEFT, SIZE[1] - 22), (WIDE, 6), MUTED, 0.6)]}}]}}]}}


def table() -> str:
    return ("/** Das Blatt der Rätselkarte (tools/kaw/riddle_ui.py): auf welchem Platz was steht; die ersten vier haben einen Platz je Hinweis, `rose` einen je Himmelsgegend (N, S, W, O). */\n"
            f"export const LEAF = {json.dumps(PLACES)};\n")
